package ch.protonmail.android.mailnotifications.tavu

import java.util.concurrent.TimeUnit
import android.app.ActivityManager
import android.content.Context
import androidx.core.content.edit
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import arrow.core.getOrElse
import ch.protonmail.android.mailcommon.data.TavuLocalMessageId
import ch.protonmail.android.mailnotifications.domain.model.LocalPushNotification
import ch.protonmail.android.mailnotifications.domain.model.LocalPushNotificationData
import ch.protonmail.android.mailnotifications.domain.model.PushNotificationSenderData
import ch.protonmail.android.mailnotifications.domain.usecase.DismissEmailNotificationsForUser
import ch.protonmail.android.mailnotifications.domain.usecase.ProcessNewMessagePushNotification
import ch.protonmail.android.mailsession.data.repository.MailSessionRepository
import ch.protonmail.android.mailsession.data.repository.runInRustBackground
import ch.protonmail.android.mailsession.domain.repository.UserSessionRepository
import ch.protonmail.android.mailsession.domain.wrapper.MailUserSessionWrapper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import me.proton.core.domain.entity.UserId
import timber.log.Timber
import uniffi.mail_uniffi.ExclusiveLocation
import uniffi.mail_uniffi.Message
import uniffi.mail_uniffi.MessageResult
import uniffi.mail_uniffi.MessageScrollerFetchMoreResult
import uniffi.mail_uniffi.MessageScrollerListUpdate
import uniffi.mail_uniffi.MessageScrollerLiveQueryCallback
import uniffi.mail_uniffi.MessageScrollerUpdate
import uniffi.mail_uniffi.NewInboxMailboxResult
import uniffi.mail_uniffi.ScrollMessagesForLabelResult
import uniffi.mail_uniffi.SystemLabel
import uniffi.mail_uniffi.message
import uniffi.mail_uniffi.newInboxMailbox
import uniffi.mail_uniffi.scrollMessagesForLabel
import java.util.concurrent.ConcurrentHashMap

/**
 * TAVU: Proton's push (Firebase) cannot reach this app, so it looks for new mails itself, about every
 * 15 minutes, and shows them with Proton's own notifications. Inbox only.
 */
@HiltWorker
internal class TavuMailCheckWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val mailSessionRepository: MailSessionRepository,
    private val userSessionRepository: UserSessionRepository,
    private val processNewMessagePushNotification: ProcessNewMessagePushNotification,
    private val dismissEmailNotificationsForUser: DismissEmailNotificationsForUser
) : CoroutineWorker(context, params) {

    private val preferences = context.getSharedPreferences("tavu_mail_check", Context.MODE_PRIVATE)

    override suspend fun doWork(): Result {
        withTimeoutOrNull(TOTAL_TIMEOUT_MS) {
            mailSessionRepository.runInRustBackground {
                userSessionRepository.getReadyUserIds().forEach { userId ->
                    try {
                        check(userId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.tag(TAG).w(e, "check failed")
                    }
                }
            }
        } ?: Timber.tag(TAG).w("check timed out")
        return Result.success()
    }

    private suspend fun check(userId: UserId) {
        val session = userSessionRepository.getUserSession(userId) ?: return
        session.pollEventsAndWait().onLeft { Timber.tag(TAG).w("poll failed: $it") }
        val messages = loadNewestOfInbox(session) ?: return
        val email = session.getUser().getOrElse { return }.email

        val seenKey = "seen_${userId.id}"
        val newestKey = "newest_${userId.id}"
        val ids = messages.map { it.id.value.toString() }.toSet()
        val newest = messages.maxOfOrNull { it.time.toLong() } ?: 0L
        // the first check only remembers what is there
        val seen = preferences.getStringSet(seenKey, null)
        val lastNewest = preferences.getLong(newestKey, 0L)
        val isOpen = isAppOpen()

        messages.sortedBy { it.time }.forEach { message ->
            val id = message.id.value.toString()
            val notificationMessageId = TavuLocalMessageId.encode(message.id)
            when {
                seen == null -> Unit
                // read in the meantime, here or on another device
                !message.unread -> dismissEmailNotificationsForUser(userId, notificationMessageId.hashCode(), true)
                // the time keeps old mails out that were marked unread or moved back
                id in seen || message.time.toLong() < lastNewest - LATE_MAIL_SECONDS || isOpen -> Unit
                else -> processNewMessagePushNotification(
                    LocalPushNotification.Message.NewMessage(
                        LocalPushNotificationData.UserPushData(userId, email),
                        LocalPushNotificationData.MessagePushData.NewMessagePushData(
                            sender = PushNotificationSenderData(message.sender.name, message.sender.address, ""),
                            messageId = notificationMessageId,
                            content = message.subject
                        )
                    )
                )
            }
        }
        // the previous ones too: a mail can leave the newest ones and come back
        val remembered = (ids + seen.orEmpty()).take(MAX_REMEMBERED).toSet()
        preferences.edit {
            putStringSet(seenKey, remembered)
            putLong(newestKey, maxOf(newest, lastNewest))
        }
        Timber.tag(TAG).d("checked ${messages.size} mails")
    }

    /** @return the newest mails of the inbox in their current state, null if they could not be loaded. */
    private suspend fun loadNewestOfInbox(session: MailUserSessionWrapper): List<Message>? {
        val rustSession = session.getRustUserSession()
        val mailbox = when (val result = newInboxMailbox(rustSession)) {
            is NewInboxMailboxResult.Ok -> result.v1
            is NewInboxMailboxResult.Error -> return null
        }
        try {
            val found = ConcurrentHashMap<ULong, Message>()
            val firstItems = CompletableDeferred<Unit>()
            val callback = object : MessageScrollerLiveQueryCallback {
                override fun onUpdate(update: MessageScrollerUpdate) {
                    val list = (update as? MessageScrollerUpdate.List)?.v1 ?: return
                    val items = when (list) {
                        is MessageScrollerListUpdate.Append -> list.items
                        is MessageScrollerListUpdate.ReplaceBefore -> list.items
                        is MessageScrollerListUpdate.ReplaceFrom -> list.items
                        is MessageScrollerListUpdate.ReplaceRange -> list.items
                        is MessageScrollerListUpdate.None -> emptyList()
                    }
                    items.forEach { found[it.id.value] = it }
                    if (items.isNotEmpty()) firstItems.complete(Unit)
                }
            }
            val scroller = when (val result = scrollMessagesForLabel(mailbox, null, callback)) {
                is ScrollMessagesForLabelResult.Ok -> result.v1
                is ScrollMessagesForLabelResult.Error -> return null
            }
            try {
                if (scroller.fetchMore() is MessageScrollerFetchMoreResult.Error) return null
                // an empty inbox ends here, too: then there is nothing to show
                withTimeoutOrNull(LIST_TIMEOUT_MS) { firstItems.await() } ?: return null
                // stored mails come first, those of the server a little later
                delay(LIST_SETTLE_MS)
            } finally {
                scroller.watchHandle().disconnect()
                scroller.terminate()
            }
            return found.values.mapNotNull { (message(rustSession, it.id) as? MessageResult.Ok)?.v1 }
                .filter { (it.location as? ExclusiveLocation.System)?.name == SystemLabel.INBOX }
        } finally {
            mailbox.destroy()
        }
    }

    private fun isAppOpen(): Boolean {
        val state = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(state)
        return state.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    companion object {

        private const val TAG = "TavuMailCheck"
        private const val WORK_NAME = "tavu_mail_check"
        private const val INTERVAL_MINUTES = 15L // the shortest one Android allows
        private const val TOTAL_TIMEOUT_MS = 180_000L
        private const val LIST_TIMEOUT_MS = 30_000L
        private const val LIST_SETTLE_MS = 3_000L
        private const val LATE_MAIL_SECONDS = 3_600L
        private const val MAX_REMEMBERED = 500

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<TavuMailCheckWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}

package ch.protonmail.android.mailnotifications.tavu

import android.content.Context
import androidx.core.content.edit
import ch.protonmail.android.mailcommon.data.mapper.LocalMessageId
import ch.protonmail.android.mailnotifications.domain.proxy.NotificationManagerCompatProxy
import ch.protonmail.android.mailnotifications.domain.usecase.DismissEmailNotificationsForUser
import ch.protonmail.android.mailsession.domain.repository.UserSessionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import me.proton.core.domain.entity.UserId
import timber.log.Timber
import uniffi.mail_uniffi.ExclusiveLocation
import uniffi.mail_uniffi.MailUserSession
import uniffi.mail_uniffi.MessageResult
import uniffi.mail_uniffi.SystemLabel
import uniffi.mail_uniffi.message
import javax.inject.Inject
import javax.inject.Singleton

/**
 * TAVU: remembers the mails our own notifications show, and takes a notification back as soon as its
 * mail is read, moved out of the inbox or deleted, in this app or on another device.
 */
@Singleton
internal class TavuNotifiedMails @Inject constructor(
    @ApplicationContext context: Context,
    private val userSessionRepository: UserSessionRepository,
    private val dismissEmailNotificationsForUser: DismissEmailNotificationsForUser,
    private val notificationManager: NotificationManagerCompatProxy
) {

    private val preferences = context.getSharedPreferences("tavu_mail_check", Context.MODE_PRIVATE)
    private val lock = Any()

    fun add(userId: UserId, messageId: LocalMessageId) = synchronized(lock) {
        val key = key(userId)
        val ids = preferences.getStringSet(key, null).orEmpty() + messageId.value.toString()
        preferences.edit { putStringSet(key, ids) }
    }

    fun hasAny(): Boolean = synchronized(lock) {
        preferences.all.any { (key, value) -> key.startsWith(KEY_PREFIX) && (value as? Set<*>).orEmpty().isNotEmpty() }
    }

    /** Takes back the notifications whose mail no longer needs one. */
    suspend fun cleanUp() {
        val users = synchronized(lock) {
            preferences.all.keys.filter { it.startsWith(KEY_PREFIX) }.map { UserId(it.removePrefix(KEY_PREFIX)) }
        }
        users.forEach { userId ->
            try {
                cleanUp(userId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "clean-up failed")
            }
        }
    }

    private suspend fun cleanUp(userId: UserId) {
        val ids = synchronized(lock) { preferences.getStringSet(key(userId), null).orEmpty() }
        if (ids.isEmpty()) return
        val showing = notificationManager.activeNotifications.map { it.id }.toSet()
        val session = userSessionRepository.getUserSession(userId)?.getRustUserSession()
        val done = ids.filter { text ->
            val id = text.toULongOrNull()?.let { LocalMessageId(it) } ?: return@filter true
            val notificationId = TavuNotificationIds.of(id)
            // swiped away or tapped: nothing left to take back
            if (notificationId !in showing) return@filter true
            if (session == null || stillNew(session, id)) return@filter false
            dismissEmailNotificationsForUser(userId, notificationId, true)
            true
        }.toSet()
        if (done.isEmpty()) return
        synchronized(lock) {
            val left = preferences.getStringSet(key(userId), null).orEmpty() - done
            preferences.edit {
                if (left.isEmpty()) remove(key(userId)) else putStringSet(key(userId), left)
            }
        }
        Timber.tag(TAG).d("done with ${done.size} notifications")
    }

    /** @return true while the mail is unread in the inbox, and when that cannot be told right now. */
    private suspend fun stillNew(session: MailUserSession, id: LocalMessageId): Boolean =
        when (val result = message(session, id)) {
            is MessageResult.Ok -> result.v1?.let { mail ->
                mail.unread && (mail.location as? ExclusiveLocation.System)?.name == SystemLabel.INBOX
            } ?: false
            is MessageResult.Error -> true
        }

    private fun key(userId: UserId) = KEY_PREFIX + userId.id

    private companion object {

        const val TAG = "TavuMailCheck"
        const val KEY_PREFIX = "notified_"
    }
}

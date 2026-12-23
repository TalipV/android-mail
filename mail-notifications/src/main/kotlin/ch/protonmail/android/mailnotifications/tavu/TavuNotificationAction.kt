package ch.protonmail.android.mailnotifications.tavu

import android.content.Context
import ch.protonmail.android.mailcommon.data.mapper.LocalMessageId
import ch.protonmail.android.mailcommon.domain.TavuMailSettings
import ch.protonmail.android.mailnotifications.domain.model.LocalNotificationAction
import ch.protonmail.android.mailsession.data.repository.MailSessionRepository
import ch.protonmail.android.mailsession.data.repository.runInRustBackground
import ch.protonmail.android.mailsession.domain.repository.UserSessionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import me.proton.core.domain.entity.UserId
import timber.log.Timber
import uniffi.mail_uniffi.NewInboxMailboxResult
import uniffi.mail_uniffi.ResolveSystemLabelIdResult
import uniffi.mail_uniffi.SystemLabel
import uniffi.mail_uniffi.markMessagesRead
import uniffi.mail_uniffi.moveMessages
import uniffi.mail_uniffi.newInboxMailbox
import uniffi.mail_uniffi.resolveSystemLabelId
import javax.inject.Inject

/** TAVU: the buttons of our own notifications (Proton's way needs the server id of the mail). */
internal class TavuNotificationAction @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mailSessionRepository: MailSessionRepository,
    private val userSessionRepository: UserSessionRepository
) {
    suspend operator fun invoke(userId: UserId, messageId: LocalMessageId, action: LocalNotificationAction) =
        mailSessionRepository.runInRustBackground {
            val session = userSessionRepository.getUserSession(userId)?.getRustUserSession()
            val mailbox = session?.let { (newInboxMailbox(it) as? NewInboxMailboxResult.Ok)?.v1 }
            if (session == null || mailbox == null) {
                Timber.tag("TavuMailCheck").w("action without session")
                return@runInRustBackground
            }
            try {
                val ids = listOf(messageId)
                val target = when (action) {
                    LocalNotificationAction.MarkAsRead -> null
                    LocalNotificationAction.MoveTo.Archive -> SystemLabel.ARCHIVE
                    LocalNotificationAction.MoveTo.Trash -> SystemLabel.TRASH
                }
                val result: Any? = if (target == null) {
                    markMessagesRead(mailbox, ids)
                } else {
                    if (TavuMailSettings.marksReadOnMove(context)) markMessagesRead(mailbox, ids)
                    (resolveSystemLabelId(session, target) as? ResolveSystemLabelIdResult.Ok)?.v1
                        ?.let { moveMessages(mailbox, it, ids) }
                }
                Timber.tag("TavuMailCheck").d("action $action: $result")
                // the change is queued; stay awake until it was sent
                delay(SEND_TIME_MS)
            } finally {
                mailbox.destroy()
            }
        }

    private companion object {

        const val SEND_TIME_MS = 5_000L
    }
}

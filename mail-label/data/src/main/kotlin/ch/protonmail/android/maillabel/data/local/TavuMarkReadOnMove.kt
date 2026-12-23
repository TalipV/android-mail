package ch.protonmail.android.maillabel.data.local

import android.content.Context
import ch.protonmail.android.mailcommon.data.mapper.LocalLabelId
import ch.protonmail.android.mailcommon.data.mapper.LocalSystemLabel
import ch.protonmail.android.mailcommon.domain.TavuMailSettings
import ch.protonmail.android.mailsession.domain.repository.UserSessionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import me.proton.core.domain.entity.UserId
import javax.inject.Inject

/** TAVU: whether mails are to be marked as read before they are moved (setting "mark as read on archive"). */
class TavuMarkReadOnMove @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userSessionRepository: UserSessionRepository,
    private val getLabelIdBySystemLabel: RustGetLabelIdBySystemLabel
) {

    fun isEnabled(): Boolean = TavuMailSettings.marksReadOnMove(context)

    /** @return true when the setting is on and [toLabelId] is the archive or the trash. */
    suspend fun appliesTo(userId: UserId, toLabelId: LocalLabelId): Boolean {
        if (!isEnabled()) return false
        val session = userSessionRepository.getUserSession(userId) ?: return false
        return listOf(LocalSystemLabel.ARCHIVE, LocalSystemLabel.TRASH)
            .any { getLabelIdBySystemLabel(session, it).getOrNull() == toLabelId }
    }
}

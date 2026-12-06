package ch.protonmail.android.mailnotifications.tavu

import ch.protonmail.android.mailcommon.data.TavuLocalMessageId
import ch.protonmail.android.mailcommon.data.mapper.LocalMessageId

/** TAVU: the id of the notification of a mail, the same way Proton's notification code builds it. */
internal object TavuNotificationIds {

    fun of(messageId: LocalMessageId): Int = TavuLocalMessageId.encode(messageId).hashCode()
}

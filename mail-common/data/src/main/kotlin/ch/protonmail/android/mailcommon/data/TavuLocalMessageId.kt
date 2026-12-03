package ch.protonmail.android.mailcommon.data

import ch.protonmail.android.mailcommon.data.mapper.LocalMessageId

/**
 * TAVU: our own notifications know only the local id of a mail, but Proton's notification code carries
 * server ids (strings). This packs a local id into such a string.
 */
object TavuLocalMessageId {

    private const val PREFIX = "tavu-local-"

    fun encode(id: LocalMessageId): String = PREFIX + id.value

    /** @return null for a server id. */
    fun decode(text: String): LocalMessageId? =
        if (text.startsWith(PREFIX)) text.removePrefix(PREFIX).toULongOrNull()?.let { LocalMessageId(it) } else null
}

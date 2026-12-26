/*
 * Copyright (c) 2022 Proton Technologies AG
 * This file is part of Proton Technologies AG and Proton Mail.
 *
 * Proton Mail is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Mail is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Mail. If not, see <https://www.gnu.org/licenses/>.
 */

package ch.protonmail.android.maildetail.presentation.model

import androidx.compose.runtime.Immutable
import ch.protonmail.android.mailcommon.presentation.ui.delete.DeleteDialogState
import ch.protonmail.android.mailmessage.domain.model.MessageId

@Immutable
data class ConversationDeleteState(
    val deleteDialogState: DeleteDialogState,
    val messageIdInConversation: MessageId? = null,
    /** TAVU: the mails to delete for good without the trash; empty for upstream's dialogs. */
    val tavuDeleteForever: List<MessageId> = emptyList()
) {
    companion object {
        val Hidden = ConversationDeleteState(DeleteDialogState.Hidden)
    }
}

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

package ch.protonmail.android.mailmessage.presentation.ui.bottomsheet

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import ch.protonmail.android.design.compose.component.ProtonCenteredProgress
import ch.protonmail.android.design.compose.theme.ProtonDimens
import ch.protonmail.android.design.compose.theme.ProtonTheme
import ch.protonmail.android.design.compose.theme.bodyLargeNorm
import ch.protonmail.android.design.compose.theme.bodyMediumWeak
import ch.protonmail.android.design.compose.theme.titleLargeNorm
import ch.protonmail.android.mailcommon.domain.model.Action
import ch.protonmail.android.mailcommon.presentation.compose.MailDimens
import ch.protonmail.android.mailcommon.presentation.model.ActionUiModel
import ch.protonmail.android.mailcommon.presentation.model.TextUiModel
import ch.protonmail.android.mailcommon.presentation.model.string
import ch.protonmail.android.mailmessage.domain.model.MessageId
import ch.protonmail.android.mailmessage.presentation.R
import ch.protonmail.android.mailmessage.presentation.model.bottomsheet.DetailMoreActionsBottomSheetState
import ch.protonmail.android.mailmessage.presentation.model.bottomsheet.TavuMessageChoices
import ch.protonmail.android.uicomponents.BottomNavigationBarSpacer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import timber.log.Timber

@Composable
fun DetailMoreActionsBottomSheetContent(
    state: DetailMoreActionsBottomSheetState,
    actions: DetailMoreActionsBottomSheetContent.Actions
) {
    when (state) {
        is DetailMoreActionsBottomSheetState.Data -> DetailMoreActionsBottomSheetContent(
            uiModel = state.detailDataUiModel,
            replyActions = state.replyActions,
            messageActions = state.messageActions,
            moveActions = state.moveActions,
            genericActions = state.genericActions,
            customizeToolbarActionUiModel = state.customizeToolbarActionUiModel,
            actionCallbacks = actions
        )

        else -> ProtonCenteredProgress()
    }
}

@Composable
fun DetailMoreActionsBottomSheetContent(
    uiModel: DetailMoreActionsBottomSheetState.DetailDataUiModel,
    replyActions: ImmutableList<ActionUiModel>,
    messageActions: ImmutableList<ActionUiModel>,
    moveActions: ImmutableList<ActionUiModel>,
    genericActions: ImmutableList<ActionUiModel>,
    customizeToolbarActionUiModel: ActionUiModel?,
    actionCallbacks: DetailMoreActionsBottomSheetContent.Actions
) {
    // TAVU: in a conversation with several mails the menu asks for the mail the action is for
    val choices = uiModel.tavuMessageChoices
    var chosenAction by remember(uiModel) { mutableStateOf<ActionUiModel?>(null) }
    val pendingAction = chosenAction
    if (choices != null && pendingAction != null) {
        BackHandler { chosenAction = null }
        TavuMessageChooser(
            action = pendingAction,
            choices = choices,
            onAllChosen = { callbackForConversation(pendingAction.action, actionCallbacks).invoke() },
            onMessageChosen = { callbackForAction(pendingAction.action, actionCallbacks).invoke(MessageId(it)) },
            onCloseSheet = actionCallbacks.onCloseSheet
        )
        return
    }
    // asks only if the action exists for single mails
    val chooseIfNeeded: (ActionUiModel) -> Boolean = { action ->
        val isNeeded = choices?.messages.orEmpty().any { action.action in it.actions }
        if (isNeeded) chosenAction = action
        isNeeded
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
    ) {

        SheetTitle(
            modifier = Modifier.fillMaxWidth(),
            headerSubjectText = uiModel.headerSubjectText,
            onCloseSheetClicked = actionCallbacks.onCloseSheet
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = ProtonDimens.Spacing.Large
                )
                .verticalScroll(rememberScrollState())
        ) {

            // TAVU: in a conversation with one mail, the mail's own actions are part of the conversation's menu
            val messageId = uiModel.messageIdInConversation ?: uiModel.tavuSingleMessageId
            if ((messageId != null || choices != null) && replyActions.isNotEmpty()) {
                QuickReplyRow(replyActions) { actionUiModel ->
                    if (!chooseIfNeeded(actionUiModel) && messageId != null) {
                        callbackForAction(actionUiModel.action, actionCallbacks).invoke(MessageId(messageId))
                    }
                }
            }

            // TAVU: icon grid instead of one row per action
            val gridActions = messageActions + moveActions
            if (gridActions.isNotEmpty()) {
                TavuActionGrid(
                    modifier = Modifier.padding(top = ProtonDimens.Spacing.Large),
                    items = gridActions,
                    onItemClicked = { actionUiModel ->
                        if (!chooseIfNeeded(actionUiModel)) {
                            resolveCallbackForAction(
                                uiModel.messageIdInConversation,
                                actionUiModel.action,
                                actionCallbacks
                            )
                        }
                    }
                )
            }

            if (genericActions.isNotEmpty()) {
                ActionGroup(
                    modifier = Modifier.padding(top = ProtonDimens.Spacing.Large),
                    items = genericActions,
                    onItemClicked = { actionUiModel ->
                        if (!chooseIfNeeded(actionUiModel)) {
                            resolveCallbackForAction(messageId, actionUiModel.action, actionCallbacks)
                        }
                    }
                ) { action, onClick ->
                    ActionGroupItem(
                        icon = action.icon,
                        description = action.description.string(),
                        contentDescription = action.contentDescription.string(),
                        onClick = onClick
                    )
                }
            }

            if (customizeToolbarActionUiModel != null) {
                ActionGroup(
                    modifier = Modifier.padding(top = ProtonDimens.Spacing.Large),
                    items = persistentListOf(customizeToolbarActionUiModel),
                    onItemClicked = { actionUiModel ->
                        resolveCallbackForAction(uiModel.messageIdInConversation, actionUiModel.action, actionCallbacks)
                    }
                ) { action, onClick ->
                    ActionGroupItem(
                        icon = action.icon,
                        description = action.description.string(),
                        contentDescription = action.contentDescription.string(),
                        onClick = onClick
                    )
                }
            }
            BottomNavigationBarSpacer()
        }
    }
}

@Composable
private fun SheetTitle(
    modifier: Modifier,
    headerSubjectText: TextUiModel,
    onCloseSheetClicked: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = ProtonDimens.Spacing.Small,
                vertical = ProtonDimens.Spacing.Large
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier
                .weight(1f),
            text = headerSubjectText.string(),
            style = ProtonTheme.typography.titleLargeNorm,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(
            modifier = Modifier.size(ProtonDimens.DefaultButtonMinHeight),
            onClick = onCloseSheetClicked
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                tint = ProtonTheme.colors.iconNorm,
                contentDescription = null
            )
        }
    }
}

@Composable
private fun QuickReplyRow(replyActions: ImmutableList<ActionUiModel>, onActionClicked: (ActionUiModel) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ProtonDimens.Spacing.Standard)
    ) {
        for (action in replyActions) {
            QuickActionButton(
                modifier = Modifier.weight(1f),
                label = action.description.string(),
                icon = action.icon,
                onClick = { onActionClicked(action) }
            )
        }
    }
}

/** TAVU: "Which email?" with the mails [action] can be applied to, and "All emails" if that is possible too. */
@Composable
private fun TavuMessageChooser(
    action: ActionUiModel,
    choices: TavuMessageChoices,
    onAllChosen: () -> Unit,
    onMessageChosen: (String) -> Unit,
    onCloseSheet: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SheetTitle(
            modifier = Modifier.fillMaxWidth(),
            headerSubjectText = TextUiModel(
                R.string.tavu_choose_message_title,
                action.description.string()
            ),
            onCloseSheetClicked = onCloseSheet
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ProtonDimens.Spacing.Large)
                .clip(ProtonTheme.shapes.extraLarge)
                .background(ProtonTheme.colors.backgroundInvertedSecondary)
        ) {
            if (action.action in choices.conversationActions) {
                TavuChoiceRow(text = stringResource(R.string.tavu_choose_message_all), time = "", onClick = onAllChosen)
            }
            choices.messages.filter { action.action in it.actions }.forEach { message ->
                TavuChoiceRow(
                    text = message.sender,
                    time = message.time.string(),
                    onClick = { onMessageChosen(message.id) }
                )
            }
        }
        BottomNavigationBarSpacer()
    }
}

@Composable
private fun TavuChoiceRow(
    text: String,
    time: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(ProtonDimens.Spacing.Large),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = text,
            style = ProtonTheme.typography.bodyLargeNorm,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(text = time, style = ProtonTheme.typography.bodyMediumWeak)
    }
}

/** TAVU: the actions as icons with a short label, [TAVU_GRID_COLUMNS] in a row. */
@Composable
private fun TavuActionGrid(
    modifier: Modifier = Modifier,
    items: List<ActionUiModel>,
    onItemClicked: (ActionUiModel) -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ProtonTheme.shapes.extraLarge)
            .background(ProtonTheme.colors.backgroundInvertedSecondary)
    ) {
        items.chunked(TAVU_GRID_COLUMNS).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { item ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(role = Role.Button, onClick = { onItemClicked(item) })
                            .padding(
                                horizontal = ProtonDimens.Spacing.Small,
                                vertical = ProtonDimens.Spacing.Large
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painter = painterResource(id = item.icon),
                            contentDescription = null,
                            tint = ProtonTheme.colors.iconNorm
                        )
                        Spacer(modifier = Modifier.size(ProtonDimens.Spacing.Standard))
                        Text(
                            text = item.contentDescription.string(),
                            style = ProtonTheme.typography.bodySmall,
                            color = ProtonTheme.colors.textWeak,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // keeps the columns of an incomplete row aligned with the row above
                if (items.size > TAVU_GRID_COLUMNS) {
                    repeat(TAVU_GRID_COLUMNS - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private const val TAVU_GRID_COLUMNS = 4

@Composable
private fun QuickActionButton(
    modifier: Modifier = Modifier,
    label: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(ProtonTheme.shapes.extraLarge)
            .clickable(onClick = onClick)
            .height(MailDimens.DetailsMoreQuickReplyButtonSize)
            .background(
                color = ProtonTheme.colors.backgroundInvertedSecondary,
                shape = ProtonTheme.shapes.extraLarge
            )
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = label,
            tint = ProtonTheme.colors.iconNorm
        )
        Spacer(modifier = Modifier.size(ProtonDimens.Spacing.MediumLight))
        Text(
            text = label,
            style = ProtonTheme.typography.bodyMediumWeak,
            maxLines = 1
        )
    }
}

private fun resolveCallbackForAction(
    messageIdInConversation: String?,
    action: Action,
    actionCallbacks: DetailMoreActionsBottomSheetContent.Actions
) {
    if (messageIdInConversation != null) {
        callbackForAction(action, actionCallbacks).invoke(
            MessageId(messageIdInConversation)
        )
    } else {
        callbackForConversation(action, actionCallbacks).invoke()
    }
}

private fun callbackForConversation(
    action: Action,
    actionCallbacks: DetailMoreActionsBottomSheetContent.Actions
): () -> Unit = when (action) {
    Action.MarkRead -> actionCallbacks.onMarkReadConversation
    Action.MarkUnread -> actionCallbacks.onMarkUnreadConversation
    Action.Star -> actionCallbacks.onStarConversation
    Action.Unstar -> actionCallbacks.onUnStarConversation
    Action.Label -> actionCallbacks.onLabelConversation
    Action.Trash -> actionCallbacks.onMoveToTrashConversation
    Action.Archive -> actionCallbacks.onMoveToArchiveConversation
    Action.Inbox -> actionCallbacks.onMoveToInboxConversation
    Action.Delete -> actionCallbacks.onDeleteConversation
    Action.Spam -> actionCallbacks.onMoveToSpamConversation
    Action.Move -> actionCallbacks.onMoveConversation
    Action.Print -> actionCallbacks.onPrintConversation
    Action.SavePdf -> actionCallbacks.onSaveConversationAsPdf
    Action.CustomizeToolbar -> actionCallbacks.onCustomizeToolbar
    Action.Snooze -> actionCallbacks.onSnooze
    else -> {
        { Timber.d("Action not handled $action.") }
    }
}

private fun callbackForAction(
    action: Action,
    actionCallbacks: DetailMoreActionsBottomSheetContent.Actions
): (MessageId) -> Unit = when (action) {
    Action.Reply -> actionCallbacks.onReply
    Action.ReplyAll -> actionCallbacks.onReplyAll
    Action.Forward -> actionCallbacks.onForward
    Action.MarkUnread -> actionCallbacks.onMarkUnread
    Action.Star -> actionCallbacks.onStarMessage
    Action.Unstar -> actionCallbacks.onUnStarMessage
    Action.Label -> actionCallbacks.onLabel
    Action.ViewInLightMode -> actionCallbacks.onViewInLightMode
    Action.ViewInDarkMode -> actionCallbacks.onViewInDarkMode
    Action.Trash -> actionCallbacks.onMoveToTrash
    Action.Delete -> actionCallbacks.onDelete
    Action.Archive -> actionCallbacks.onMoveToArchive
    Action.Spam -> actionCallbacks.onMoveToSpam
    Action.Inbox -> actionCallbacks.onMoveToInbox
    Action.Move -> actionCallbacks.onMove
    Action.Print -> actionCallbacks.onPrint
    Action.ReportPhishing -> actionCallbacks.onReportPhishing
    Action.SavePdf -> actionCallbacks.onSaveMessageAsPdf
    Action.CustomizeToolbar -> actionCallbacks.onCustomizeMessageToolbar
    Action.ViewHeaders -> actionCallbacks.onViewHeaders
    Action.ViewHtml -> actionCallbacks.onViewHtml

    else -> {
        { Timber.d("Action not handled $action.") }
    }
}

object DetailMoreActionsBottomSheetContent {

    data class Actions(
        val onReply: (MessageId) -> Unit,
        val onReplyAll: (MessageId) -> Unit,
        val onForward: (MessageId) -> Unit,
        val onMarkUnread: (MessageId) -> Unit,
        val onStarMessage: (MessageId) -> Unit,
        val onUnStarMessage: (MessageId) -> Unit,
        val onLabel: (MessageId) -> Unit,
        val onViewInLightMode: (MessageId) -> Unit,
        val onViewInDarkMode: (MessageId) -> Unit,
        val onMoveToTrash: (MessageId) -> Unit,
        val onMoveToArchive: (MessageId) -> Unit,
        val onDelete: (MessageId) -> Unit,
        val onMoveToSpam: (MessageId) -> Unit,
        val onMoveToInbox: (MessageId) -> Unit,
        val onMove: (MessageId) -> Unit,
        val onPrint: (MessageId) -> Unit,
        val onReportPhishing: (MessageId) -> Unit,
        val onSaveMessageAsPdf: (MessageId) -> Unit,
        val onMarkReadConversation: () -> Unit,
        val onMarkUnreadConversation: () -> Unit,
        val onLabelConversation: () -> Unit,
        val onMoveToTrashConversation: () -> Unit,
        val onMoveToInboxConversation: () -> Unit,
        val onMoveToArchiveConversation: () -> Unit,
        val onDeleteConversation: () -> Unit,
        val onMoveToSpamConversation: () -> Unit,
        val onStarConversation: () -> Unit,
        val onUnStarConversation: () -> Unit,
        val onMoveConversation: () -> Unit,
        val onPrintConversation: () -> Unit,
        val onCloseSheet: () -> Unit,
        val onCustomizeToolbar: () -> Unit,
        val onCustomizeMessageToolbar: (MessageId) -> Unit,
        val onSaveConversationAsPdf: () -> Unit,
        val onSnooze: () -> Unit,
        val onViewHeaders: (MessageId) -> Unit,
        val onViewHtml: (MessageId) -> Unit
    )
}

@Preview(showBackground = true)
@Composable
private fun BottomSheetContentPreview() {
    ProtonTheme {
        DetailMoreActionsBottomSheetContent(
            state = DetailMoreActionsBottomSheetState.Data(
                detailDataUiModel = DetailMoreActionsBottomSheetState.DetailDataUiModel(
                    TextUiModel("Kudos on a Successful Completion of a Challenging Project!"),
                    "123"
                ),
                replyActions = persistentListOf(
                    ActionUiModel(Action.Reply),
                    ActionUiModel(Action.ReplyAll),
                    ActionUiModel(Action.Forward)
                ),
                messageActions = persistentListOf(
                    ActionUiModel(Action.Delete),
                    ActionUiModel(Action.Spam),
                    ActionUiModel(Action.Inbox),
                    ActionUiModel(Action.Archive)
                ),
                moveActions = persistentListOf(
                    ActionUiModel(Action.Move),
                    ActionUiModel(Action.Trash)
                ),
                genericActions = persistentListOf(
                    ActionUiModel(Action.ReportPhishing),
                    ActionUiModel(Action.Print)
                ),
                customizeToolbarActionUiModel = null
            ),
            actions = DetailMoreActionsBottomSheetContent.Actions(
                onReply = {},
                onReplyAll = {},
                onForward = {},
                onMarkUnread = {},
                onStarMessage = {},
                onUnStarMessage = {},
                onSaveMessageAsPdf = {},
                onLabel = {},
                onViewInLightMode = {},
                onViewInDarkMode = {},
                onMoveToTrash = {},
                onMoveToArchive = {},
                onDelete = {},
                onMoveToSpam = {},
                onMoveToInbox = {},
                onMove = {},
                onPrint = {},
                onReportPhishing = {},
                onMarkReadConversation = {},
                onMarkUnreadConversation = {},
                onLabelConversation = {},
                onMoveToTrashConversation = {},
                onMoveToInboxConversation = {},
                onMoveToArchiveConversation = {},
                onMoveToSpamConversation = {},
                onMoveConversation = {},
                onDeleteConversation = {},
                onUnStarConversation = {},
                onStarConversation = {},
                onPrintConversation = {},
                onCloseSheet = {},
                onCustomizeToolbar = {},
                onCustomizeMessageToolbar = {},
                onSaveConversationAsPdf = {},
                onSnooze = {},
                onViewHeaders = {},
                onViewHtml = {}
            )
        )
    }
}

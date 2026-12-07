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

package ch.protonmail.android.maildetail.presentation.ui.header

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import ch.protonmail.android.design.compose.theme.ProtonDimens
import ch.protonmail.android.design.compose.theme.ProtonTheme
import ch.protonmail.android.mailcommon.presentation.compose.MailDimens
import ch.protonmail.android.maildetail.presentation.R
import ch.protonmail.android.maildetail.presentation.model.MessageDetailHeaderUiModel
import ch.protonmail.android.mailmessage.domain.model.MessageId
import ch.protonmail.android.mailmessage.domain.model.MessageTheme
import ch.protonmail.android.mailmessage.domain.model.MessageThemeOptions

@Composable
fun MessageDetailHeaderActions(
    modifier: Modifier = Modifier,
    uiModel: MessageDetailHeaderUiModel,
    actions: MessageDetailHeader.Actions
) {
    val isSystemInDarkTheme = isSystemInDarkTheme()

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ProtonDimens.Spacing.Small)
    ) {

        // TAVU: "Reply" / "Reply all" as a word instead of the arrow, and "Forward" next to it
        if (uiModel.shouldShowQuickReply) {
            if (uiModel.recipientsCount > 1) {
                TavuTextActionButton(
                    modifier = Modifier.testTag(MessageDetailHeaderTestTags.ReplyAllButton),
                    textResource = R.string.action_reply_all,
                    onClick = { actions.onReplyAll(MessageId(uiModel.messageIdUiModel.id)) }
                )
            } else {
                TavuTextActionButton(
                    modifier = Modifier.testTag(MessageDetailHeaderTestTags.ReplyButton),
                    textResource = R.string.action_reply,
                    onClick = { actions.onReply(MessageId(uiModel.messageIdUiModel.id)) }
                )
            }
            MessageDetailHeaderButton(
                iconResource = R.drawable.ic_proton_forward,
                contentDescriptionResource = R.string.action_forward,
                onClick = { actions.tavuOnForward(MessageId(uiModel.messageIdUiModel.id)) }
            )
        }

        if (uiModel.hasMoreActions) {
            MoreActionButton(action = {
                actions.onMore(
                    MessageId(uiModel.messageIdUiModel.id),
                    MessageThemeOptions(
                        currentTheme = if (isSystemInDarkTheme) MessageTheme.Dark else MessageTheme.Light,
                        themeOverride = uiModel.themeOverride
                    )
                )
            })
        }
    }
}

/** TAVU: a header button with a word instead of an icon, in the look of the icon buttons. */
@Composable
private fun TavuTextActionButton(
    modifier: Modifier = Modifier,
    @StringRes textResource: Int,
    onClick: () -> Unit
) {
    OutlinedButton(
        modifier = modifier.height(MailDimens.MessageDetailsHeader.ButtonSize),
        shape = ProtonTheme.shapes.mediumLarge,
        border = BorderStroke(MailDimens.DefaultBorder, ProtonTheme.colors.borderNorm),
        contentPadding = PaddingValues(horizontal = ProtonDimens.Spacing.Medium),
        onClick = onClick
    ) {
        Text(
            text = stringResource(textResource),
            style = ProtonTheme.typography.labelLarge,
            color = ProtonTheme.colors.textNorm,
            maxLines = 1
        )
    }
}

@Composable
private fun MoreActionButton(action: () -> Unit) {
    MessageDetailHeaderButton(
        modifier = Modifier.testTag(MessageDetailHeaderTestTags.MoreButton),
        iconResource = R.drawable.ic_baseline_more_vert,
        contentDescriptionResource = R.string.more_button_content_description,
        onClick = action
    )
}

private val MessageDetailHeaderUiModel.recipientsCount
    get() = (toRecipients + ccRecipients + bccRecipients).toSet().size

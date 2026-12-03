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

package ch.protonmail.android.mailmailbox.presentation.mailbox

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ch.protonmail.android.design.compose.component.appbar.ProtonTopAppBar
import ch.protonmail.android.design.compose.theme.ProtonDimens
import ch.protonmail.android.design.compose.theme.ProtonTheme
import ch.protonmail.android.mailcommon.presentation.compose.MailDimens
import ch.protonmail.android.mailcommon.presentation.model.TextUiModel
import ch.protonmail.android.mailcommon.presentation.model.string
import ch.protonmail.android.mailmailbox.presentation.R
import ch.protonmail.android.mailmailbox.presentation.mailbox.MailboxTopAppBarTestTags.NavigationButton
import ch.protonmail.android.mailmailbox.presentation.mailbox.model.MailboxTopAppBarState
import ch.protonmail.android.mailupselling.domain.model.UpsellingEntryPoint
import ch.protonmail.android.mailupselling.presentation.model.UpsellingVisibility
import ch.protonmail.android.mailupselling.presentation.ui.PlusToUnlimitedMailButton
import ch.protonmail.android.mailupselling.presentation.ui.UpsellingMailButton
import me.proton.android.core.accountmanager.domain.model.CoreAccountAvatarItem
import me.proton.android.core.accountmanager.presentation.switcher.v1.AccountAvatar
import me.proton.core.util.kotlin.EMPTY_STRING

@Composable
fun MailboxTopAppBar(
    modifier: Modifier = Modifier,
    state: MailboxTopAppBarState,
    actions: MailboxTopAppBar.Actions,
    windowInsets: WindowInsets = WindowInsets.safeDrawing.only(
        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
    )
) {
    val uiModel = when (state) {
        is MailboxTopAppBarState.Loading -> UiModel.Empty
        is MailboxTopAppBarState.Data.DefaultMode -> UiModel(
            title = state.currentLabelName.string(),
            navigationIconRes = R.drawable.ic_proton_menu,
            navigationIconContentDescription = stringResource(
                id = R.string.mailbox_toolbar_menu_button_content_description
            ),
            shouldShowActions = true,
            accountAvatarItem = state.primaryAvatarItem
        )

        is MailboxTopAppBarState.Data.SelectionMode -> UiModel(
            title = pluralStringResource(
                id = R.plurals.mailbox_toolbar_selected_count,
                state.selectedCount,
                state.selectedCount
            ),
            navigationIconRes = R.drawable.ic_arrow_left,
            navigationIconContentDescription =
            stringResource(id = R.string.mailbox_toolbar_exit_selection_mode_button_content_description),
            shouldShowActions = false,
            accountAvatarItem = state.primaryAvatarItem
        )
    }

    val onNavigationIconClick = when (state) {
        is MailboxTopAppBarState.Loading, is MailboxTopAppBarState.Data.DefaultMode -> actions.onOpenMenu
        is MailboxTopAppBarState.Data.SelectionMode -> actions.onExitSelectionMode
    }

    ProtonTopAppBar(
        modifier = modifier.testTag(MailboxTopAppBarTestTags.RootItem),
        windowInsets = windowInsets,
        title = {
            // TAVU: search bar instead of the folder name (like Gmail); selection keeps its title
            if (state is MailboxTopAppBarState.Data.DefaultMode) {
                TavuSearchBar(
                    locationName = uiModel.title,
                    onSearchClick = actions.onSearchClick,
                    onLocationClick = actions.onTitleClick
                )
            } else {
                Text(
                    modifier = Modifier
                        .testTag(MailboxTopAppBarTestTags.LocationLabel)
                        .clickable(onClick = actions.onTitleClick),
                    text = uiModel.title,
                    style = ProtonTheme.typography.titleLargeMedium,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1
                )
            }
        },
        navigationIcon = {
            if (state !is MailboxTopAppBarState.Loading) {
                NavigationIcon(
                    uiModel = uiModel,
                    onNavigationIconClick = onNavigationIconClick
                )
            }
        },
        actions = {
            if (uiModel.shouldShowActions) {
                UpsellingMailButton(onClick = { type ->
                    actions.onNavigateToUpselling(UpsellingEntryPoint.Feature.Navbar, type)
                })
                PlusToUnlimitedMailButton(onClick = {
                    actions.onNavigateToUpselling(
                        UpsellingEntryPoint.Feature.PlusUnlimited,
                        UpsellingVisibility.Normal.Unlimited
                    )
                })
                Spacer(Modifier.size(ProtonDimens.Spacing.ModeratelyLarge))
                AccountAvatar(
                    accountItem = uiModel.accountAvatarItem,
                    onClick = actions.onAccountAvatarClicked
                )
                Spacer(Modifier.size(ProtonDimens.Spacing.Large))
            }
        }
    )
}

/**
 * TAVU: opens the search; the current folder stays visible at its end (tap: scroll to the top,
 * which upstream does on the title).
 */
@Composable
private fun TavuSearchBar(
    locationName: String,
    onSearchClick: () -> Unit,
    onLocationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ProtonDimens.DefaultButtonMinHeight)
            .clip(RoundedCornerShape(percent = 50))
            .background(ProtonTheme.colors.backgroundSecondary)
            .clickable(onClick = onSearchClick)
            .testTag(MailboxTopAppBarTestTags.TavuSearchBar)
            .padding(start = ProtonDimens.Spacing.Large),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            modifier = Modifier.size(ProtonDimens.IconSize.Medium),
            painter = painterResource(id = R.drawable.ic_mailbox_search),
            contentDescription = null,
            tint = ProtonTheme.colors.iconWeak
        )
        Text(
            modifier = Modifier
                .padding(horizontal = ProtonDimens.Spacing.Standard)
                .weight(1f),
            text = stringResource(id = R.string.mailbox_toolbar_search_button_content_description),
            style = ProtonTheme.typography.bodyLarge,
            color = ProtonTheme.colors.textWeak,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1
        )
        Text(
            modifier = Modifier
                .testTag(MailboxTopAppBarTestTags.LocationLabel)
                .widthIn(max = TavuLocationMaxWidth)
                .clickable(onClick = onLocationClick)
                .padding(
                    start = ProtonDimens.Spacing.Standard,
                    end = ProtonDimens.Spacing.Large,
                    top = ProtonDimens.Spacing.Standard,
                    bottom = ProtonDimens.Spacing.Standard
                ),
            text = locationName,
            style = ProtonTheme.typography.bodyMedium,
            color = ProtonTheme.colors.textWeak,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1
        )
    }
}

// TAVU: keeps long folder names from squeezing out the search hint
private val TavuLocationMaxWidth = 120.dp

@Composable
private fun NavigationIcon(uiModel: UiModel, onNavigationIconClick: () -> Unit) {
    IconButton(
        modifier = Modifier
            .testTag(NavigationButton)
            .size(ProtonDimens.DefaultButtonMinHeight),
        onClick = onNavigationIconClick
    ) {
        BadgedBox(
            badge = {
                if (uiModel.notificationDotVisible) {
                    Badge(
                        containerColor = ProtonTheme.colors.notificationError,
                        modifier = Modifier.size(MailDimens.NotificationDotSize)
                    )
                }
            }
        ) {
            Icon(
                painter = painterResource(id = uiModel.navigationIconRes),
                tint = ProtonTheme.colors.iconNorm,
                contentDescription = uiModel.navigationIconContentDescription
            )
        }
    }
}

object MailboxTopAppBar {

    data class Actions(
        val onOpenMenu: () -> Unit,
        val onExitSelectionMode: () -> Unit,
        val onTitleClick: () -> Unit,
        val onAccountAvatarClicked: () -> Unit,
        val onNavigateToUpselling: (entryPoint: UpsellingEntryPoint.Feature, type: UpsellingVisibility) -> Unit,
        val onSearchClick: () -> Unit = {} // TAVU
    )
}

private data class UiModel(
    val title: String,
    @DrawableRes val navigationIconRes: Int,
    val navigationIconContentDescription: String,
    val shouldShowActions: Boolean,
    val notificationDotVisible: Boolean = false,
    val accountAvatarItem: CoreAccountAvatarItem?
) {

    companion object {

        val Empty = UiModel(
            title = EMPTY_STRING,
            navigationIconRes = R.drawable.ic_proton_menu,
            navigationIconContentDescription = EMPTY_STRING,
            shouldShowActions = false,
            accountAvatarItem = null
        )
    }
}

@Composable
@Preview
fun LoadingMailboxTopAppBarPreview() {
    val state = MailboxTopAppBarState.Loading

    MailboxTopAppBar(
        state = state,
        actions = MailboxTopAppBar.Actions(
            onOpenMenu = {},
            onExitSelectionMode = {},
            onTitleClick = {},
            onAccountAvatarClicked = {},
            onNavigateToUpselling = { _, _ -> }
        )
    )
}

@Composable
@Preview
fun MailboxTopAppBarPreview() {
    val state = MailboxTopAppBarState.Data.DefaultMode(
        TextUiModel("Inbox"),
        CoreAccountAvatarItem(
            "A"
        )
    )

    MailboxTopAppBar(
        state = state,
        actions = MailboxTopAppBar.Actions(
            onOpenMenu = {},
            onExitSelectionMode = {},
            onTitleClick = {},
            onAccountAvatarClicked = {},
            onNavigateToUpselling = { _, _ -> }
        )
    )
}

object MailboxTopAppBarTestTags {

    const val RootItem = "TopAppBarRootItem"
    const val NavigationButton = "NavigationButton"
    const val LocationLabel = "LocationLabel"
    const val ComposerButton = "ComposerButton"
    const val TavuSearchBar = "TavuSearchBar"
}

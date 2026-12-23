package ch.protonmail.android.mailsettings.presentation.appsettings.tavu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import ch.protonmail.android.design.compose.component.ProtonSettingsToggleItem
import ch.protonmail.android.design.compose.theme.ProtonDimens
import ch.protonmail.android.design.compose.theme.ProtonTheme
import ch.protonmail.android.mailcommon.domain.TavuMailSettings
import ch.protonmail.android.mailsettings.presentation.R
import ch.protonmail.android.mailsettings.presentation.settings.SettingsItemDivider

/** TAVU: mark as read on archive and trash; "Trash" button of the notifications. */
@Composable
fun TavuMailActionsSettingItem(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var marksRead by remember { mutableStateOf(TavuMailSettings.marksReadOnMove(context)) }
    var hasTrash by remember { mutableStateOf(TavuMailSettings.hasTrashInNotification(context)) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = ProtonTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(),
        colors = CardDefaults.cardColors().copy(
            containerColor = ProtonTheme.colors.backgroundInvertedSecondary
        )
    ) {
        Column {
            ProtonSettingsToggleItem(
                modifier = Modifier.padding(ProtonDimens.Spacing.Large),
                name = stringResource(id = R.string.tavu_settings_mark_read_on_move),
                hint = stringResource(id = R.string.tavu_settings_mark_read_on_move_hint),
                value = marksRead,
                onToggle = {
                    marksRead = it
                    TavuMailSettings.setMarksReadOnMove(context, it)
                }
            )
            SettingsItemDivider()
            ProtonSettingsToggleItem(
                modifier = Modifier.padding(ProtonDimens.Spacing.Large),
                name = stringResource(id = R.string.tavu_settings_notification_trash),
                hint = stringResource(id = R.string.tavu_settings_notification_trash_hint),
                value = hasTrash,
                onToggle = {
                    hasTrash = it
                    TavuMailSettings.setHasTrashInNotification(context, it)
                }
            )
        }
    }
}

package ch.protonmail.android.mailsettings.presentation.appsettings.tavu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import ch.protonmail.android.design.compose.component.ProtonAlertDialog
import ch.protonmail.android.design.compose.component.ProtonAlertDialogButton
import ch.protonmail.android.design.compose.component.ProtonAppSettingsItemInvert
import ch.protonmail.android.design.compose.theme.ProtonDimens
import ch.protonmail.android.design.compose.theme.ProtonTheme
import ch.protonmail.android.mailnotifications.tavu.TavuMailCheck
import ch.protonmail.android.mailsettings.presentation.R
import ch.protonmail.android.mailsettings.presentation.settings.SettingsItemDivider

/** TAVU: how often the app looks for new mails, on Wi-Fi and on mobile data (there is no push). */
@Composable
fun TavuMailCheckSettingItem(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var wifiMinutes by remember { mutableIntStateOf(TavuMailCheck.wifiMinutes(context)) }
    var mobileMinutes by remember { mutableIntStateOf(TavuMailCheck.mobileMinutes(context)) }
    var choosing by remember { mutableStateOf<Network?>(null) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = ProtonTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(),
        colors = CardDefaults.cardColors().copy(
            containerColor = ProtonTheme.colors.backgroundInvertedSecondary
        )
    ) {
        Column {
            ProtonAppSettingsItemInvert(
                name = stringResource(id = R.string.tavu_settings_mail_check_wifi),
                hint = intervalText(wifiMinutes),
                onClick = { choosing = Network.Wifi },
                icon = {}
            )
            SettingsItemDivider()
            ProtonAppSettingsItemInvert(
                name = stringResource(id = R.string.tavu_settings_mail_check_mobile),
                hint = intervalText(mobileMinutes),
                onClick = { choosing = Network.Mobile },
                icon = {}
            )
        }
    }

    when (choosing) {
        Network.Wifi -> IntervalDialog(
            title = stringResource(id = R.string.tavu_settings_mail_check_wifi),
            selected = wifiMinutes,
            onSelect = {
                wifiMinutes = it
                TavuMailCheck.setWifiMinutes(context, it)
                choosing = null
            },
            onDismiss = { choosing = null }
        )
        Network.Mobile -> IntervalDialog(
            title = stringResource(id = R.string.tavu_settings_mail_check_mobile),
            selected = mobileMinutes,
            onSelect = {
                mobileMinutes = it
                TavuMailCheck.setMobileMinutes(context, it)
                choosing = null
            },
            onDismiss = { choosing = null }
        )
        null -> Unit
    }
}

private enum class Network { Wifi, Mobile }

@Composable
private fun IntervalDialog(
    title: String,
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    // Proton's dialog: the plain Material one has no background in Proton's theme
    ProtonAlertDialog(
        onDismissRequest = onDismiss,
        title = title,
        text = {
            Column {
                Text(
                    modifier = Modifier.padding(bottom = ProtonDimens.Spacing.Medium),
                    text = stringResource(id = R.string.tavu_settings_mail_check_hint),
                    style = ProtonTheme.typography.bodyMedium,
                    color = ProtonTheme.colors.textWeak
                )
                TavuMailCheck.intervalChoices.forEach { minutes ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(minutes) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = minutes == selected,
                            onClick = { onSelect(minutes) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = ProtonTheme.colors.interactionBrandDefaultNorm
                            )
                        )
                        Text(text = intervalText(minutes), color = ProtonTheme.colors.textNorm)
                    }
                }
            }
        },
        confirmButton = {
            ProtonAlertDialogButton(R.string.presentation_alert_cancel) { onDismiss() }
        }
    )
}

@Composable
private fun intervalText(minutes: Int): String = when {
    minutes <= 0 -> stringResource(id = R.string.tavu_settings_mail_check_never)
    minutes == 60 -> stringResource(id = R.string.tavu_settings_mail_check_hour)
    minutes % 60 == 0 -> stringResource(id = R.string.tavu_settings_mail_check_hours, minutes / 60)
    else -> stringResource(id = R.string.tavu_settings_mail_check_minutes, minutes)
}

package ch.protonmail.android.mailsettings.presentation.appsettings.tavu

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ch.protonmail.android.design.compose.component.ProtonSettingsToggleItem
import ch.protonmail.android.design.compose.theme.ProtonDimens
import ch.protonmail.android.design.compose.theme.ProtonTheme
import ch.protonmail.android.mailsettings.domain.usecase.privacy.ObservePreventScreenshotsSetting
import ch.protonmail.android.mailsettings.domain.usecase.privacy.UpdatePreventScreenshotsSetting
import ch.protonmail.android.mailsettings.presentation.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * TAVU: "Allow screenshots and app preview". Upstream's setting "Prevent taking screenshots" is
 * stored and applied (SecureActivityLifecycleCallbacks), but no screen leads to it any more. Sign-in
 * screens and the PIN lock stay protected either way.
 */
@Composable
fun TavuScreenshotsSettingItem(
    modifier: Modifier = Modifier,
    viewModel: TavuScreenshotsSettingViewModel = hiltViewModel()
) {
    val allowed by viewModel.allowed.collectAsStateWithLifecycle()
    val value = allowed ?: return
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = ProtonTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(),
        colors = CardDefaults.cardColors().copy(
            containerColor = ProtonTheme.colors.backgroundInvertedSecondary
        )
    ) {
        ProtonSettingsToggleItem(
            modifier = Modifier.padding(ProtonDimens.Spacing.Large),
            name = stringResource(id = R.string.tavu_settings_allow_screenshots),
            hint = stringResource(id = R.string.tavu_settings_allow_screenshots_hint),
            value = value,
            onToggle = viewModel::setAllowed
        )
    }
}

@HiltViewModel
class TavuScreenshotsSettingViewModel @Inject constructor(
    observePreventScreenshotsSetting: ObservePreventScreenshotsSetting,
    private val updatePreventScreenshotsSetting: UpdatePreventScreenshotsSetting
) : ViewModel() {

    /** null while loading or when the setting cannot be read. */
    val allowed: StateFlow<Boolean?> = observePreventScreenshotsSetting()
        .map { result -> result.getOrNull()?.let { !it.isEnabled } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setAllowed(allowed: Boolean) {
        viewModelScope.launch { updatePreventScreenshotsSetting(!allowed) }
    }
}

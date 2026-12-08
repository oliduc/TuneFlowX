@file:Suppress("MatchingDeclarationName")

package com.tuneflow.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tuneflow.core.design.AppLanguage
import com.tuneflow.core.design.LanguageStore
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.ThemePreviewColors
import com.tuneflow.core.design.Translations
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.TuneFlowThemeDefinition
import com.tuneflow.core.design.TuneFlowThemes
import com.tuneflow.core.design.compactOr
import com.tuneflow.core.design.fingerTarget
import com.tuneflow.core.design.focusOutline
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.AppearanceMode
import com.tuneflow.core.network.MotionPreference
import com.tuneflow.feature.browse.downloads.Downloads

@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("CyclomaticComplexMethod")
internal fun AppSettingsDialog(
    currentThemeId: String,
    onPreviewTheme: (String) -> Unit,
    onSaveTheme: (String) -> Unit,
    onCancelTheme: () -> Unit,
    currentMotionPreference: MotionPreference = MotionPreference.System,
    onMotionPreferenceSelected: ((MotionPreference) -> Unit)? = null,
    onOpenLog: (() -> Unit)? = null,
    currentAppearance: AppearanceMode = AppearanceMode.Dark,
    onAppearanceSelected: ((AppearanceMode) -> Unit)? = null,
    onRefreshLibrary: (() -> Unit)? = null,
    downloads: Downloads? = null,
) {
    var selectedThemeId by rememberSaveable { mutableStateOf(currentThemeId) }
    var selectedMotion by rememberSaveable { mutableStateOf(currentMotionPreference) }
    val initialFocusRequester = remember { FocusRequester() }
    val initialIndex =
        remember {
            val idx = TuneFlowThemes.all.indexOfFirst { it.id.rawId.equals(currentThemeId, ignoreCase = true) }
            if (idx >= 0) idx else 0
        }
    var hasRequestedInitialFocus by rememberSaveable { mutableStateOf(false) }

    // Measured on the application's window: the one of a dialog can be given more height than it shows.
    val density = LocalDensity.current
    val safeInsets = WindowInsets.safeDrawing
    val visibleHeightPx = LocalView.current.rootView.height - safeInsets.getTop(density) - safeInsets.getBottom(density)

    Dialog(
        onDismissRequest = onCancelTheme,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val portrait = LocalPortraitScreen.current
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.78f)),
            contentAlignment = if (portrait) Alignment.TopCenter else Alignment.Center,
        ) {
            // Inside the dialog, so that the card to focus exists when focus is requested.
            LaunchedEffect(Unit) {
                if (!hasRequestedInitialFocus) {
                    hasRequestedInitialFocus = true
                    initialFocusRequester.requestFocus()
                }
            }

            TuneFlowScaledContent(scaleFactor = screenScale()) {
                Column(
                    modifier =
                        Modifier
                            .then(
                                if (portrait) {
                                    val visibleHeight = with(LocalDensity.current) { visibleHeightPx.toDp() }
                                    Modifier
                                        .safeDrawingPadding()
                                        .padding(PORTRAIT_MARGIN)
                                        .fillMaxWidth()
                                        // The last buttons must stay reachable by scrolling.
                                        .heightIn(max = visibleHeight - PORTRAIT_MARGIN * 2)
                                } else {
                                    Modifier.width(760.dp)
                                },
                            )
                            .clip(TuneFlowShapes.panel)
                            .background(MaterialTheme.colorScheme.surface)
                            .verticalScroll(rememberScrollState())
                            .padding(compactOr(18.dp, 28.dp)),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                ) {
                    Text(
                        text = tr("Settings"),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    LanguageSection(onFocus = { onPreviewTheme(selectedThemeId) })

                    if (onAppearanceSelected != null) {
                        AppearanceSection(
                            current = currentAppearance,
                            onSelect = onAppearanceSelected,
                            onFocus = { onPreviewTheme(selectedThemeId) },
                        )
                    }

                    Text(
                        text = tr("Themes"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text =
                            if (LocalCompactScreen.current) {
                                tr("Tap a theme to check it, then tap Save.")
                            } else {
                                tr("Navigate with cursor up/down to preview. Click a theme to check it, then press Save.")
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TuneFlowThemes.all.forEachIndexed { index, theme ->
                            ThemeSelectionCard(
                                theme = theme,
                                isChecked = theme.id.rawId.equals(selectedThemeId, ignoreCase = true),
                                isApplied = theme.id.rawId.equals(currentThemeId, ignoreCase = true),
                                onClick = {
                                    selectedThemeId = theme.id.rawId
                                    onPreviewTheme(theme.id.rawId)
                                },
                                onFocus = {
                                    onPreviewTheme(theme.id.rawId)
                                },
                                modifier =
                                    if (index == initialIndex) {
                                        Modifier.focusRequester(initialFocusRequester)
                                    } else {
                                        Modifier
                                    },
                            )
                        }
                    }

                    if (onMotionPreferenceSelected != null) {
                        Spacer(Modifier.height(TuneFlowSpacing.xxs))
                        Text(
                            text = tr("Motion"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MotionPreference.entries.forEach { option ->
                                MotionSelectionChip(
                                    option = option,
                                    isSelected = option == selectedMotion,
                                    onSelect = {
                                        selectedMotion = option
                                        onMotionPreferenceSelected(option)
                                    },
                                    onFocus = {
                                        onPreviewTheme(selectedThemeId)
                                    },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(TuneFlowSpacing.xxs))
                    FullScreenDelaySection(onFocus = { onPreviewTheme(selectedThemeId) })

                    // A television keeps closing the application when leaving it.
                    if (LocalCompactScreen.current) {
                        BackgroundPlaybackSection(onFocus = { onPreviewTheme(selectedThemeId) })
                    }

                    if (downloads != null) {
                        DownloadSettingsSection(downloads = downloads, onFocus = { onPreviewTheme(selectedThemeId) })
                    }

                    if (onRefreshLibrary != null) {
                        RefreshLibrarySection(onRefresh = onRefreshLibrary, onFocus = { onPreviewTheme(selectedThemeId) })
                    }

                    if (onOpenLog != null) {
                        TuneFlowActionSurface(
                            onClick = onOpenLog,
                            shape = TuneFlowShapes.row,
                            contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s),
                            onFocusedChange = { if (it) onPreviewTheme(selectedThemeId) },
                            modifier = Modifier.semantics(mergeDescendants = true) { role = Role.Button },
                        ) {
                            Text(
                                text = tr("Show the log"),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Spacer(Modifier.height(TuneFlowSpacing.xs))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.m, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TuneFlowActionSurface(
                            onClick = onCancelTheme,
                            shape = TuneFlowShapes.button,
                            contentPadding = PaddingValues(horizontal = TuneFlowSpacing.l, vertical = TuneFlowSpacing.s),
                            modifier =
                                Modifier
                                    .onFocusChanged { if (it.isFocused) onPreviewTheme(selectedThemeId) }
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = tr("Cancel and discard theme preview")
                                    },
                        ) {
                            Text(
                                text = tr("Cancel"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        TuneFlowActionSurface(
                            onClick = { onSaveTheme(selectedThemeId) },
                            accent = true,
                            shape = TuneFlowShapes.button,
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = TuneFlowSpacing.s),
                            modifier =
                                Modifier
                                    .onFocusChanged { if (it.isFocused) onPreviewTheme(selectedThemeId) }
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = tr("Save and apply selected theme")
                                    },
                        ) {
                            Text(
                                text = tr("Save"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val PORTRAIT_MARGIN = 12.dp

/** Dark or light pages; "Automatic" follows the setting of the device. Applied at once. */
@Composable
private fun AppearanceSection(
    current: AppearanceMode,
    onSelect: (AppearanceMode) -> Unit,
    onFocus: () -> Unit,
) {
    Text(
        text = tr("Appearance"),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        AppearanceMode.entries.forEach { mode ->
            val isSelected = mode == current
            val label =
                tr(
                    when (mode) {
                        AppearanceMode.System -> "Automatic"
                        AppearanceMode.Light -> "Light"
                        AppearanceMode.Dark -> "Dark"
                    },
                )
            TuneFlowActionSurface(
                onClick = { onSelect(mode) },
                selected = isSelected,
                shape = TuneFlowShapes.row,
                contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s),
                onFocusedChange = { if (it) onFocus() },
                modifier =
                    Modifier.semantics(mergeDescendants = true) {
                        role = Role.RadioButton
                        selected = isSelected
                    },
            ) {
                Text(
                    text = if (isSelected) "✓ $label" else label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun LanguageSection(onFocus: () -> Unit) {
    val context = LocalContext.current
    Text(
        text = tr("Language"),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        AppLanguage.entries.forEach { language ->
            val isSelected = language == Translations.language
            TuneFlowActionSurface(
                onClick = { LanguageStore.select(context, language) },
                selected = isSelected,
                shape = TuneFlowShapes.row,
                contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s),
                onFocusedChange = { if (it) onFocus() },
                modifier =
                    Modifier.semantics(mergeDescendants = true) {
                        role = Role.RadioButton
                        selected = isSelected
                    },
            ) {
                Text(
                    text = if (isSelected) "✓ ${language.nativeName}" else language.nativeName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
@Suppress("CyclomaticComplexMethod")
private fun ThemeSelectionCard(
    theme: TuneFlowThemeDefinition,
    isChecked: Boolean,
    isApplied: Boolean,
    onClick: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .fingerTarget()
                .clip(TuneFlowShapes.row)
                .background(
                    when {
                        focused -> MaterialTheme.colorScheme.surfaceVariant
                        isChecked -> MaterialTheme.colorScheme.surfaceContainerHigh
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                )
                .focusOutline(focused, TuneFlowShapes.row, restingColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
                .onFocusChanged { focusState ->
                    focused = focusState.isFocused
                    if (focusState.isFocused) {
                        onFocus()
                    }
                }
                .clickable(
                    role = Role.Checkbox,
                    onClick = onClick,
                )
                .semantics {
                    role = Role.Checkbox
                    selected = isChecked
                    contentDescription =
                        tr("{0} theme. {1}. ", tr(theme.displayName), tr(theme.description)) +
                        (if (isChecked) tr("Checked. ") else tr("Unchecked. ")) +
                        (if (isApplied) tr("Currently applied.") else "")
                }
                .focusable()
                .padding(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemeCheckbox(isChecked = isChecked)

        ThemeColorSwatches(previewColors = theme.previewColors)

        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr(theme.displayName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                ThemeStatusBadge(isApplied = isApplied, isChecked = isChecked)
            }
            Text(
                text = tr(theme.description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ThemeCheckbox(
    isChecked: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    if (isChecked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    },
                )
                .border(
                    width = 2.dp,
                    color =
                        if (isChecked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    shape = RoundedCornerShape(6.dp),
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (isChecked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ThemeStatusBadge(
    isApplied: Boolean,
    isChecked: Boolean,
) {
    if (isApplied) {
        Box(
            modifier =
                Modifier
                    .clip(TuneFlowShapes.avatar)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = TuneFlowSpacing.xs, vertical = 2.dp),
        ) {
            Text(
                text = tr("Active"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Medium,
            )
        }
    } else if (isChecked) {
        Box(
            modifier =
                Modifier
                    .clip(TuneFlowShapes.avatar)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = TuneFlowSpacing.xs, vertical = 2.dp),
        ) {
            Text(
                text = tr("Checked"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun ThemeColorSwatches(
    previewColors: ThemePreviewColors,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SwatchCircle(color = previewColors.background, label = tr("Background"))
        SwatchCircle(color = previewColors.highlight, label = tr("Highlight"))
        SwatchCircle(color = previewColors.text, label = tr("Text"))
    }
}

@Composable
private fun SwatchCircle(
    color: Color,
    label: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
                .semantics { contentDescription = label },
    )
}

@Composable
private fun MotionSelectionChip(
    option: MotionPreference,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onFocus: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val label =
        when (option) {
            MotionPreference.System -> tr("System Default")
            MotionPreference.Always -> tr("Reduced Motion (On)")
            MotionPreference.Never -> tr("Standard Motion (Off)")
        }

    Box(
        modifier =
            Modifier
                .clip(TuneFlowShapes.row)
                .background(
                    when {
                        focused -> MaterialTheme.colorScheme.surfaceVariant
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                )
                .focusOutline(focused, TuneFlowShapes.row, restingColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) {
                        onFocus()
                    }
                }
                .clickable(role = Role.RadioButton, onClick = onSelect)
                .semantics {
                    role = Role.RadioButton
                    selected = isSelected
                    contentDescription = "$label. ${if (isSelected) tr("Selected.") else ""}"
                }
                .focusable()
                .padding(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color =
                if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
        )
    }
}

@file:Suppress("MatchingDeclarationName")

package com.tuneflow.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.LocalPortraitScreen
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.fingerTarget
import com.tuneflow.core.design.focusRing
import com.tuneflow.core.design.tr
import com.tuneflow.core.design.trMessage

internal data class AppBuildInfo(
    val appName: String,
    val versionName: String,
    val versionCode: Int,
    val applicationId: String,
    val channel: String,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppAboutDialog(
    buildInfo: AppBuildInfo,
    updateCheckState: AppUpdateCheckUiState,
    onCheckForUpdates: () -> Unit,
    onDismiss: () -> Unit,
    accountUsername: String? = null,
    accountServerUrl: String? = null,
    onLogout: () -> Unit = {},
    onOpenSettings: (() -> Unit)? = null,
) {
    val checking = updateCheckState == AppUpdateCheckUiState.Checking
    val primaryFocusRequester = remember { FocusRequester() }
    val cancelLogoutFocusRequester = remember { FocusRequester() }
    var showLogoutConfirmation by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Inside the dialog, so that the button to focus exists when focus is requested.
        LaunchedEffect(checking, showLogoutConfirmation) {
            if (showLogoutConfirmation) {
                cancelLogoutFocusRequester.requestFocus()
            } else {
                primaryFocusRequester.requestFocus()
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.78f)),
            contentAlignment = Alignment.Center,
        ) {
            // A phone is too low for the usual size.
            val portrait = LocalPortraitScreen.current
            val scale =
                when {
                    portrait -> TUNEFLOW_PORTRAIT_SCALE
                    LocalCompactScreen.current -> TUNEFLOW_SCREEN_SCALE
                    else -> 1f
                }
            TuneFlowScaledContent(scaleFactor = scale) {
                Column(
                    modifier =
                        Modifier
                            .then(
                                if (portrait) {
                                    Modifier.safeDrawingPadding().padding(TuneFlowSpacing.s).fillMaxWidth()
                                } else {
                                    Modifier.width(ABOUT_WIDTH)
                                },
                            )
                            .clip(TuneFlowShapes.panel)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                ) {
                    if (showLogoutConfirmation) {
                        Text(
                            text = tr("Log Out of TuneFlowX?"),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = aboutLogoutConfirmationMessage(accountUsername),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s, Alignment.End),
                        ) {
                            OutlinedButton(
                                onClick = { showLogoutConfirmation = false },
                                shape = TuneFlowShapes.row,
                                modifier = Modifier.fingerTarget().focusRing(TuneFlowShapes.row).focusRequester(cancelLogoutFocusRequester),
                            ) {
                                Text(tr("Cancel"))
                            }
                            Button(
                                onClick = onLogout,
                                modifier = Modifier.fingerTarget().focusRing(TuneFlowShapes.row),
                                shape = TuneFlowShapes.row,
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                            ) {
                                Text(tr("Log Out"))
                            }
                        }
                    } else {
                        Column(
                            modifier =
                                Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                        ) {
                            Text(
                                text = tr("About {0}", buildInfo.appName),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            AppBuildDetails(buildInfo)
                            if (!accountUsername.isNullOrBlank() || !accountServerUrl.isNullOrBlank()) {
                                AppAccountDetails(accountUsername, accountServerUrl)
                            }
                            Text(
                                text = aboutUpdateStatus(updateCheckState),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            if (checking) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            LatestReleaseNotes(updateCheckState)
                        }
                        // On a narrow screen the last buttons go to a second line.
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
                            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                        ) {
                            OutlinedButton(
                                onClick = { showLogoutConfirmation = true },
                                modifier = Modifier.fingerTarget().focusRing(TuneFlowShapes.row),
                                shape = TuneFlowShapes.row,
                            ) {
                                Text(tr("Log Out"))
                            }
                            if (onOpenSettings != null) {
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.fingerTarget().focusRing(TuneFlowShapes.row),
                                    shape = TuneFlowShapes.row,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(TuneFlowSpacing.xs))
                                    Text(tr("Settings"))
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = TuneFlowShapes.row,
                                modifier =
                                    Modifier.fingerTarget().focusRing(TuneFlowShapes.row).then(
                                        if (checking) Modifier.focusRequester(primaryFocusRequester) else Modifier,
                                    ),
                            ) {
                                Text(tr("Close"))
                            }
                            Button(
                                onClick = onCheckForUpdates,
                                enabled = !checking,
                                shape = TuneFlowShapes.row,
                                modifier =
                                    Modifier.fingerTarget().focusRing(TuneFlowShapes.row).then(
                                        if (checking) Modifier else Modifier.focusRequester(primaryFocusRequester),
                                    ),
                            ) {
                                Text(if (checking) tr("Checking…") else tr("Check for Updates"))
                            }
                        }
                    }
                }
            }
        }
    }
}

private val ABOUT_WIDTH = 860.dp

@Composable
private fun AppAccountDetails(
    username: String?,
    serverUrl: String?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs)) {
        if (!username.isNullOrBlank()) {
            AppBuildDetailRow(tr("Account"), username)
        }
        if (!serverUrl.isNullOrBlank()) {
            AppBuildDetailRow(tr("Server"), serverUrl)
        }
    }
}

@Composable
private fun AppBuildDetails(buildInfo: AppBuildInfo) {
    Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs)) {
        AppBuildDetailRow(tr("Version"), buildInfo.versionName)
        AppBuildDetailRow(tr("Version code"), buildInfo.versionCode.toString())
        AppBuildDetailRow(tr("Channel"), tr(buildInfo.channel))
        AppBuildDetailRow(tr("Package"), buildInfo.applicationId)
    }
}

@Composable
private fun AppBuildDetailRow(
    label: String,
    value: String,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(if (LocalPortraitScreen.current) 120.dp else 170.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LatestReleaseNotes(updateCheckState: AppUpdateCheckUiState) {
    val release = (updateCheckState as? AppUpdateCheckUiState.Complete)?.release ?: return
    val notes = release.releaseNotes
    if (notes.isNullOrBlank()) {
        Text(
            text = tr("No changelog was published for this version."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        AppReleaseNotes(notes)
    }
}

internal fun aboutLogoutConfirmationMessage(accountUsername: String?): String =
    if (!accountUsername.isNullOrBlank()) {
        tr(
            "Are you sure you want to log out of {0}? Playback will stop and you will return to the sign-in screen.",
            accountUsername,
        )
    } else {
        tr("Are you sure you want to log out? Playback will stop and you will return to the sign-in screen.")
    }

internal fun aboutUpdateStatus(state: AppUpdateCheckUiState): String =
    when (state) {
        AppUpdateCheckUiState.Idle -> tr("Latest release has not been checked yet.")
        AppUpdateCheckUiState.Checking -> tr("Checking the latest GitHub release…")
        is AppUpdateCheckUiState.Failed -> trMessage(state.message)
        is AppUpdateCheckUiState.Complete ->
            when {
                state.updateAvailable -> tr("Update {0} is available.", state.release.version)
                else -> tr("TuneFlowX is up to date. Latest version: {0}.", state.release.version)
            }
    }

package com.tuneflow.tv

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.Translations
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowArtwork
import com.tuneflow.core.design.TuneFlowButtonPadding
import com.tuneflow.core.design.TuneFlowFocusableCard
import com.tuneflow.core.design.TuneFlowIcons
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.compactOr
import com.tuneflow.core.design.tr
import com.tuneflow.core.design.trCount
import com.tuneflow.core.network.radio.RadioFilter
import com.tuneflow.core.network.radio.RadioStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private const val MAX_FILE_CHARACTERS = 512 * 1024

/** The radio page: the listener's own stations, and the public directory of every country. */
@Composable
internal fun RadioScreen(playingId: String?) {
    val radio = LocalRadio.current ?: return
    val viewModel = radio.viewModel
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val liveLabel = tr("Live")
    val chooseFile = rememberListFilePicker(viewModel)

    BackHandler(enabled = state.organising) { viewModel.setOrganising(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(compactOr(6.dp, 10.dp)),
    ) {
        RadioHeader(state, viewModel)
        RadioNotice(state)
        RadioAlarmSection(station = null)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.tab == RadioTab.Explore ->
                    RadioExplorer(state, viewModel, playingId) { index -> radio.listen(state.results, index, liveLabel) }
                state.organising -> RadioOrganiser(state.stations, viewModel, chooseFile)
                state.loaded && state.stations.isEmpty() -> RadioWelcome(viewModel, chooseFile)
                else -> RadioGrid(state.stations, playingId) { index -> radio.listen(state.stations, index, liveLabel) }
            }
        }
    }

    state.addition?.let { RadioAddressDialog(it, viewModel::addAddress, viewModel::closeAddition) }
}

/** Opens a list of stations from a file; null where there is no way to pick one, as on a television. */
@Composable
private fun rememberListFilePicker(viewModel: RadioViewModel): (() -> Unit)? {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val text = readText(context, uri)
                    if (text == null) viewModel.reportImportFailure() else viewModel.importList(text)
                }
            }
        }
    if (!LocalCompactScreen.current) return null
    return {
        try {
            launcher.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            viewModel.reportImportFailure()
        }
    }
}

private suspend fun readText(
    context: Context,
    uri: Uri,
): String? =
    withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                val buffer = CharArray(MAX_FILE_CHARACTERS)
                var length = 0
                while (length < buffer.size) {
                    val read = reader.read(buffer, length, buffer.size - length)
                    if (read < 0) break
                    length += read
                }
                String(buffer, 0, length)
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

@Composable
private fun RadioHeader(
    state: RadioUiState,
    viewModel: RadioViewModel,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
        RadioTab.entries.forEach { tab ->
            val label = tr(if (tab == RadioTab.Mine) "My radios" else "Explore")
            val isSelected = tab == state.tab
            TuneFlowActionSurface(
                onClick = { viewModel.selectTab(tab) },
                selected = isSelected,
                modifier =
                    Modifier.semantics {
                        role = Role.Tab
                        selected = isSelected
                        contentDescription = tr("{0} view. ", label) + if (isSelected) tr("Selected.") else ""
                    },
                contentPadding = TuneFlowButtonPadding.standard,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
        if (state.tab == RadioTab.Mine && state.stations.isNotEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                RadioButtonLabel(
                    label = tr(if (state.organising) "Done" else "Organise"),
                    onClick = { viewModel.setOrganising(!state.organising) },
                )
            }
        }
    }
}

@Composable
private fun RadioNotice(state: RadioUiState) {
    val added = state.addedCount
    val serverNotice = state.serverNotice
    when {
        serverNotice != null -> Text(tr(serverNotice), color = MaterialTheme.colorScheme.error)
        state.importFailed ->
            Text(tr("This file does not list any radio."), color = MaterialTheme.colorScheme.error)
        added != null ->
            Text(
                text = trCount(added, "{0} radio added", "{0} radios added"),
                color = MaterialTheme.colorScheme.primary,
            )
    }
}

@Composable
private fun RadioWelcome(
    viewModel: RadioViewModel,
    chooseFile: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s)) {
        Text(
            text = tr("No radio yet. Explore the radios of every country, or add your own."),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RadioButtonLabel(tr("Explore radios"), { viewModel.selectTab(RadioTab.Explore) }, accent = true)
        RadioButtonLabel(tr("Add by address"), viewModel::openAddition)
        if (chooseFile != null) RadioButtonLabel(tr("Import a list (file)"), chooseFile)
        if (viewModel.hasServer) RadioButtonLabel(tr("Import from my server"), viewModel::importFromServer)
    }
}

/** Corners as round as those of the icons of a phone. */
private val RadioLogoShape = RoundedCornerShape(percent = 24)

@Composable
internal fun RadioLogo(
    name: String,
    logoUrl: String?,
    side: Dp,
    modifier: Modifier = Modifier,
) {
    // A square tile, so that the rounded corners cut the picture itself and not the room beside it.
    Box(modifier = modifier.size(side).clip(RadioLogoShape)) {
        TuneFlowArtwork(
            model = logoUrl,
            contentDescription = null,
            width = side,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            placeholderText = name,
            // A radio without a picture shows its name.
            showsNoCover = false,
            fullPlaceholderText = side >= 72.dp,
        )
    }
}

@Composable
private fun RadioGrid(
    stations: List<RadioStation>,
    playingId: String?,
    onListen: (Int) -> Unit,
) {
    val cell = compactOr(136.dp, 168.dp)
    val logoSide = compactOr(72.dp, 96.dp)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = cell),
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        contentPadding = PaddingValues(TuneFlowSpacing.xxs),
    ) {
        itemsIndexed(stations, key = { _, station -> station.id }) { index, station ->
            val playing = station.id == playingId
            TuneFlowFocusableCard(
                onClick = { onListen(index) },
                selected = playing,
                contentPadding = PaddingValues(TuneFlowSpacing.xs),
                modifier =
                    Modifier.semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = tr("Radio: {0}", station.name)
                    },
            ) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs)) {
                    RadioLogo(station.name, station.logoUrl, logoSide, Modifier.align(Alignment.CenterHorizontally))
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (playing) tr("Live") else station.description,
                        style = MaterialTheme.typography.bodySmall,
                        color =
                            if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RadioRowText(
    station: RadioStation,
    detail: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioLogo(station.name, station.logoUrl, 48.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RadioSymbolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    accent: Boolean = false,
) {
    TuneFlowActionSurface(
        onClick = onClick,
        accent = accent,
        contentPadding = PaddingValues(0.dp),
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(48.dp).semantics { contentDescription = label },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun RadioOrganiser(
    stations: List<RadioStation>,
    viewModel: RadioViewModel,
    chooseFile: (() -> Unit)?,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs), contentPadding = PaddingValues(TuneFlowSpacing.xxs)) {
        itemsIndexed(stations, key = { _, station -> station.id }) { _, station ->
            Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs), verticalAlignment = Alignment.CenterVertically) {
                RadioRowText(station, "", Modifier.weight(1f))
                RadioSymbolButton(TuneFlowIcons.ArrowUp, tr("Move up {0}", station.name), { viewModel.move(station.id, -1) })
                RadioSymbolButton(TuneFlowIcons.ArrowDown, tr("Move down {0}", station.name), { viewModel.move(station.id, 1) })
                RadioSymbolButton(TuneFlowIcons.Close, tr("Remove {0}", station.name), { viewModel.remove(station) })
            }
        }
        item(key = "add-address") { RadioButtonLabel(tr("Add by address"), viewModel::openAddition, Modifier.fillMaxWidth()) }
        if (chooseFile != null) {
            item(key = "import") { RadioButtonLabel(tr("Import a list (file)"), chooseFile, Modifier.fillMaxWidth()) }
        }
        if (viewModel.hasServer) {
            item(key = "server") {
                RadioButtonLabel(tr("Import from my server"), viewModel::importFromServer, Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("CyclomaticComplexMethod")
private fun RadioExplorer(
    state: RadioUiState,
    viewModel: RadioViewModel,
    playingId: String?,
    onListen: (Int) -> Unit,
) {
    var typingName by rememberSaveable { mutableStateOf(false) }
    val locale = Translations.language.locale
    val search = state.search
    val countryLabel =
        remember(search.countryCode, locale) {
            search.countryCode.takeIf(String::isNotBlank)?.let { radioFilterLabel(RadioFilter.Country, it, locale) }
        }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs), contentPadding = PaddingValues(TuneFlowSpacing.xxs)) {
        item(key = "filters") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
            ) {
                RadioButtonLabel(
                    label = search.name.ifBlank { tr("Radio name") },
                    onClick = { typingName = true },
                    selected = search.name.isNotBlank(),
                )
                RadioButtonLabel(
                    label = "${countryLabel ?: tr("Country")} ▾",
                    onClick = { viewModel.openPicker(RadioFilter.Country) },
                    selected = countryLabel != null,
                )
                RadioButtonLabel(
                    label = "${search.language.ifBlank { tr("Language") }} ▾",
                    onClick = { viewModel.openPicker(RadioFilter.Language) },
                    selected = search.language.isNotBlank(),
                )
                RadioButtonLabel(
                    label = "${search.genre.ifBlank { tr("Genre") }} ▾",
                    onClick = { viewModel.openPicker(RadioFilter.Genre) },
                    selected = search.genre.isNotBlank(),
                )
            }
        }
        item(key = "status") {
            when {
                state.searching -> Text(tr("Loading…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                state.searchFailed ->
                    Column(verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
                        Text(tr("The radio directory cannot be reached."), color = MaterialTheme.colorScheme.error)
                        RadioButtonLabel(tr("Retry"), { viewModel.search(search) })
                    }
                state.results.isEmpty() -> Text(tr("No radio found."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> Text(tr("Most listened"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        itemsIndexed(state.results, key = { _, station -> station.id }) { index, station ->
            val listed = state.stations.any { it.matches(station) }
            Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                TuneFlowActionSurface(
                    onClick = { onListen(index) },
                    selected = station.id == playingId,
                    contentPadding = PaddingValues(TuneFlowSpacing.xs),
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(64.dp)
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = tr("Radio: {0}", station.name)
                            },
                ) {
                    val detail = listOf(station.description, station.stream.label).filter(String::isNotBlank)
                    RadioRowText(station, detail.joinToString(" • "))
                }
                RadioSymbolButton(
                    icon = if (listed) TuneFlowIcons.Heart else TuneFlowIcons.HeartOutline,
                    label = tr(if (listed) "Remove {0} from my radios" else "Add {0} to my radios", station.name),
                    onClick = { viewModel.toggle(station) },
                    accent = listed,
                )
            }
        }
    }

    if (typingName) {
        RadioNameDialog(
            current = search.name,
            onSearch = { name ->
                typingName = false
                viewModel.search(search.copy(name = name.trim()))
            },
            onDismiss = { typingName = false },
        )
    }
    state.picker?.let { picker ->
        RadioFilterDialog(picker, locale, { viewModel.choose(picker.filter, it) }, viewModel::closePicker)
    }
}

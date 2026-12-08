package com.tuneflow.tv

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.feature.browse.BrowseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A cover changed on the server can keep the same address: the pictures kept here are dropped too. */
@OptIn(ExperimentalCoilApi::class)
internal suspend fun clearCoverCache(context: Context) {
    val loader = context.imageLoader
    loader.memoryCache?.clear()
    withContext(Dispatchers.IO) { loader.diskCache?.clear() }
}

/** Runs [reload] once after each refresh of the library, also when the screen has been recreated since. */
@Composable
internal fun LibraryRefreshEffect(
    repository: BrowseRepository,
    reload: () -> Unit,
) {
    val refreshes by repository.libraryRefreshes.collectAsStateWithLifecycle()
    var handled by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(refreshes) {
        if (refreshes != handled) {
            handled = refreshes
            if (refreshes > 0) reload()
        }
    }
}

/** The settings button that reads the library from the server again; applied at once. */
@Composable
internal fun RefreshLibrarySection(
    onRefresh: () -> Unit,
    onFocus: () -> Unit,
) {
    var requested by remember { mutableStateOf(false) }
    TuneFlowActionSurface(
        onClick = {
            requested = true
            onRefresh()
        },
        shape = TuneFlowShapes.row,
        contentPadding = PaddingValues(horizontal = TuneFlowSpacing.m, vertical = TuneFlowSpacing.s),
        onFocusedChange = { if (it) onFocus() },
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { role = Role.Button },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = tr("Refresh library"),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text =
                    if (requested) {
                        tr("Reloading from the server.")
                    } else {
                        tr("Reloads albums, artists, playlists and covers from the server.")
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

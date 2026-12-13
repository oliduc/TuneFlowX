package com.tuneflow.core.design

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

@Composable
fun TrackFavoriteButton(
    isFavorite: Boolean,
    isPending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = TuneFlowShapes.button,
) {
    TuneFlowActionSurface(
        onClick = { if (!isPending) onClick() },
        selected = isFavorite,
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(48.dp)
                .semantics {
                    role = Role.Button
                    contentDescription = if (isFavorite) tr("Remove from favorites") else tr("Add to favorites")
                    stateDescription =
                        when {
                            isPending -> tr("Updating")
                            isFavorite -> tr("Favorited")
                            else -> tr("Not favorited")
                        }
                },
    ) {
        Icon(
            imageVector = if (isFavorite) TuneFlowIcons.Heart else TuneFlowIcons.HeartOutline,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint =
                if (isFavorite) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
        )
    }
}

package io.github.matteosmilz.stonemark.map.online

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.location.Follow
import io.github.matteosmilz.stonemark.location.LocationAccess
import io.github.matteosmilz.stonemark.map.screen.CompassButton
import io.github.matteosmilz.stonemark.map.screen.LocationButton
import io.github.matteosmilz.stonemark.map.screen.MapButton
import io.github.matteosmilz.stonemark.map.screen.isRotated
import io.github.matteosmilz.stonemark.tracking.record.RecordButton
import io.github.matteosmilz.stonemark.ui.theme.Spacing

@Composable
internal fun ColumnScope.MapButtons(
    bearing: Double,
    follow: Follow,
    location: LocationAccess,
    updateAvailable: Boolean,
    recording: Boolean,
    onNorth: () -> Unit,
    onLayers: () -> Unit,
    onFollow: () -> Unit,
    onRecord: () -> Unit,
) {
    if (isRotated(bearing) && follow != Follow.Heading) {
        CompassButton(bearing, onClick = onNorth)
    }
    MapButton(
        onClick = onLayers,
        description = if (updateAvailable) "Livelli, aggiornamento delle mappe disponibile" else "Livelli",
        badge = updateAvailable,
    ) {
        Icon(
            painterResource(R.drawable.ic_layers),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
    if (!recording) RecordButton(onClick = onRecord)
    LocationButton(follow, onClick = {
        if (location.granted) onFollow() else location.request()
    })
}

@Composable
internal fun Banner(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier
            .fillMaxWidth()
            .background(color, MaterialTheme.shapes.small)
            .padding(Spacing.s),
    )
}

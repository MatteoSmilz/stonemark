package io.github.matteosmilz.stonemark.search

import android.location.Location
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.util.compassDirection
import io.github.matteosmilz.stonemark.util.formatDistance
import io.github.matteosmilz.stonemark.util.formatElevation
import org.maplibre.android.geometry.LatLng
import uniffi.stonemark_ffi.SearchHit

@Composable
fun ResultRow(hit: SearchHit, origin: LatLng?, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(
            onClick = onClick,
        ).padding(horizontal = Spacing.m, vertical = Spacing.s),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(
                36.dp,
            ).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small),
        ) {
            Icon(
                painterResource(SearchCategory.of(hit).icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f).padding(start = Spacing.m)) {
            Text(hit.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                details(hit, origin),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun details(hit: SearchHit, origin: LatLng?): String = listOfNotNull(
    hit.classLabel ?: "Luogo",
    hit.ele?.let(::formatElevation),
    origin?.let { where(it, hit) },
    if (hit.similar > 0u) "+${hit.similar} con lo stesso nome" else null,
).joinToString(" · ")

private fun where(origin: LatLng, hit: SearchHit): String {
    val result = FloatArray(2)
    Location.distanceBetween(origin.latitude, origin.longitude, hit.lat, hit.lon, result)
    val (meters, bearing) = result[0] to result[1]
    return if (meters <
        NEAR_METERS
    ) {
        formatDistance(meters)
    } else {
        "${formatDistance(meters)} a ${compassDirection(bearing)}"
    }
}

@Composable
fun NoResults() {
    Text(
        "Nessun risultato",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.m),
    )
}

@Composable
fun ScopeLine(scope: SearchScope, area: String, fromYou: Boolean, hasResults: Boolean) {
    val searching = scope is SearchScope.Zones && scope.reason == SearchScope.Reason.SEARCHING_EVERYWHERE
    val where = when (scope) {
        SearchScope.Everywhere -> "In tutta $area"

        is SearchScope.Zones -> when (scope.reason) {
            SearchScope.Reason.SEARCHING_EVERYWHERE -> "Cerco in tutta $area…"

            SearchScope.Reason.NEEDS_MORE_LETTERS -> "Scrivi un'altra lettera per cercare in tutta $area"

            SearchScope.Reason.OFFLINE ->
                if (scope.names.isEmpty()) {
                    "Senza rete, e nessuna zona scaricata in cui cercare"
                } else {
                    "Senza rete: cerco in ${list(scope.names)}"
                }

            SearchScope.Reason.UNAVAILABLE ->
                if (scope.names.isEmpty()) {
                    "Rete assente: non riesco a cercare in tutta $area"
                } else {
                    "Rete assente: cerco solo in ${list(scope.names)}"
                }
        }
    }
    val distances = if (!hasResults) {
        null
    } else if (fromYou) {
        "distanze da te"
    } else {
        "distanze dal centro della mappa"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s),
    ) {
        if (searching) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
        Text(
            listOfNotNull(where, distances).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun list(names: List<String>): String =
    if (names.size <= 3) names.joinToString(", ") else "${names.take(3).joinToString(", ")} e altre ${names.size - 3}"

private const val NEAR_METERS = 50f

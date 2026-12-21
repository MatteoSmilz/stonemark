package io.github.matteosmilz.stonemark.map.details

import android.location.Location
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.search.SearchCategory
import io.github.matteosmilz.stonemark.search.SearchService
import io.github.matteosmilz.stonemark.ui.theme.BottomSheetShape
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.util.compassDirection
import io.github.matteosmilz.stonemark.util.formatDistance
import io.github.matteosmilz.stonemark.util.formatElevation
import org.maplibre.android.maps.MapLibreMap as MapController
import uniffi.stonemark_ffi.formatCoordinates

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlacePanel(
    place: Place,
    map: MapController?,
    service: SearchService,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val label by produceState<String?>(null, place.featureClass) {
        value = place.featureClass?.let { service.classLabel(it) }
    }
    val elevation = remember(place, map) {
        place.ele?.let { Elevation.Known(it) } ?: map?.let { ContourElevation.estimate(it, place.position) }
    }
    val distance = remember(place, map) { map?.let { fromYou(it, place) } }
    val coordinates = remember(place) { formatCoordinates(place.position.longitude, place.position.latitude) }
    val title = place.name ?: if (place.isPoint) "Punto sulla mappa" else label ?: "Luogo"

    Surface(shape = BottomSheetShape, shadowElevation = 8.dp, modifier = modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            modifier = Modifier
                .navigationBarsPadding()
                .heightIn(max = MAX_HEIGHT)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.l),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(
                        40.dp,
                    ).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small),
                ) {
                    Icon(
                        painterResource(SearchCategory.of(place.layer, place.featureClass).icon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(Modifier.weight(1f).padding(start = Spacing.m)) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    if (place.name != null && label != null) {
                        Text(
                            label.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(painterResource(R.drawable.ic_x), contentDescription = "Chiudi")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                elevation?.let { Fact("Quota", elevationText(it)) }
                distance?.let { Fact("Distanza", it) }
                place.capacity?.let { Fact("Posti", "$it") }
                place.drinkable?.let { Fact("Acqua", if (it) "Potabile" else "Non potabile") }
                place.operator?.let { Fact("Gestore", it) }
                place.openingHours?.let { Fact("Apertura", it) }
            }

            ActionRow(place, title)

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column {
                Text(
                    "Coordinate · tocca per copiare",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Coordinate("Decimali", coordinates.decimal) { PlaceActions.copy(context, coordinates.decimal) }
                Coordinate("Gradi", coordinates.degreesMinutesSeconds) {
                    PlaceActions.copy(context, coordinates.degreesMinutesSeconds)
                }
                Coordinate("UTM", coordinates.utm) { PlaceActions.copy(context, coordinates.utm) }
            }
        }
    }
}

@Composable
private fun Fact(name: String, value: String) {
    Row {
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.35f),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.65f))
    }
}

@Composable
private fun Coordinate(name: String, value: String, onCopy: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onCopy).padding(vertical = Spacing.s)) {
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.35f),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.65f))
    }
}

@Composable
private fun ActionRow(place: Place, title: String) {
    val context = LocalContext.current
    val actions = buildList<Triple<Int, String, () -> Unit>> {
        place.phone?.let { phone -> add(Triple(R.drawable.ic_phone, "Chiama") { PlaceActions.call(context, phone) }) }
        place.website?.let { url -> add(Triple(R.drawable.ic_globe, "Sito") { PlaceActions.open(context, url) }) }
        add(Triple(R.drawable.ic_share, "Condividi") { PlaceActions.share(context, place, title) })
        add(Triple(R.drawable.ic_external_link, "Altra app") { PlaceActions.openElsewhere(context, place, title) })
        place.osm?.let { osm -> add(Triple(R.drawable.ic_pencil, "Correggi") { PlaceActions.open(context, osm.url) }) }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        actions.forEachIndexed { index, (icon, label, onClick) ->
            ActionChip(icon, label, primary = index == 0, onClick = onClick)
        }
    }
}

@Composable
private fun ActionChip(icon: Int, label: String, primary: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (primary) colors.primary else colors.primaryContainer,
        contentColor = if (primary) colors.onPrimary else colors.onPrimaryContainer,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            modifier = Modifier.height(CHIP_HEIGHT).padding(horizontal = Spacing.m),
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun elevationText(elevation: Elevation): String = when (elevation) {
    is Elevation.Known -> formatElevation(elevation.meters.toLong())

    is Elevation.About ->
        "circa ${formatElevation(elevation.meters.toLong())}" +
            if (elevation.rough) ", avvicinati per una stima migliore" else ""

    is Elevation.Above -> "sopra i ${formatElevation(elevation.meters.toLong())}"

    is Elevation.Below -> "sotto i ${formatElevation(elevation.meters.toLong())}"
}

private fun fromYou(map: MapController, place: Place): String? {
    val component = map.locationComponent
    if (!component.isLocationComponentActivated) return null
    val you = component.lastKnownLocation ?: return null
    val result = FloatArray(2)
    Location.distanceBetween(you.latitude, you.longitude, place.position.latitude, place.position.longitude, result)
    return "${formatDistance(result[0])} a ${compassDirection(result[1])}, in linea d'aria"
}

private val MAX_HEIGHT = 460.dp
private val CHIP_HEIGHT = 40.dp

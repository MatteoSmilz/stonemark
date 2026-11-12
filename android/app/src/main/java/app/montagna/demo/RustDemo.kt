package app.montagna.demo

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import uniffi.montagna_ffi.TrackPoint
import uniffi.montagna_ffi.summarizeTrack

@Composable
fun RustDemo(modifier: Modifier = Modifier) {
    val summary = remember {
        summarizeTrack(
            points = listOf(
                TrackPoint(lat = 45.50, lon = 7.30, ele = 1000.0, timeMs = 0L),
                TrackPoint(lat = 45.51, lon = 7.30, ele = 1100.0, timeMs = 600_000L),
            ),
            thresholdM = 5.0,
        )
    }
    Text(
        text = "Distanza: %.0f m · D+: %.0f m".format(summary.distanceM, summary.gainM),
        modifier = modifier,
    )
}


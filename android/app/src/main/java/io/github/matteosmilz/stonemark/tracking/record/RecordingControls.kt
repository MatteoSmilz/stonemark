package io.github.matteosmilz.stonemark.tracking.record

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.ui.icons.StonemarkIcons
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import io.github.matteosmilz.stonemark.ui.theme.TouchTarget

@Composable
internal fun RecordingControls(
    paused: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        OutlinedButton(
            onClick = if (paused) onResume else onPause,
            border = BorderStroke(2.dp, colors.onSurface),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
            modifier = Modifier.weight(1f).height(TouchTarget.primary),
        ) {
            Icon(
                if (paused) StonemarkIcons.Play else StonemarkIcons.Pause,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(Spacing.s))
            Text(if (paused) "Riprendi" else "Pausa", style = MaterialTheme.typography.titleLarge)
        }
        Button(
            onClick = onFinish,
            colors = ButtonDefaults.buttonColors(
                containerColor = StonemarkTheme.colors.recording,
                contentColor = StonemarkTheme.colors.onRecording,
            ),
            modifier = Modifier.weight(1f).height(TouchTarget.primary),
        ) {
            Icon(StonemarkIcons.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.s))
            Text("Termina", style = MaterialTheme.typography.titleLarge)
        }
    }
}

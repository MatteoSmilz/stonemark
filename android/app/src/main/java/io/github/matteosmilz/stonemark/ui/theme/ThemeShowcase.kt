package io.github.matteosmilz.stonemark.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview

@Composable
private fun DifficultyChip(label: String, colors: ColorPair) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = colors.content,
        modifier = Modifier
            .background(colors.container, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = Spacing.s, vertical = 2.dp),
    )
}

@Composable
private fun Showcase() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text("Rifugio Vittorio Emanuele II", style = MaterialTheme.typography.headlineMedium)
            Text("1,8 km da te · 560 m di salita", style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                Text("2418", style = StatTextStyles.large)
                Text(" m", style = StatTextStyles.unit)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                DifficultyChip("T", StonemarkTheme.colors.difficultyT)
                DifficultyChip("E", StonemarkTheme.colors.difficultyE)
                DifficultyChip("EE", StonemarkTheme.colors.difficultyEE)
                DifficultyChip("EEA", StonemarkTheme.colors.difficultyEEA)
            }
            Button(
                onClick = {},
                modifier = Modifier.fillMaxWidth().height(TouchTarget.primary),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StonemarkTheme.colors.recording,
                    contentColor = StonemarkTheme.colors.onRecording,
                ),
            ) {
                Text("Registra", style = MaterialTheme.typography.titleLarge)
            }
            Button(onClick = {}, modifier = Modifier.fillMaxWidth().height(TouchTarget.field)) {
                Text("Salva itinerario")
            }
        }
    }
}

@Preview(name = "Chiaro", widthDp = 390)
@Composable
private fun ShowcaseLight() {
    StonemarkTheme(darkTheme = false) { Showcase() }
}

@Preview(name = "Scuro", widthDp = 390)
@Composable
private fun ShowcaseDark() {
    StonemarkTheme(darkTheme = true) { Showcase() }
}

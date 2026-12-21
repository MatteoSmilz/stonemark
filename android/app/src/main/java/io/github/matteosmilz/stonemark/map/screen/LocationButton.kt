package io.github.matteosmilz.stonemark.map.screen

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.location.Follow
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme

@Composable
fun LocationButton(follow: Follow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val active = StonemarkTheme.colors.location
    val description = when (follow) {
        Follow.Off -> "Centra sulla mia posizione"
        Follow.Position -> "Segui la direzione del telefono"
        Follow.Heading -> "Torna al nord in alto"
    }
    MapButton(onClick, description, modifier) {
        when (follow) {
            Follow.Heading -> CompassNeedle(rotation = 0f, north = active)

            else -> Icon(
                painterResource(R.drawable.ic_locate_fixed),
                contentDescription = null,
                tint = if (follow == Follow.Position) active else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

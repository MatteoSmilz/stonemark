package io.github.matteosmilz.stonemark.ui.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import io.github.matteosmilz.stonemark.R

object StonemarkIcons {
    val Search: Painter @Composable get() = painterResource(R.drawable.ic_search)
    val Layers: Painter @Composable get() = painterResource(R.drawable.ic_layers)
    val MyLocation: Painter @Composable get() = painterResource(R.drawable.ic_locate_fixed)
    val Plan: Painter @Composable get() = painterResource(R.drawable.ic_route)
    val Undo: Painter @Composable get() = painterResource(R.drawable.ic_undo_2)
    val Filter: Painter @Composable get() = painterResource(R.drawable.ic_sliders_horizontal)

    val TabMap: Painter @Composable get() = painterResource(R.drawable.ic_map)
    val TabRoutes: Painter @Composable get() = painterResource(R.drawable.ic_route)
    val TabActivities: Painter @Composable get() = painterResource(R.drawable.ic_mountain)
    val TabMore: Painter @Composable get() = painterResource(R.drawable.ic_ellipsis)

    val Back: Painter @Composable get() = painterResource(R.drawable.ic_chevron_left)
    val Share: Painter @Composable get() = painterResource(R.drawable.ic_share)
    val Edit: Painter @Composable get() = painterResource(R.drawable.ic_pencil)
    val Delete: Painter @Composable get() = painterResource(R.drawable.ic_trash)
    val Photo: Painter @Composable get() = painterResource(R.drawable.ic_image)

    val Pause: Painter @Composable get() = painterResource(R.drawable.ic_pause)
    val Play: Painter @Composable get() = painterResource(R.drawable.ic_play)
    val Stop: Painter @Composable get() = painterResource(R.drawable.ic_square)
}

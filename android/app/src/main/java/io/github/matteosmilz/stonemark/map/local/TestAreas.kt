package io.github.matteosmilz.stonemark.map.local

import org.maplibre.android.geometry.LatLng

object TestAreas {
    data class Area(val name: String, val center: LatLng, val zoom: Double)

    val GRAN_PARADISO = Area("gran-paradiso", LatLng(45.52, 7.27), 11.0)
    val DOLOMITI_SESTO = Area("dolomiti-sesto", LatLng(46.62, 12.32), 12.0)
    val GRIGNE = Area("grigne", LatLng(45.93, 9.40), 12.0)
    val APUANE = Area("apuane", LatLng(44.07, 10.27), 11.5)
    val GRAN_SASSO = Area("gran-sasso", LatLng(42.47, 13.57), 11.5)

    val VALLE_D_AOSTA = Area("valle-d-aosta", LatLng(45.74, 7.37), 10.0)

    val NORD_OVEST = Area("nord-ovest", LatLng(45.4, 8.6), 8.0)

    val CURRENT = NORD_OVEST

    val ALL = listOf(GRAN_PARADISO, DOLOMITI_SESTO, GRIGNE, APUANE, GRAN_SASSO, VALLE_D_AOSTA, NORD_OVEST)

    fun byName(name: String?): Area = ALL.firstOrNull { it.name == name } ?: CURRENT
}

package io.github.matteosmilz.stonemark.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object MapRoute : NavKey

@Serializable
data object OfflineMapsRoute : NavKey

@Serializable
data object RegionPickerRoute : NavKey

@Serializable
data object DrawAreaRoute : NavKey

@Serializable
data object GroupPickerRoute : NavKey

@Serializable
data object ActivitiesRoute : NavKey

@Serializable
data class ActivityRoute(val id: Long) : NavKey

@Serializable
data class TrimRoute(val id: Long) : NavKey

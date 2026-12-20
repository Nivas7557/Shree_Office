package shree.office.navigation

import kotlinx.serialization.Serializable

// Type-safe Jetpack Navigation Compose destinations for Shree Office
@Serializable
sealed interface AppRoute {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data object Tools : AppRoute

    @Serializable
    data class Editor(val tabId: String) : AppRoute
}

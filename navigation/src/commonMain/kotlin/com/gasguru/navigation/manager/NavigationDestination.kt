package com.gasguru.navigation.manager

/**
 * Sealed interface representing all possible navigation destinations in the app.
 * Centralizes all navigation paths for better maintainability and type-safety.
 */
sealed interface NavigationDestination {

    /**
     * Navigate to station detail screen.
     *
     * @param idServiceStation The ID of the station to display
     * @param source Entry point that opened the detail, reported to analytics
     * @param presentAsDialog Whether to present as a dialog or full screen
     */
    data class DetailStation(
        val idServiceStation: Int,
        val source: DetailStationSource,
        val presentAsDialog: Boolean = false,
    ) : NavigationDestination

    /**
     * Navigate to onboarding fuel preferences screen.
     */
    data object OnboardingFuelPreferences : NavigationDestination

    /**
     * Navigate to home screen (navigation bar).
     * This typically clears the back stack.
     */
    data object Home : NavigationDestination

    /**
     * Navigate to search screen.
     */
    data object Search : NavigationDestination

    /**
     * Navigate to route planner screen.
     */
    data object RoutePlanner : NavigationDestination

    /**
     * Navigate to the new onboarding carousel screen.
     */
    data object NewOnboarding : NavigationDestination

    /**
     * Navigate to tank capacity selection screen during onboarding.
     */
    data object OnboardingTankCapacity : NavigationDestination

    /**
     * Navigate to add vehicle screen.
     */
    data object AddVehicle : NavigationDestination

    /**
     * Navigate to edit vehicle screen.
     *
     * @param vehicleId The ID of the vehicle to edit
     */
    data class EditVehicle(val vehicleId: Long) : NavigationDestination
}

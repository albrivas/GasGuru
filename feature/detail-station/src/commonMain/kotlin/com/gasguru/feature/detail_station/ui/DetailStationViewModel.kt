package com.gasguru.feature.detail_station.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gasguru.core.analytics.AnalyticsHelper
import com.gasguru.core.common.CommonUtils.isStationOpen
import com.gasguru.core.domain.alerts.AddPriceAlertUseCase
import com.gasguru.core.domain.alerts.RemovePriceAlertUseCase
import com.gasguru.core.domain.fuelstation.GetFuelStationByIdUseCase
import com.gasguru.core.domain.fuelstation.RemoveFavoriteStationUseCase
import com.gasguru.core.domain.fuelstation.SaveFavoriteStationUseCase
import com.gasguru.core.domain.location.GetLastKnownLocationUseCase
import com.gasguru.core.domain.maps.GetStaticMapUrlUseCase
import com.gasguru.core.domain.places.GetAddressFromLocationUseCase
import com.gasguru.core.domain.user.GetUserDataUseCase
import com.gasguru.core.domain.vehicle.SaveVehicleUseCase
import com.gasguru.core.model.data.FuelStation
import com.gasguru.core.model.data.Vehicle
import com.gasguru.core.model.data.principalVehicle
import com.gasguru.core.ui.mapper.toUiModel
import com.gasguru.core.ui.mapper.toVehicleItemCardModel
import com.gasguru.core.uikit.components.vehicle_item.VehicleItemCardModel
import com.gasguru.feature.detail_station.analytics.trackPriceAlertDisabled
import com.gasguru.feature.detail_station.analytics.trackPriceAlertEnabled
import com.gasguru.feature.detail_station.analytics.trackStationDetailViewed
import com.gasguru.feature.detail_station.analytics.trackStationFavorited
import com.gasguru.feature.detail_station.analytics.trackStationNavigationOpened
import com.gasguru.feature.detail_station.analytics.trackStationShared
import com.gasguru.feature.detail_station.analytics.trackStationUnfavorited
import com.gasguru.feature.detail_station.analytics.trackVehicleSwitched
import com.gasguru.feature.detail_station.platform.MapsApp
import com.gasguru.navigation.manager.DetailStationSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailStationViewModel(
    savedStateHandle: SavedStateHandle,
    getFuelStationByIdUseCase: GetFuelStationByIdUseCase,
    getLastKnownLocationUseCase: GetLastKnownLocationUseCase,
    private val userDataUseCase: GetUserDataUseCase,
    private val saveFavoriteStationUseCase: SaveFavoriteStationUseCase,
    private val removeFavoriteStationUseCase: RemoveFavoriteStationUseCase,
    private val getAddressFromLocationUseCase: GetAddressFromLocationUseCase,
    private val getStaticMapUrlUseCase: GetStaticMapUrlUseCase,
    private val addPriceAlertUseCase: AddPriceAlertUseCase,
    private val removePriceAlertUseCase: RemovePriceAlertUseCase,
    private val saveVehicleUseCase: SaveVehicleUseCase,
    private val analyticsHelper: AnalyticsHelper,
) : ViewModel() {

    private val id: Int = checkNotNull(savedStateHandle["idServiceStation"])
    private val source: String = savedStateHandle["source"] ?: DetailStationSource.MAP.analyticsValue

    @OptIn(ExperimentalCoroutinesApi::class)
    val fuelStation: StateFlow<DetailStationUiState> = getLastKnownLocationUseCase()
        .flatMapLatest { location ->
            location?.let { safeLocation ->
                getFuelStationByIdUseCase(id = id, userLocation = safeLocation)
                    .flatMapLatest { station ->
                        getAddressFromLocationUseCase(
                            latitude = station.location.latitude,
                            longitude = station.location.longitude
                        ).map {
                            DetailStationUiState.Success(
                                stationModel = station.toUiModel(),
                                address = it,
                                isOpen = station.isStationOpen(),
                            )
                        }.catch {
                            emit(
                                DetailStationUiState.Success(
                                    stationModel = station.toUiModel(),
                                    address = null,
                                    isOpen = station.isStationOpen(),
                                )
                            )
                        }
                    }.catch {
                        DetailStationUiState.Error
                    }
            } ?: flowOf(DetailStationUiState.Error)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DetailStationUiState.Loading,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val staticMapUrl: StateFlow<String?> = fuelStation
        .flatMapLatest { uiState ->
            if (uiState is DetailStationUiState.Success) {
                flowOf(getStaticMapUrlUseCase(uiState.stationModel.fuelStation.location))
            } else {
                flowOf(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    init {
        viewModelScope.launch {
            val successState = fuelStation.first { it is DetailStationUiState.Success }
            val station = (successState as DetailStationUiState.Success).stationModel.fuelStation
            analyticsHelper.trackStationDetailViewed(
                brand = station.brandStationBrandsType.name,
                isFavorite = station.isFavorite,
                hasPriceAlert = station.hasPriceAlert,
                source = source,
            )
        }
    }

    fun onEvent(event: DetailStationEvent) {
        when (event) {
            is DetailStationEvent.ToggleFavorite -> {
                onFavoriteClick(event.isFavorite)
            }

            is DetailStationEvent.TogglePriceAlert -> {
                onPriceAlertClick(event.isEnabled)
            }

            is DetailStationEvent.SelectVehicle -> {
                onSelectVehicle(event.vehicleId)
            }

            DetailStationEvent.ShareStation -> onShareStation()

            is DetailStationEvent.OpenNavigation -> onOpenNavigation(mapsApp = event.mapsApp)
        }
    }

    private fun onFavoriteClick(isFavorite: Boolean) = viewModelScope.launch {
        val station = currentStation()
        when (isFavorite) {
            true -> {
                saveFavoriteStationUseCase(stationId = id)
                analyticsHelper.trackStationFavorited(brand = station?.brandStationBrandsType?.name.orEmpty())
            }
            false -> {
                station?.let {
                    analyticsHelper.trackStationUnfavorited(
                        brand = it.brandStationBrandsType.name,
                        source = "detail"
                    )
                }
                removeFavoriteStationUseCase(stationId = id)
            }
        }
    }

    private fun onSelectVehicle(vehicleId: Long) = viewModelScope.launch {
        val selectedVehicle = userDataUseCase().first().vehicles.firstOrNull { it.id == vehicleId } ?: return@launch
        saveVehicleUseCase(vehicle = selectedVehicle.copy(isPrincipal = true))
        analyticsHelper.trackVehicleSwitched(vehicleType = selectedVehicle.vehicleType.name)
    }

    private fun onShareStation() {
        val station = currentStation()
        station?.let { analyticsHelper.trackStationShared(brand = it.brandStationBrandsType.name) }
    }

    private fun onOpenNavigation(mapsApp: MapsApp) {
        currentStation()?.let { station ->
            analyticsHelper.trackStationNavigationOpened(
                brand = station.brandStationBrandsType.name,
                mapsApp = mapsApp.analyticsValue,
            )
        }
    }

    private fun onPriceAlertClick(isEnabled: Boolean) = viewModelScope.launch {
        when (isEnabled) {
            true -> {
                analyticsHelper.trackPriceAlertEnabled()
                val userData = userDataUseCase().first()
                val station = (fuelStation.value as DetailStationUiState.Success).stationModel.fuelStation
                val price = userData.principalVehicle().fuelType.extractPrice(station)
                addPriceAlertUseCase(stationId = id, lastNotifiedPrice = price)
            }

            false -> {
                analyticsHelper.trackPriceAlertDisabled()
                removePriceAlertUseCase(stationId = id)
            }
        }
    }

    private fun currentStation(): FuelStation? =
        (fuelStation.value as? DetailStationUiState.Success)?.stationModel?.fuelStation

    val lastUpdate: StateFlow<Long> = userDataUseCase().map {
        it.lastUpdate
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0L,
    )

    val vehicle: StateFlow<Vehicle?> = userDataUseCase().map {
        it.principalVehicle()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val vehicles: StateFlow<List<VehicleItemCardModel>> = userDataUseCase().map { userData ->
        userData.vehicles
            .sortedByDescending { currentVehicle -> currentVehicle.isPrincipal }
            .map { currentVehicle -> currentVehicle.toVehicleItemCardModel(isSelected = currentVehicle.isPrincipal) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )
}

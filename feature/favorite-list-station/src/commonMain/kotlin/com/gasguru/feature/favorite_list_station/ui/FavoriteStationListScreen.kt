package com.gasguru.feature.favorite_list_station.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gasguru.core.model.data.FuelType
import com.gasguru.core.model.data.previewFuelStationDomain
import com.gasguru.core.ui.LocalOpenLocationSettings
import com.gasguru.core.ui.generated.resources.favorites
import com.gasguru.core.ui.mapper.toStationListItems
import com.gasguru.core.ui.mapper.toUiModel
import com.gasguru.core.ui.models.FuelStationUiModel
import com.gasguru.core.uikit.components.empty_states.LocationDisabledState
import com.gasguru.core.uikit.components.filterable_station_list.FilterableStationList
import com.gasguru.core.uikit.components.filterable_station_list.FilterableStationListModel
import com.gasguru.core.uikit.components.loading.GasGuruLoading
import com.gasguru.core.uikit.components.loading.GasGuruLoadingModel
import com.gasguru.core.uikit.components.station_list.StationListSwipeModel
import com.gasguru.core.uikit.theme.GasGuruTheme
import com.gasguru.core.uikit.theme.MyApplicationTheme
import com.gasguru.core.uikit.theme.ThemePreviews
import com.gasguru.feature.favorite_list_station.generated.resources.Res
import com.gasguru.feature.favorite_list_station.generated.resources.empty_favorites_subtitle
import com.gasguru.feature.favorite_list_station.generated.resources.empty_favorites_title
import com.gasguru.feature.favorite_list_station.generated.resources.ic_file_search
import com.gasguru.feature.favorite_list_station.generated.resources.tab_distance
import com.gasguru.feature.favorite_list_station.generated.resources.tab_price
import com.gasguru.navigation.LocalNavigationManager
import com.gasguru.navigation.manager.DetailStationSource
import com.gasguru.navigation.manager.NavigationDestination
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import org.koin.compose.viewmodel.koinViewModel
import com.gasguru.core.ui.generated.resources.Res as CoreUiRes

@Composable
fun FavoriteListStationScreenRoute(
    viewModel: FavoriteListStationViewModel = koinViewModel(),
) {
    val navigationManager = LocalNavigationManager.current
    val state by viewModel.favoriteStations.collectAsStateWithLifecycle()
    val tabState by viewModel.tabState.collectAsStateWithLifecycle()
    val onOpenLocationSettings = LocalOpenLocationSettings.current
    FavoriteListStationScreen(
        uiState = state,
        tabState = tabState,
        navigateToDetail = { stationId ->
            navigationManager.navigateTo(
                destination = NavigationDestination.DetailStation(
                    idServiceStation = stationId,
                    source = DetailStationSource.FAVORITES,
                    presentAsDialog = true,
                ),
            )
        },
        event = viewModel::handleEvents,
        onOpenLocationSettings = onOpenLocationSettings,
    )
}

@Composable
internal fun FavoriteListStationScreen(
    uiState: FavoriteStationListUiState,
    tabState: SelectedTabUiState,
    navigateToDetail: (Int) -> Unit,
    event: (FavoriteStationEvent) -> Unit,
    onOpenLocationSettings: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(color = GasGuruTheme.colors.neutral100)
            .padding(horizontal = 16.dp)
            .statusBarsPadding()
            .pointerInput(Unit) { detectTapGestures { } }, // For overlay map
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (uiState) {
            FavoriteStationListUiState.Error -> Unit
            FavoriteStationListUiState.DisableLocation -> LocationDisabledState(
                modifier = Modifier.statusBarsPadding(),
                onEnableClick = onOpenLocationSettings,
            )
            FavoriteStationListUiState.Loading -> {
                GasGuruLoading(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    model = GasGuruLoadingModel(color = GasGuruTheme.colors.primary800),
                )
            }

            is FavoriteStationListUiState.Favorites -> ListFuelStations(
                stations = uiState.favoriteStations,
                selectedFuel = uiState.userSelectedFuelType,
                navigateToDetail = navigateToDetail,
                selectedTab = tabState.selectedTab,
                event = event,
            )

            is FavoriteStationListUiState.EmptyFavorites -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 64.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.Top),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        imageVector = vectorResource(resource = Res.drawable.ic_file_search),
                        contentDescription = null,
                        contentScale = ContentScale.Inside,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(224.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        modifier = Modifier,
                        text = stringResource(resource = Res.string.empty_favorites_title),
                        style = GasGuruTheme.typography.h4,
                        textAlign = TextAlign.Center,
                        color = GasGuruTheme.colors.textMain,
                    )
                    Text(
                        modifier = Modifier,
                        text = stringResource(resource = Res.string.empty_favorites_subtitle),
                        style = GasGuruTheme.typography.baseRegular,
                        textAlign = TextAlign.Center,
                        color = GasGuruTheme.colors.textSubtle,
                    )
                }
            }
        }
    }
}

@Composable
fun ListFuelStations(
    modifier: Modifier = Modifier,
    stations: List<FuelStationUiModel>,
    selectedFuel: FuelType,
    selectedTab: Int,
    event: (FavoriteStationEvent) -> Unit,
    navigateToDetail: (Int) -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            modifier = Modifier,
            text = stringResource(resource = CoreUiRes.string.favorites),
            style = GasGuruTheme.typography.h5,
            color = GasGuruTheme.colors.textMain,
        )

        FilterableStationList(
            model = FilterableStationListModel(
                stations = stations.toStationListItems(selectedFuel),
                selectedTab = selectedTab,
                onTabChange = { event(FavoriteStationEvent.ChangeTab(selected = it)) },
                onStationClick = navigateToDetail,
                swipeConfig = StationListSwipeModel(
                    icon = Icons.Default.Delete,
                    backgroundColor = GasGuruTheme.colors.red500,
                    onSwipe = { event(FavoriteStationEvent.RemoveFavoriteStation(it)) },
                    iconAnimationFile = "files/trash_animated.json",
                ),
                testTag = "favorite_list",
                tabNames = listOf(
                    stringResource(resource = Res.string.tab_price),
                    stringResource(resource = Res.string.tab_distance),
                ),
            ),
            modifier = modifier,
        )
    }
}

@Composable
@ThemePreviews
fun EmptyFavoritesPreview() {
    MyApplicationTheme {
        FavoriteListStationScreen(
            uiState = FavoriteStationListUiState.EmptyFavorites,
            tabState = SelectedTabUiState(),
            navigateToDetail = {},
            event = {},
        )
    }
}

@Composable
@ThemePreviews
fun FavoriteFuelStationsPreview() {
    MyApplicationTheme {
        FavoriteListStationScreen(
            uiState = FavoriteStationListUiState.Favorites(
                favoriteStations = listOf(previewFuelStationDomain().toUiModel()),
                userSelectedFuelType = FuelType.GASOLINE_95_E10,
            ),
            tabState = SelectedTabUiState(),
            navigateToDetail = {},
            event = {},
        )
    }
}

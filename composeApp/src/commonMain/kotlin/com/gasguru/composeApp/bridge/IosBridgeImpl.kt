package com.gasguru.composeApp.bridge

import com.gasguru.analytics.trackAppOpened
import com.gasguru.analytics.trackStationSyncWorkerRetried
import com.gasguru.core.analytics.AnalyticsHelper
import com.gasguru.core.domain.fuelstation.GetFuelStationUseCase
import com.gasguru.navigation.deeplink.DeepLinkStateHolder
import com.gasguru.navigation.manager.DetailStationSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IosBridgeImpl(
    private val deepLinkStateHolder: DeepLinkStateHolder,
    private val analyticsHelper: AnalyticsHelper,
    private val getFuelStationUseCase: GetFuelStationUseCase,
    private val scope: CoroutineScope,
) : IosBridge {

    override fun handlePushTap(stationId: Int) {
        deepLinkStateHolder.setPendingStation(stationId = stationId, source = DetailStationSource.NOTIFICATION)
    }

    override fun trackAppOpened(fromNotification: Boolean) {
        val source = if (fromNotification) DetailStationSource.NOTIFICATION.analyticsValue else APP_OPENED_DIRECT
        analyticsHelper.trackAppOpened(source = source)
    }

    override fun refreshStations(onComplete: (Boolean) -> Unit) {
        scope.launch {
            val success = try {
                getFuelStationUseCase.getFuelInAllStations()
                true
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                analyticsHelper.trackStationSyncWorkerRetried(exception = exception)
                false
            }
            withContext(Dispatchers.Main) { onComplete(success) }
        }
    }

    private companion object {
        const val APP_OPENED_DIRECT = "direct"
    }
}

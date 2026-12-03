package com.gasguru.analytics

import com.gasguru.core.analytics.AnalyticsEvent
import com.gasguru.core.analytics.AnalyticsHelper
import com.gasguru.core.analytics.toAnalyticsErrorMessage
import com.gasguru.core.analytics.toAnalyticsErrorType

fun AnalyticsHelper.trackStationSyncWorkerRetried(exception: Throwable) {
    logEvent(
        AnalyticsEvent(
            type = AnalyticsEvent.Types.STATION_SYNC_WORKER_RETRIED,
            extras = listOf(
                AnalyticsEvent.Param(
                    key = AnalyticsEvent.ParamKeys.ERROR_MESSAGE,
                    value = exception.toAnalyticsErrorMessage(),
                ),
                AnalyticsEvent.Param(
                    key = AnalyticsEvent.ParamKeys.ERROR_TYPE,
                    value = exception.toAnalyticsErrorType(),
                ),
            ),
        )
    )
}

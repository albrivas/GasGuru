package com.gasguru.core.data.analytics

import com.gasguru.core.analytics.AnalyticsEvent
import com.gasguru.core.analytics.AnalyticsHelper
import com.gasguru.core.analytics.toAnalyticsErrorMessage
import com.gasguru.core.analytics.toAnalyticsErrorType

fun AnalyticsHelper.trackApiStationsFetchFailed(exception: Throwable) {
    logEvent(
        AnalyticsEvent(
            type = AnalyticsEvent.Types.API_STATIONS_FETCH_FAILED,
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

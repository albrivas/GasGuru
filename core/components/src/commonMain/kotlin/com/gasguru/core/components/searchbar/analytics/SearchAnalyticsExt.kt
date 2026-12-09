package com.gasguru.core.components.searchbar.analytics

import com.gasguru.core.analytics.AnalyticsEvent
import com.gasguru.core.analytics.AnalyticsHelper

fun AnalyticsHelper.trackSearchPerformed(queryLength: Int, resultCount: Int) {
    logEvent(
        AnalyticsEvent(
            type = AnalyticsEvent.Types.SEARCH_PERFORMED,
            extras = listOf(
                AnalyticsEvent.Param(key = AnalyticsEvent.ParamKeys.QUERY_LENGTH, value = queryLength.toString()),
                AnalyticsEvent.Param(key = AnalyticsEvent.ParamKeys.RESULT_COUNT, value = resultCount.toString()),
            ),
        )
    )
}

fun AnalyticsHelper.trackSearchPlaceSelected() {
    logEvent(AnalyticsEvent(type = AnalyticsEvent.Types.SEARCH_PLACE_SELECTED))
}

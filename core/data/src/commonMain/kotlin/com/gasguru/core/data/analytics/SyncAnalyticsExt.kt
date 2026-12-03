package com.gasguru.core.data.analytics

import com.gasguru.core.analytics.AnalyticsEvent
import com.gasguru.core.analytics.AnalyticsHelper
import com.gasguru.core.analytics.toAnalyticsErrorMessage
import com.gasguru.core.analytics.toAnalyticsErrorType

fun AnalyticsHelper.trackAlertsSyncFailed(exception: Throwable) {
    logEvent(
        AnalyticsEvent(
            type = AnalyticsEvent.Types.ALERTS_SYNC_FAILED,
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

package com.gasguru.analytics

import com.gasguru.core.analytics.AnalyticsEvent
import com.gasguru.core.analytics.AnalyticsHelper
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionAnalyticsExtTest {

    private val analyticsHelper = RecordingAnalyticsHelper()

    @Test
    fun trackAppOpened_logsEventWithSource() {
        analyticsHelper.trackAppOpened(source = "notification")

        val event = analyticsHelper.loggedEvents.single()
        assertEquals(expected = AnalyticsEvent.Types.APP_OPENED, actual = event.type)
        assertEquals(expected = "notification", actual = event.extras.single().value)
    }

    private class RecordingAnalyticsHelper : AnalyticsHelper {
        val loggedEvents = mutableListOf<AnalyticsEvent>()

        override fun logEvent(event: AnalyticsEvent) {
            loggedEvents.add(event)
        }

        override fun updateSuperProperties(properties: Map<String, Any>) = Unit
    }
}

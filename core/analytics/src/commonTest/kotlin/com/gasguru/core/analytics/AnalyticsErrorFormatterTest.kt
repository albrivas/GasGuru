package com.gasguru.core.analytics

import kotlin.test.Test
import kotlin.test.assertEquals

class AnalyticsErrorFormatterTest {

    @Test
    fun replacesUrlsWithPlaceholder() {
        val exception = IllegalStateException(
            "HTTP request to https://example.supabase.co/rest/v1/fuel_stations?select=%2A (GET) failed",
        )

        assertEquals(
            expected = "HTTP request to <url> (GET) failed",
            actual = exception.toAnalyticsErrorMessage(),
        )
    }

    @Test
    fun keepsOnlyFirstLineToDropHeaders() {
        val exception = IllegalStateException(
            "Unknown error\nCode: null\nHeaders: [Authorization=[Bearer secret-token]]",
        )

        assertEquals(expected = "Unknown error", actual = exception.toAnalyticsErrorMessage())
    }

    @Test
    fun truncatesLongMessages() {
        val exception = IllegalStateException("a".repeat(500))

        assertEquals(expected = 150, actual = exception.toAnalyticsErrorMessage().length)
    }

    @Test
    fun returnsEmptyMessageWhenExceptionHasNoMessage() {
        assertEquals(expected = "", actual = IllegalStateException().toAnalyticsErrorMessage())
    }

    @Test
    fun returnsExceptionSimpleNameAsType() {
        assertEquals(
            expected = "IllegalStateException",
            actual = IllegalStateException().toAnalyticsErrorType(),
        )
    }
}

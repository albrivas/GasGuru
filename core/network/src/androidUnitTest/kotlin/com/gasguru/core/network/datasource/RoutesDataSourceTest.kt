package com.gasguru.core.network.datasource

import arrow.core.Either
import com.gasguru.core.network.model.route.NetworkLatLng
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@DisplayName("RoutesDataSourceImpl")
class RoutesDataSourceTest {

    private val origin = NetworkLatLng(latitude = 40.4168, longitude = -3.7038)
    private val destination = NetworkLatLng(latitude = 41.6488, longitude = -0.8891)

    private val validRouteJson = """
        {
          "geocodingResults": {},
          "routes": [
            {
              "description": "Madrid - Zaragoza",
              "distanceMeters": 320000,
              "duration": "10800s",
              "staticDuration": "10800s",
              "routeLabels": ["DEFAULT_ROUTE"],
              "polyline": { "encodedPolyline": "abc123" },
              "polylineDetails": {},
              "travelAdvisory": {},
              "legs": [],
              "localizedValues": {
                "distance": { "text": "320 km" },
                "duration": { "text": "3 h" },
                "staticDuration": { "text": "3 h" }
              },
              "viewport": {
                "high": { "latitude": 41.65, "longitude": -0.89 },
                "low": { "latitude": 40.41, "longitude": -3.70 }
              }
            }
          ]
        }
    """.trimIndent()

    private fun buildClient(
        responseBody: String,
        statusCode: HttpStatusCode = HttpStatusCode.OK,
        onRequest: (HttpRequestData) -> Unit = {},
    ): HttpClient {
        val mockEngine = MockEngine { requestData ->
            onRequest(requestData)
            respond(
                content = responseBody,
                status = statusCode,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        return HttpClient(mockEngine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            defaultRequest { url("https://routes.googleapis.com/") }
        }
    }

    @Test
    @DisplayName(
        """
        GIVEN the routes API returns a valid route
        WHEN getRoute is called
        THEN returns Right with route data
        """,
    )
    fun `getRoute returns Right on success`() = runTest {
        val sut = RoutesDataSourceImpl(httpClient = buildClient(validRouteJson))

        val result = sut.getRoute(origin = origin, destination = destination, avoidTolls = true)

        assertTrue(result is Either.Right)
        assertTrue(result.value.routes.isNotEmpty())
    }

    private suspend fun sentAvoidTolls(avoidTolls: Boolean): Boolean {
        var capturedRequest: HttpRequestData? = null
        val sut = RoutesDataSourceImpl(
            httpClient = buildClient(
                responseBody = validRouteJson,
                onRequest = { requestData -> capturedRequest = requestData },
            ),
        )

        sut.getRoute(origin = origin, destination = destination, avoidTolls = avoidTolls)

        val requestBody = Json.parseToJsonElement(
            (capturedRequest?.body as TextContent).text,
        ).jsonObject
        return requestBody.getValue("routeModifiers").jsonObject
            .getValue("avoidTolls").jsonPrimitive.boolean
    }

    @Test
    @DisplayName(
        """
        GIVEN avoid tolls is enabled
        WHEN getRoute is called
        THEN the request body asks the routes API to avoid tolls
        """,
    )
    fun `getRoute requests routes avoiding tolls`() = runTest {
        assertTrue(sentAvoidTolls(avoidTolls = true))
    }

    @Test
    @DisplayName(
        """
        GIVEN avoid tolls is disabled
        WHEN getRoute is called
        THEN the request body allows tolls
        """,
    )
    fun `getRoute requests routes allowing tolls`() = runTest {
        assertFalse(sentAvoidTolls(avoidTolls = false))
    }

    @Test
    @DisplayName(
        """
        GIVEN the routes API returns a server error
        WHEN getRoute is called
        THEN returns Left with a NetworkError
        """,
    )
    fun `getRoute returns Left on server error`() = runTest {
        val sut = RoutesDataSourceImpl(
            httpClient = buildClient(
                responseBody = "",
                statusCode = HttpStatusCode.InternalServerError,
            ),
        )

        val result = sut.getRoute(origin = origin, destination = destination, avoidTolls = true)

        assertTrue(result is Either.Left)
    }
}

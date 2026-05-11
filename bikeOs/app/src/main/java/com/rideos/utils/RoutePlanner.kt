package com.rideos.utils

import com.mappls.sdk.maps.geometry.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class RouteResult(
    val points: List<LatLng>,
    val instructions: List<RouteInstruction>,
    val totalDistanceMeters: Double,
    val totalTimeSeconds: Long
)

data class RouteInstruction(
    val text: String,
    val distanceMeters: Int,
    val turnType: TurnType
)

enum class TurnType {
    STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, U_TURN, FINISH
}

object RoutePlanner {

    private const val API_KEY = "80cb9f26ce1ed177736b033cd04ee518"

    suspend fun fetchRoute(start: LatLng, end: LatLng): RouteResult = withContext(Dispatchers.IO) {
        // Mappls coordinates format: lng,lat (longitude first)
        val coords = "${start.longitude},${start.latitude};${end.longitude},${end.latitude}"

        // Try legacy route_adv first — confirmed working for this API key
        val legacyUrl = "https://apis.mapmyindia.com/advancedmaps/v1/$API_KEY/route_adv/driving/$coords?steps=true&overview=full&geometries=polyline"

        try {
            val conn = URL(legacyUrl).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout   = 8000

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                val resp = conn.inputStream.bufferedReader().readText()
                android.util.Log.d("RoutePlanner", "Route(legacy) OK: ${resp.take(200)}")
                return@withContext parseResponse(resp)
            }
            android.util.Log.w("RoutePlanner", "Route(legacy) failed $code — trying Atlas")
        } catch (e: Exception) {
            android.util.Log.w("RoutePlanner", "Route(legacy) exception: ${e.message} — trying Atlas")
        }

        // Secondary: Atlas OAuth endpoint
        try {
            val token = getAccessToken()
            val atlasUrl = "https://atlas.mappls.com/api/directions/v1/driving/$coords?steps=true&overview=full&geometries=polyline"
            val conn = URL(atlasUrl).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
            conn.connectTimeout = 8000
            conn.readTimeout   = 8000

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                val resp = conn.inputStream.bufferedReader().readText()
                android.util.Log.d("RoutePlanner", "Route(atlas) OK: ${resp.take(200)}")
                return@withContext parseResponse(resp)
            }
            val err = conn.errorStream?.bufferedReader()?.readText()
            android.util.Log.e("RoutePlanner", "Route(atlas) failed $code: $err")
        } catch (e: Exception) {
            android.util.Log.e("RoutePlanner", "Route(atlas) exception: ${e.message}")
        }

        return@withContext getMockRoute(start, end)
    }


    private fun parseResponse(jsonString: String): RouteResult {
        val json = JSONObject(jsonString)
        val routes = json.getJSONArray("routes")

        if (routes.length() > 0) {
            val route = routes.getJSONObject(0)
            val distance = route.optDouble("distance", 0.0)
            val duration = route.optDouble("duration", 0.0)
            val geometry = route.getString("geometry")

            val legs = route.getJSONArray("legs")
            val instructions = mutableListOf<RouteInstruction>()

            if (legs.length() > 0) {
                val steps = legs.getJSONObject(0).getJSONArray("steps")
                for (i in 0 until steps.length()) {
                    val step = steps.getJSONObject(i)
                    val maneuver = step.optJSONObject("maneuver")
                    val instructionText = maneuver?.optString("instruction") ?: "Continue"
                    val stepDist = step.optInt("distance", 0)
                    instructions.add(RouteInstruction(instructionText, stepDist, TurnType.STRAIGHT))
                }
            }

            return RouteResult(
                points = decodePolyline(geometry),
                instructions = instructions,
                totalDistanceMeters = distance,
                totalTimeSeconds = duration.toLong()
            )
        }

        return RouteResult(emptyList(), emptyList(), 0.0, 0)
    }

    private fun decodePolyline(encoded: String): List<LatLng> {
        val poly = ArrayList<LatLng>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dlat

            shift = 0
            result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dlng

            poly.add(LatLng(lat.toDouble() / 1E5, lng.toDouble() / 1E5))
        }

        return poly
    }

    private fun getMockRoute(start: LatLng, end: LatLng): RouteResult {
        val points = mutableListOf<LatLng>()
        points.add(start)

        val midLat1 = start.latitude + (end.latitude - start.latitude) * 0.3
        val midLon1 = start.longitude
        points.add(LatLng(midLat1, midLon1))

        val midLat2 = midLat1
        val midLon2 = start.longitude + (end.longitude - start.longitude) * 0.7
        points.add(LatLng(midLat2, midLon2))

        points.add(end)

        val instructions = listOf(
            RouteInstruction("Head North on Main St (MOCK)", 500, TurnType.STRAIGHT),
            RouteInstruction("Turn Right onto Oak Ave", 1200, TurnType.RIGHT),
            RouteInstruction("Arrive", 0, TurnType.FINISH)
        )

        return RouteResult(
            points = points,
            instructions = instructions,
            totalDistanceMeters = 2500.0,
            totalTimeSeconds = 600L
        )
    }

    // ── OAuth token cache ─────────────────────────────────────────────────
    private const val CLIENT_ID     = "96dHZVzsAuvjqBKkIzcwXyUcoC8M6KrIWXzU6LcAkz-sSeDLur_KJMAaRLb_sTk8ze7-HJS3q-h7CTXCEJgjqw=="
    private const val CLIENT_SECRET = "lrFxI-iSEg9wpV44679azT44C7hYAAYnBwznQuKODFx4EWqy3lkebQAMCbXLKtSfdBEFoUtrtq_JDau0spItncGc1Ps9IJIs"

    private var cachedToken: String? = null
    private var tokenExpiryMs: Long = 0L

    private suspend fun getAccessToken(): String? = withContext(Dispatchers.IO) {
        // Return cached token if still valid (with 60s buffer)
        val now = System.currentTimeMillis()
        if (cachedToken != null && now < tokenExpiryMs - 60_000) return@withContext cachedToken

        try {
            val url = URL("https://outpost.mappls.com/api/security/oauth/token")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.connectTimeout = 5000
            conn.readTimeout   = 5000

            val body = "grant_type=client_credentials" +
                    "&client_id=${java.net.URLEncoder.encode(CLIENT_ID, "UTF-8")}" +
                    "&client_secret=${java.net.URLEncoder.encode(CLIENT_SECRET, "UTF-8")}"
            conn.outputStream.use { it.write(body.toByteArray()) }

            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val resp = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(resp)
                val token = json.optString("access_token")
                val expiresIn = json.optLong("expires_in", 3600)
                cachedToken   = token
                tokenExpiryMs = now + expiresIn * 1000
                return@withContext token
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext null
    }

    suspend fun fetchSuggestions(query: String): List<PlaceSuggestion> = withContext(Dispatchers.IO) {
        try {
            val token = getAccessToken() ?: return@withContext emptyList()
            val encodedQuery = java.net.URLEncoder.encode(query, "UTF-8")
            val urlString = "https://atlas.mappls.com/api/places/search/json?query=$encodedQuery"

            val conn = URL(urlString).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.connectTimeout = 5000
            conn.readTimeout   = 5000

            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val resp = conn.inputStream.bufferedReader().readText()
                return@withContext parseSuggestions(resp)
            } else {
                // Log error body for debugging
                val err = conn.errorStream?.bufferedReader()?.readText()
                android.util.Log.e("RoutePlanner", "Search error ${conn.responseCode}: $err")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext emptyList()
    }

    private fun parseSuggestions(jsonString: String): List<PlaceSuggestion> {
        val list = mutableListOf<PlaceSuggestion>()
        try {
            val json = JSONObject(jsonString)
            android.util.Log.d("RoutePlanner", "Search raw response: ${jsonString.take(500)}")
            val suggestedLocations = json.optJSONArray("suggestedLocations")

            if (suggestedLocations != null) {
                for (i in 0 until suggestedLocations.length()) {
                    val item = suggestedLocations.getJSONObject(i)
                    val name = item.optString("placeName", "")
                    val address = item.optString("placeAddress", "")

                    // API may return coordinates as numbers or strings — handle both
                    val lat = item.optString("latitude", "0.0").toDoubleOrNull()
                        ?: item.optDouble("latitude", 0.0)
                    val lng = item.optString("longitude", "0.0").toDoubleOrNull()
                        ?: item.optDouble("longitude", 0.0)

                    android.util.Log.d("RoutePlanner", "Suggestion[$i]: $name -> lat=$lat, lng=$lng")

                    val eLoc = item.optString("eLoc", "")

                    if (name.isNotEmpty()) {
                        list.add(PlaceSuggestion(name, address, lat, lng, eLoc))
                    }
                }
            } else {
                android.util.Log.w("RoutePlanner", "No 'suggestedLocations' array in response. Keys: ${json.keys().asSequence().toList()}")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }
    /**
     * Routes from a start LatLng to a destination identified by eLoc code.
     * Uses the legacy route_adv endpoint which accepts eLoc codes directly as waypoints.
     * This bypasses the need for coordinate resolution entirely.
     */
    suspend fun fetchRouteByEloc(start: LatLng, destEloc: String): RouteResult = withContext(Dispatchers.IO) {
        try {
            // Legacy route_adv supports eLoc codes directly in the waypoint path
            // Format: {lng},{lat};{eLoc}
            val startCoord = "${start.longitude},${start.latitude}"
            val urlString = "https://apis.mapmyindia.com/advancedmaps/v1/$API_KEY/route_adv/driving/$startCoord;$destEloc?steps=true&overview=full&geometries=polyline"

            android.util.Log.d("RoutePlanner", "fetchRouteByEloc URL: $urlString")

            val conn = URL(urlString).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout   = 8000

            val responseCode = conn.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val resp = conn.inputStream.bufferedReader().readText()
                android.util.Log.d("RoutePlanner", "RouteByEloc response: ${resp.take(300)}")
                return@withContext parseResponse(resp)
            } else {
                val err = conn.errorStream?.bufferedReader()?.readText()
                android.util.Log.e("RoutePlanner", "RouteByEloc error $responseCode: $err")
                return@withContext getMockRoute(start, LatLng(0.0, 0.0))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext getMockRoute(start, LatLng(0.0, 0.0))
        }
    }

    /**
     * Resolves an eLoc (Mappls place code) to real coordinates via the Geocode API.
     * Returns null if the lookup fails.
     */
    suspend fun fetchPlaceCoords(eLoc: String): LatLng? = withContext(Dispatchers.IO) {
        try {
            val token = getAccessToken() ?: return@withContext null
            // Correct endpoint: Mappls Geocode API resolves eLoc to lat/lng
            val urlString = "https://atlas.mappls.com/api/places/geocode?eloc=$eLoc"
            val conn = URL(urlString).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.connectTimeout = 5000
            conn.readTimeout   = 5000

            val code = conn.responseCode
            val body = if (code == HttpURLConnection.HTTP_OK)
                conn.inputStream.bufferedReader().readText()
            else
                conn.errorStream?.bufferedReader()?.readText() ?: ""

            android.util.Log.d("RoutePlanner", "Geocode[$code] for $eLoc: ${body.take(400)}")

            if (code == HttpURLConnection.HTTP_OK) {
                val json = JSONObject(body)
                // Geocode API response shape: { "copResults": { "latitude": "28.xxx", "longitude": "77.xxx", ... } }
                val cop = json.optJSONObject("copResults")
                if (cop != null) {
                    val lat = cop.optString("latitude", "").toDoubleOrNull()
                    val lng = cop.optString("longitude", "").toDoubleOrNull()
                    if (lat != null && lng != null && (lat != 0.0 || lng != 0.0)) {
                        android.util.Log.d("RoutePlanner", "Resolved $eLoc -> lat=$lat, lng=$lng")
                        return@withContext LatLng(lat, lng)
                    }
                }
                android.util.Log.w("RoutePlanner", "Geocode for $eLoc had no usable coords. Full: $body")
            } else {
                android.util.Log.e("RoutePlanner", "Geocode error $code for $eLoc: $body")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext null
    }
}

data class PlaceSuggestion(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val eLoc: String = ""
)

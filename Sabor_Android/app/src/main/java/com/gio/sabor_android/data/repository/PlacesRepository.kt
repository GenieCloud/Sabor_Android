package com.gio.sabor_android.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.util.Log
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.CircularBounds
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.SearchNearbyRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.cos

private const val TAG = "PlacesRepository"

data class Coordinates(
    val latitude: Double,
    val longitude: Double
)

data class NearbyRestaurant(
    val id: String,
    val name: String,
    val address: String,
    val rating: Double?,
    val latitude: Double,
    val longitude: Double
)

class PlacesRepository(private val context: Context) {

    private val apiKey: String by lazy {
        val appInfo = context.packageManager.getApplicationInfo(
            context.packageName,
            PackageManager.GET_META_DATA
        )
        appInfo.metaData?.getString("com.google.android.geo.API_KEY").orEmpty()
    }

    init {
        if (apiKey.isNotBlank() && !Places.isInitialized()) {
            Places.initializeWithNewPlacesApiEnabled(context.applicationContext, apiKey)
        }
    }

    private val placesClient by lazy { Places.createClient(context) }
    private val fusedLocationClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinates(): Result<Coordinates> = runCatching {
        val gmsLocation = try {
            fusedLocationClient.lastLocation.await()
                ?: withTimeoutOrNull(5_000L) {
                    fusedLocationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        null
                    ).await()
                }
        } catch (e: Exception) {
            Log.w(TAG, "FusedLocation lookup failed, trying LocationManager", e)
            null
        }

        if (gmsLocation != null) {
            Log.d(TAG, "Got FusedLocation: (${gmsLocation.latitude}, ${gmsLocation.longitude})")
            return@runCatching Coordinates(
                latitude = gmsLocation.latitude,
                longitude = gmsLocation.longitude
            )
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val fallbackLocation = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: throw IllegalStateException("Location unavailable. Enable GPS or set a location in the emulator.")

        Log.d(TAG, "Got LocationManager fallback: (${fallbackLocation.latitude}, ${fallbackLocation.longitude})")
        Coordinates(
            latitude = fallbackLocation.latitude,
            longitude = fallbackLocation.longitude
        )
    }

    suspend fun fetchNearbyRestaurants(
        center: Coordinates,
        radiusMeters: Double = 5000.0
    ): Result<List<NearbyRestaurant>> = runCatching {
        Log.d(TAG, "Fetching local restaurants around (${center.latitude}, ${center.longitude}) within ${radiusMeters}m")
        if (apiKey.isNotBlank()) {
            try {
                val googleResults = fetchFromGooglePlaces(center, radiusMeters)
                if (googleResults.isNotEmpty()) return@runCatching googleResults
            } catch (e: Exception) {
                Log.w(TAG, "Google Places failed, trying OpenStreetMap", e)
            }
        }

        val overpassResults = fetchFromOverpass(center, radiusMeters.toInt())
        if (overpassResults.isNotEmpty()) {
            return@runCatching overpassResults
        }

        val nominatimResults = fetchFromNominatim(center, radiusMeters)
        Log.d(TAG, "Nominatim returned ${nominatimResults.size} local restaurants")
        nominatimResults
    }

    private suspend fun fetchFromGooglePlaces(
        center: Coordinates,
        radiusMeters: Double
    ): List<NearbyRestaurant> {
        val placeFields = listOf(
            Place.Field.ID,
            Place.Field.DISPLAY_NAME,
            Place.Field.FORMATTED_ADDRESS,
            Place.Field.RATING,
            Place.Field.LOCATION
        )

        val gmCenter = LatLng(center.latitude, center.longitude)
        val request = SearchNearbyRequest.builder(
            CircularBounds.newInstance(gmCenter, radiusMeters),
            placeFields
        )
            .setIncludedTypes(listOf("restaurant"))
            .setMaxResultCount(15)
            .build()

        val response = withTimeoutOrNull(8_000L) {
            placesClient.searchNearby(request).await()
        } ?: throw IllegalStateException("Places search timed out.")

        return response.places.mapNotNull { place ->
            val latLng = place.location ?: return@mapNotNull null
            NearbyRestaurant(
                id = place.id ?: place.displayName.orEmpty(),
                name = place.displayName ?: "Unnamed Restaurant",
                address = place.formattedAddress ?: "Address unavailable",
                rating = place.rating,
                latitude = latLng.latitude,
                longitude = latLng.longitude
            )
        }.also { Log.d(TAG, "Google Places returned ${it.size} restaurants") }
    }

    private suspend fun fetchFromOverpass(
        center: Coordinates,
        radiusMeters: Int
    ): List<NearbyRestaurant> {
        val endpoints = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://overpass.private.coffee/api/interpreter"
        )

        for (endpoint in endpoints) {
            try {
                val results = queryOverpassEndpoint(endpoint, center, radiusMeters)
                Log.d(TAG, "Overpass ($endpoint) returned ${results.size} restaurants")
                if (results.isNotEmpty()) return results
            } catch (e: Exception) {
                Log.w(TAG, "Overpass endpoint failed: $endpoint (${e.message})")
            }
        }
        return emptyList()
    }

    private suspend fun queryOverpassEndpoint(
        baseUrl: String,
        center: Coordinates,
        radiusMeters: Int
    ): List<NearbyRestaurant> = withContext(Dispatchers.IO) {
        val query = """
            [out:json][timeout:10];
            (
              node["amenity"="restaurant"](around:$radiusMeters,${center.latitude},${center.longitude});
              way["amenity"="restaurant"](around:$radiusMeters,${center.latitude},${center.longitude});
            );
            out center 20;
        """.trimIndent()

        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL("$baseUrl?data=$encoded")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "SaborAndroid/1.0 (jmjones769@gmail.com)")
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from $baseUrl")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val elements = root.optJSONArray("elements") ?: return@withContext emptyList()

            buildList {
                for (i in 0 until elements.length()) {
                    val obj = elements.optJSONObject(i) ?: continue
                    val tags = obj.optJSONObject("tags") ?: continue
                    val name = tags.optString("name").takeIf { it.isNotBlank() } ?: continue

                    val centerObj = obj.optJSONObject("center")
                    val lat = if (obj.has("lat")) obj.optDouble("lat", center.latitude)
                    else centerObj?.optDouble("lat", center.latitude) ?: center.latitude
                    val lon = if (obj.has("lon")) obj.optDouble("lon", center.longitude)
                    else centerObj?.optDouble("lon", center.longitude) ?: center.longitude

                    val houseNumber = tags.optString("addr:housenumber")
                    val street = tags.optString("addr:street")
                    val city = tags.optString("addr:city")
                    val streetLine = listOf(houseNumber, street).filter { it.isNotBlank() }.joinToString(" ")
                    val address = listOf(streetLine, city)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                        .ifBlank { "${"%.4f".format(lat)}, ${"%.4f".format(lon)}" }

                    add(
                        NearbyRestaurant(
                            id = obj.optLong("id", i.toLong()).toString(),
                            name = name,
                            address = address,
                            rating = null,
                            latitude = lat,
                            longitude = lon
                        )
                    )
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun fetchFromNominatim(
        center: Coordinates,
        radiusMeters: Double
    ): List<NearbyRestaurant> = withContext(Dispatchers.IO) {
        val latDelta = radiusMeters / 111_000.0
        val lonDelta = radiusMeters / (111_000.0 * cos(Math.toRadians(center.latitude)).coerceAtLeast(0.1))

        val left = center.longitude - lonDelta
        val right = center.longitude + lonDelta
        val top = center.latitude + latDelta
        val bottom = center.latitude - latDelta

        val q = URLEncoder.encode("restaurant", "UTF-8")
        val urlStr =
            "https://nominatim.openstreetmap.org/search?format=jsonv2&q=$q&viewbox=$left,$top,$right,$bottom&bounded=1&limit=15"
        val url = URL(urlStr)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "SaborAndroid/1.0 (jmjones769@gmail.com)")
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Nominatim HTTP $code")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val array = JSONArray(body)

            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val lat = item.optString("lat").toDoubleOrNull() ?: continue
                    val lon = item.optString("lon").toDoubleOrNull() ?: continue
                    val displayName = item.optString("display_name").takeIf { it.isNotBlank() } ?: continue
                    val name = item.optString("name").takeIf { it.isNotBlank() }
                        ?: displayName.substringBefore(",").trim()

                    add(
                        NearbyRestaurant(
                            id = item.optString("place_id").ifBlank { "nom-$i" },
                            name = name,
                            address = displayName.substringAfter(",", "").trim().ifBlank {
                                "${"%.4f".format(lat)}, ${"%.4f".format(lon)}"
                            },
                            rating = null,
                            latitude = lat,
                            longitude = lon
                        )
                    )
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
package com.rideos.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mappls.sdk.geojson.Feature
import com.mappls.sdk.geojson.FeatureCollection
import com.mappls.sdk.geojson.LineString
import com.mappls.sdk.geojson.Point
import com.mappls.sdk.maps.MapView
import com.mappls.sdk.maps.MapplsMap
import com.mappls.sdk.maps.OnMapReadyCallback
import com.mappls.sdk.maps.annotations.MarkerOptions
import com.mappls.sdk.maps.camera.CameraPosition
import com.mappls.sdk.maps.camera.CameraUpdateFactory
import com.mappls.sdk.maps.geometry.LatLng
import com.mappls.sdk.maps.geometry.LatLngBounds
import com.mappls.sdk.maps.location.LocationComponentActivationOptions
import com.mappls.sdk.maps.location.modes.CameraMode
import com.mappls.sdk.maps.location.modes.RenderMode
import com.mappls.sdk.maps.style.layers.LineLayer
import com.mappls.sdk.maps.style.layers.PropertyFactory
import com.mappls.sdk.maps.style.sources.GeoJsonSource

private const val ROUTE_SOURCE_ID = "rideos-route-source"
private const val ROUTE_LAYER_ID  = "rideos-route-layer"
private const val ROUTE_COLOR     = "#1565C0"

@Composable
fun MapplsMapView(
    modifier: Modifier = Modifier,
    latitude: Double = 0.0,
    longitude: Double = 0.0,
    routePoints: List<LatLng> = emptyList(),
    destinationPoint: LatLng? = null,
    zoom: Double = 15.0,
    onMapClick: ((LatLng) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember { MapView(context) }
    var mapRef by remember { mutableStateOf<MapplsMap?>(null) }

    // Lifecycle wiring
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE  -> mapView.onCreate(null)
                Lifecycle.Event.ON_START   -> mapView.onStart()
                Lifecycle.Event.ON_RESUME  -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE   -> mapView.onPause()
                Lifecycle.Event.ON_STOP    -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Pan to user location when no route active
    LaunchedEffect(latitude, longitude, mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        if (latitude == 0.0 && longitude == 0.0) return@LaunchedEffect
        if (routePoints.isEmpty()) {
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(latitude, longitude))
                        .zoom(zoom)
                        .build()
                )
            )
        }
    }

    // Draw / update destination marker
    LaunchedEffect(destinationPoint, mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        map.markers.forEach { map.removeMarker(it) }
        destinationPoint?.let {
            map.addMarker(MarkerOptions().position(it))
        }
    }

    // Draw route polyline via GeoJSON style layer
    LaunchedEffect(routePoints, mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        if (routePoints.size < 2) return@LaunchedEffect

        val pts = routePoints.map { Point.fromLngLat(it.longitude, it.latitude) }
        val fc  = FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(pts)))

        map.getStyle { style ->
            val existing = style.getSource(ROUTE_SOURCE_ID)
            if (existing is GeoJsonSource) {
                existing.setGeoJson(fc)
            } else {
                style.addSource(GeoJsonSource(ROUTE_SOURCE_ID, fc))
                style.addLayer(
                    LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                        PropertyFactory.lineColor(ROUTE_COLOR),
                        PropertyFactory.lineWidth(5f)
                    )
                )
            }
        }

        // Fit camera to show full route
        val bounds = LatLngBounds.Builder().includes(routePoints).build()
        map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 80))
    }

    AndroidView(
        factory = { ctx ->
            mapView.also { mv ->
                mv.getMapAsync(object : OnMapReadyCallback {
                    override fun onMapError(errorCode: Int, errorMessage: String) {}

                    override fun onMapReady(mapplsMap: MapplsMap) {
                        mapRef = mapplsMap

                        // Map tap callback
                        onMapClick?.let { cb ->
                            mapplsMap.addOnMapClickListener { latLng ->
                                cb(latLng)
                                true
                            }
                        }

                        mapplsMap.getStyle { style ->
                            val locationComponent = mapplsMap.locationComponent
                            val opts = LocationComponentActivationOptions
                                .builder(ctx, style).build()
                            locationComponent.activateLocationComponent(opts)
                            locationComponent.isLocationComponentEnabled = true
                            locationComponent.setCameraMode(CameraMode.NONE)
                            locationComponent.setRenderMode(RenderMode.COMPASS)
                        }
                    }
                })
            }
        },
        modifier = modifier
    )
}

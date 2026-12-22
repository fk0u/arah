package tech.kousozo.arah.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import tech.kousozo.arah.BuildConfig
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.domain.Route
import kotlin.math.max

/** Fallback OpenFreeMap kalau token Mapbox tidak tersedia. */
private const val FALLBACK_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private const val MAPBOX_DAY_STYLE = "mapbox://styles/mapbox/navigation-day-v1"
private const val MAPBOX_NIGHT_STYLE = "mapbox://styles/mapbox/navigation-night-v1"

private const val ROUTE_SOURCE = "arah-route"
private const val ME_SOURCE = "arah-me"
private const val DEST_SOURCE = "arah-dest"
private const val ROUTE_CASING = "arah-route-casing"
private const val ROUTE_LINE = "arah-route-line"
private const val ME_HALO_LAYER = "arah-me-halo-layer"
private const val ME_LAYER = "arah-me-layer"
private const val DEST_HALO_LAYER = "arah-dest-halo-layer"
private const val DEST_LAYER = "arah-dest-layer"
private const val FOLLOW_MIN_ZOOM = 15.5

@Stable
class MapController {
    internal var map: MapLibreMap? = null

    fun zoomIn() {
        val m = map ?: return
        m.animateCamera(CameraUpdateFactory.zoomIn(), 260)
    }

    fun zoomOut() {
        val m = map ?: return
        m.animateCamera(CameraUpdateFactory.zoomOut(), 260)
    }

    fun recenter(target: LatLon, minZoom: Double = 15.5) {
        val m = map ?: return
        val zoom = max(m.cameraPosition.zoom, minZoom)
        m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(target.lat, target.lon), zoom), 420)
    }
}

@Composable
fun rememberMapController(): MapController = remember { MapController() }

@Composable
fun MapPane(
    route: Route?,
    myLocation: LatLon?,
    destination: LatLon?,
    follow: Boolean,
    controller: MapController,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val dark = isSystemInDarkTheme()
    val styleUrl = remember(dark) {
        if (BuildConfig.MAPBOX_TOKEN.isNotBlank()) {
            if (dark) MAPBOX_NIGHT_STYLE else MAPBOX_DAY_STYLE
        } else {
            FALLBACK_STYLE_URL
        }
    }
    val mapView = remember { MapView(context) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var centeredOnce by remember { mutableStateOf(false) }

    DisposableEffect(lifecycle, mapView) {
        mapView.onCreate(null)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        mapView.getMapAsync { m ->
            m.uiSettings.isLogoEnabled = false
            m.uiSettings.isAttributionEnabled = false
            m.uiSettings.isCompassEnabled = false
            map = m
            controller.map = m
        }
        onDispose {
            lifecycle.removeObserver(observer)
            val current = lifecycle.currentState
            if (current.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (current.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
            controller.map = null
            style = null
            map = null
        }
    }

    LaunchedEffect(map, styleUrl, dark) {
        val m = map ?: return@LaunchedEffect
        style = null
        m.setStyle(Style.Builder().fromUri(styleUrl)) { loaded ->
            installLayers(loaded, dark)
            style = loaded
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)

    LaunchedEffect(style, route) {
        val s = style ?: return@LaunchedEffect
        val m = map ?: return@LaunchedEffect
        s.getSourceAs<GeoJsonSource>(ROUTE_SOURCE)?.setGeoJson(lineCollection(route))
        if (route != null && !follow) {
            runCatching {
                val bounds = LatLngBounds.Builder().includes(route.points.map { LatLng(it.lat, it.lon) }).build()
                m.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 96, 240, 96, 520), 550)
            }
        }
    }

    LaunchedEffect(style, destination) {
        style?.getSourceAs<GeoJsonSource>(DEST_SOURCE)?.setGeoJson(pointCollection(destination))
    }

    LaunchedEffect(style, myLocation, follow) {
        val s = style ?: return@LaunchedEffect
        val m = map ?: return@LaunchedEffect
        s.getSourceAs<GeoJsonSource>(ME_SOURCE)?.setGeoJson(pointCollection(myLocation))
        val me = myLocation ?: return@LaunchedEffect
        val target = LatLng(me.lat, me.lon)
        when {
            follow -> m.animateCamera(
                CameraUpdateFactory.newLatLngZoom(target, max(m.cameraPosition.zoom, FOLLOW_MIN_ZOOM)),
                500,
            )
            !centeredOnce && route == null -> {
                centeredOnce = true
                m.moveCamera(CameraUpdateFactory.newLatLngZoom(target, 14.5))
            }
        }
    }
}

private fun installLayers(style: Style, dark: Boolean) {
    style.addSource(GeoJsonSource(ROUTE_SOURCE))
    style.addSource(GeoJsonSource(DEST_SOURCE))
    style.addSource(GeoJsonSource(ME_SOURCE))
    style.addLayer(
        LineLayer(ROUTE_CASING, ROUTE_SOURCE).withProperties(
            PropertyFactory.lineColor(if (dark) "#0A2233" else "#FFFFFF"),
            PropertyFactory.lineWidth(9.5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        LineLayer(ROUTE_LINE, ROUTE_SOURCE).withProperties(
            PropertyFactory.lineColor(if (dark) "#7EC8F8" else "#161616"),
            PropertyFactory.lineWidth(5.5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        CircleLayer(DEST_HALO_LAYER, DEST_SOURCE).withProperties(
            PropertyFactory.circleRadius(14f),
            PropertyFactory.circleColor("#F7E359"),
            PropertyFactory.circleOpacity(0.55f),
        ),
    )
    style.addLayer(
        CircleLayer(DEST_LAYER, DEST_SOURCE).withProperties(
            PropertyFactory.circleRadius(7f),
            PropertyFactory.circleColor("#111111"),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2.5f),
        ),
    )
    style.addLayer(
        CircleLayer(ME_HALO_LAYER, ME_SOURCE).withProperties(
            PropertyFactory.circleRadius(18f),
            PropertyFactory.circleColor("#7EC8F8"),
            PropertyFactory.circleOpacity(0.32f),
        ),
    )
    style.addLayer(
        CircleLayer(ME_LAYER, ME_SOURCE).withProperties(
            PropertyFactory.circleRadius(7.5f),
            PropertyFactory.circleColor("#3FA9F5"),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(3f),
        ),
    )
}

private fun lineCollection(route: Route?): FeatureCollection =
    if (route == null) {
        FeatureCollection.fromFeatures(emptyList<Feature>())
    } else {
        FeatureCollection.fromFeature(
            Feature.fromGeometry(LineString.fromLngLats(route.points.map { Point.fromLngLat(it.lon, it.lat) })),
        )
    }

private fun pointCollection(p: LatLon?): FeatureCollection =
    if (p == null) {
        FeatureCollection.fromFeatures(emptyList<Feature>())
    } else {
        FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(p.lon, p.lat)))
    }

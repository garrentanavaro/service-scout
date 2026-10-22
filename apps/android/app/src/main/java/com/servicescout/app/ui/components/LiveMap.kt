package com.servicescout.app.ui.components

import android.content.Context
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/**
 * OpenStreetMap card for live tracking (C9 On the way): the customer's home and, once known,
 * the technician. Read-only so the screen around it still scrolls; it re-fits as the technician moves.
 */
@Composable
fun LiveMap(
    homeLat: Double,
    homeLng: Double,
    techLat: Double?,
    techLng: Double?,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
    homeLabel: String? = null,
    techLabel: String? = null,
) {
    // Map tiles can't load in Android Studio previews
    if (LocalInspectionMode.current) {
        Box(modifier.fillMaxWidth().height(height).clip(AppShapes.Inner).background(AppColors.SurfaceSunken))
        return
    }
    val context = LocalContext.current
    val map = remember { createMap(context) }
    val homeMarker = remember { marker(map, AppColors.HeroInk) }
    val techMarker = remember { marker(map, AppColors.Primary) }
    DisposableEffect(map) { onDispose { map.onDetach() } }

    AndroidView(
        factory = { map },
        modifier = modifier.fillMaxWidth().height(height).clip(AppShapes.Inner),
        update = { view ->
            val home = GeoPoint(homeLat, homeLng)
            homeMarker.position = home
            homeMarker.title = homeLabel
            if (homeMarker !in view.overlays) view.overlays.add(homeMarker)

            val tech = if (techLat != null && techLng != null) GeoPoint(techLat, techLng) else null
            if (tech != null) {
                techMarker.position = tech
                techMarker.title = techLabel
                if (techMarker !in view.overlays) view.overlays.add(techMarker)
            } else {
                view.overlays.remove(techMarker)
            }
            view.invalidate()
            // Fit after layout, when the view knows its size
            view.post {
                if (tech == null) {
                    view.controller.setZoom(15.0)
                    view.controller.setCenter(home)
                } else {
                    val box = BoundingBox.fromGeoPoints(listOf(home, tech))
                    view.zoomToBoundingBox(box.increaseByScale(1.6f), false, 48)
                    if (view.zoomLevelDouble > 17.0) view.controller.setZoom(17.0)
                }
            }
        },
    )
}

private fun createMap(context: Context): MapView {
    // OSM's tile servers ask every app to identify itself
    Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
    Configuration.getInstance().userAgentValue = context.packageName
    return MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(false)
        zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
        isClickable = false
        // Swallow touches so the card behaves like a picture inside the scrolling screen
        setOnTouchListener { _, _ -> true }
        controller.setZoom(15.0)
    }
}

/** Round dot marker with a white ring, in the given brand color. */
private fun marker(map: MapView, color: Color): Marker = Marker(map).apply {
    val density = map.context.resources.displayMetrics.density
    icon = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color.toArgb())
        setStroke((3 * density).toInt(), android.graphics.Color.WHITE)
        setSize((22 * density).toInt(), (22 * density).toInt())
    }
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
    setInfoWindow(null)
}

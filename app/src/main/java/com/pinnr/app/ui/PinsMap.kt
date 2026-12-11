package com.pinnr.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.pinnr.app.BuildConfig
import com.pinnr.app.data.Category
import com.pinnr.app.data.Pin
import com.pinnr.app.data.PinRepository
import com.pinnr.app.export.Exporter
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

/** "You are here" van: orange outline, no pin shape, so it never looks like a pin. Same idea as Truckie. */
private const val HERE_ORANGE = 0xFFFF6D00.toInt()

/**
 * Map of pins on OpenStreetMap (free, no API key), ported from Truckie's map.
 * Every tag starts switched OFF each time the map opens (unless [initialTags] says otherwise,
 * e.g. "View pins on map" from a tag's ⋮ menu); tick tags on in the "Tags" drop-down.
 * Pins take their tag's colour. Tap a pin for its name and address.
 */
@Composable
fun PinsMapDialog(repo: PinRepository, initialTags: Set<Long> = emptySet(), onClose: () -> Unit) {
    val cats by repo.dao.categoriesWithCounts().collectAsState(initial = emptyList())
    val pins by repo.dao.allPinsFlow().collectAsState(initial = emptyList())
    // Not saved anywhere on purpose: resets every time the map opens.
    var shown by remember { mutableStateOf(initialTags) }
    val categories = cats.map { it.category }
    val visible = pins.filter { it.categoryId in shown }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            val here = rememberHere()
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CloseX(onClose)
                    Text(
                        "Map · ${visible.size} pins", Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    TagPicker(categories, cats.associate { it.category.id to it.pinCount }, shown) { shown = it }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    OsmMap(visible, categories, here)
                    if (shown.isEmpty()) {
                        Surface(
                            Modifier.align(Alignment.TopCenter).padding(12.dp),
                            shape = MaterialTheme.shapes.medium, tonalElevation = 3.dp, shadowElevation = 3.dp,
                        ) {
                            Text("All tags are off. Tap Tags to choose which to show.", Modifier.padding(12.dp))
                        }
                    }
                }
                // OpenStreetMap's licence asks for this credit on screen.
                Text(
                    "© OpenStreetMap contributors", Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall, color = Color.Gray,
                )
            }
        }
    }
}

/** The "Tags" drop-down: a tick box per tag, plus All / None. */
@Composable
private fun TagPicker(
    categories: List<Category>,
    counts: Map<Long, Int>,
    shown: Set<Long>,
    onChange: (Set<Long>) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text(if (shown.isEmpty()) "Tags" else "Tags (${shown.size})")
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Show all") }, onClick = { onChange(categories.map { it.id }.toSet()) })
            DropdownMenuItem(text = { Text("Hide all") }, onClick = { onChange(emptySet()) })
            HorizontalDivider()
            if (categories.isEmpty()) {
                DropdownMenuItem(text = { Text("No tags yet") }, onClick = {}, enabled = false)
            }
            categories.forEach { c ->
                val on = c.id in shown
                val toggle = { onChange(if (on) shown - c.id else shown + c.id) }
                DropdownMenuItem(
                    leadingIcon = { Checkbox(checked = on, onCheckedChange = { toggle() }) },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).background(Color(c.color), CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text("${c.name} (${counts[c.id] ?: 0})")
                        }
                    },
                    // Menu stays open so several tags can be ticked in one go.
                    onClick = toggle,
                )
            }
        }
    }
}

/** Round ✕, 40 dp circle in a 48 dp touch area (same as Truckie). */
@Composable
private fun CloseX(onClose: () -> Unit) {
    Box(
        Modifier.size(48.dp).clickable(onClick = onClose).semantics { contentDescription = "Close map" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("✕", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Live phone position while the map is open; null without permission or before a fix. */
@SuppressLint("MissingPermission")
@Composable
private fun rememberHere(): GeoPoint? {
    val context = LocalContext.current
    var here by remember { mutableStateOf<GeoPoint?>(null) }
    DisposableEffect(Unit) {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var best: Location? = null
        val listener = LocationListener { loc ->
            val b = best
            if (b == null || loc.time >= b.time) { best = loc; here = GeoPoint(loc.latitude, loc.longitude) }
        }
        if (allowed) {
            for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                runCatching {
                    lm.getLastKnownLocation(p)?.let { if (here == null) here = GeoPoint(it.latitude, it.longitude) }
                    if (lm.isProviderEnabled(p)) lm.requestLocationUpdates(p, 3_000L, 5f, listener, Looper.getMainLooper())
                }
            }
        }
        onDispose { runCatching { lm.removeUpdates(listener) } }
    }
    return here
}

@Composable
private fun OsmMap(pins: List<Pin>, categories: List<Category>, here: GeoPoint?) {
    val context = LocalContext.current
    val byId = categories.associateBy { it.id }
    val map = remember {
        setUpOsmdroid(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            minZoomLevel = 3.0
            maxZoomLevel = 19.0
            zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
        }
    }
    val van = remember {
        Marker(map).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = vanIcon(context)
            title = "You are here"
            setInfoWindow(null)
        }
    }
    val icons = remember { HashMap<Int, BitmapDrawable>() }
    // Re-fit only when the set of shown pins changes or the first GPS fix arrives, never while you pan.
    val fitted = remember { arrayOfNulls<Any>(2) }
    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }
    AndroidView(
        factory = { map },
        modifier = Modifier.fillMaxSize(),
        update = { view ->
            val ids = pins.map { it.id }
            if (fitted[0] != ids) {
                view.overlays.removeAll { it is Marker }
                pins.forEach { pin ->
                    val cat = byId[pin.categoryId]
                    val colour = cat?.color ?: 0xFF888888.toInt()
                    view.overlays += Marker(view).apply {
                        position = GeoPoint(pin.lat, pin.lng)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        icon = icons.getOrPut(colour) { pinIcon(context, colour) }
                        title = cat?.let { Exporter.pinName(it, pin) } ?: "Pin"
                        snippet = listOfNotNull(pin.address, pin.note?.takeIf { it.isNotBlank() }).joinToString("\n")
                    }
                }
            }
            if (here != null) {
                van.position = here
                view.overlays.remove(van)
                view.overlays += van // drawn last, on top of pins
            }
            view.invalidate()
            val hadFix = fitted[1] != null
            if (fitted[0] != ids || (here != null && !hadFix && pins.isEmpty())) {
                val points = pins.map { GeoPoint(it.lat, it.lng) }.ifEmpty { listOfNotNull(here) }
                fitAll(view, points)
                fitted[0] = ids
            }
            if (here != null) fitted[1] = here
        },
    )
}

/** Zooms so every shown pin fits (or onto you when nothing is shown). */
private fun fitAll(view: MapView, points: List<GeoPoint>) {
    if (points.isEmpty()) return
    fun fit() {
        if (points.size == 1) {
            view.controller.setZoom(15.0)
            view.controller.setCenter(points[0])
        } else {
            view.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(points), false, 120, 17.0, null)
        }
    }
    if (view.width > 0 && view.height > 0) fit() else view.addOnFirstLayoutListener { _, _, _, _, _ -> fit() }
}

private fun setUpOsmdroid(context: Context) {
    val conf = Configuration.getInstance()
    conf.userAgentValue = "Pinnr/${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})"
    val base = File(context.cacheDir, "osmdroid")
    conf.osmdroidBasePath = base
    conf.osmdroidTileCache = File(base, "tiles")
}

/** Side-view van in orange outline with a white halo, facing right. */
private fun vanIcon(context: Context): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val bmp = Bitmap.createBitmap((46 * d).toInt(), (30 * d).toInt(), Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    fun x(v: Float) = (v + 1f) * d
    fun y(v: Float) = (v + 1f) * d
    // One-piece van body with a sloped nose.
    val body = Path().apply {
        moveTo(x(2f), y(20f)); lineTo(x(2f), y(5f)); lineTo(x(30f), y(5f))
        lineTo(x(40f), y(13f)); lineTo(x(42f), y(20f)); close()
    }
    val window = Path().apply {
        moveTo(x(30f), y(8f)); lineTo(x(37.5f), y(14f)); lineTo(x(30f), y(14f)); close()
    }
    val wheels = listOf(x(10f), x(34f))
    val wheelY = y(22f)
    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * d
        strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6FFFFFF.toInt() }
    val line = Paint(halo).apply { color = HERE_ORANGE; strokeWidth = 2.2f * d }
    fun draw(p: Paint) {
        c.drawPath(body, p); c.drawPath(window, p)
        for (wx in wheels) c.drawCircle(wx, wheelY, 3.6f * d, p)
    }
    draw(halo)
    c.drawPath(body, fill); for (wx in wheels) c.drawCircle(wx, wheelY, 3.6f * d, fill)
    draw(line)
    val hub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = HERE_ORANGE }
    for (wx in wheels) c.drawCircle(wx, wheelY, 1.2f * d, hub)
    return BitmapDrawable(context.resources, bmp)
}

/** Teardrop pin in the tag's colour with a white ring. */
private fun pinIcon(context: Context, colour: Int): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val w = (30 * d).toInt()
    val h = (40 * d).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val r = w / 2f
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colour }
    val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 2 * d }
    c.drawPath(Path().apply {
        moveTo(r, h.toFloat()); lineTo(r - r * 0.62f, r + r * 0.72f); lineTo(r + r * 0.62f, r + r * 0.72f); close()
    }, fill)
    c.drawCircle(r, r, r - d, fill)
    c.drawCircle(r, r, r - 2 * d, edge)
    c.drawCircle(r, r, r * 0.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
    return BitmapDrawable(context.resources, bmp)
}

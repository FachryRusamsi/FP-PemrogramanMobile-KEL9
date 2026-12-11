package com.example.skedarfppemob.features.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.location.Location
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.skedarfppemob.model.Moment
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.ui.components.accentColor
import com.example.skedarfppemob.ui.theme.Skena
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

enum class MapStyle { DARK, STREET }

// Esri memakai urutan z/y/x. Dark Gray Canvas hanya sampai zoom 16 — di atas itu osmdroid
// memperbesar tile zoom 16 secara otomatis.
private val ESRI_DARK = object : OnlineTileSourceBase(
    "EsriDarkGray", 0, 16, 256, ".jpg",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/"),
    "Tiles © Esri — Esri, HERE, Garmin, © OpenStreetMap contributors"
) {
    override fun getTileURLString(pMapTileIndex: Long): String =
        baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" + MapTileIndex.getY(pMapTileIndex) + "/" + MapTileIndex.getX(pMapTileIndex)
}

private val ESRI_STREET = object : OnlineTileSourceBase(
    "EsriWorldStreetMap", 0, 19, 256, ".png",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"),
    "Tiles © Esri"
) {
    override fun getTileURLString(pMapTileIndex: Long): String =
        baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" + MapTileIndex.getY(pMapTileIndex) + "/" + MapTileIndex.getX(pMapTileIndex)
}

private fun MapStyle.tileSource(): OnlineTileSourceBase = if (this == MapStyle.DARK) ESRI_DARK else ESRI_STREET

/** Kontrol kamera peta dari luar composable (mis. tombol "lokasiku"). */
class SkenaMapController {
    internal var map: MapView? = null
    fun animateTo(lat: Double, lng: Double, zoom: Double? = null) {
        val m = map ?: return
        if (m.width == 0) {
            // Peta belum di-layout (mis. baru pindah tab) -> langsung set, tanpa animasi.
            zoom?.let { m.controller.setZoom(it) }
            m.controller.setCenter(GeoPoint(lat, lng))
        } else {
            m.controller.animateTo(GeoPoint(lat, lng), zoom ?: m.zoomLevelDouble, 600L)
        }
    }

    /** Zoom supaya semua titik kelihatan (dipakai saat filter berubah). */
    fun fitTo(points: List<GeoPoint>) {
        val m = map ?: return
        when {
            points.isEmpty() -> return
            points.size == 1 -> animateTo(points[0].latitude, points[0].longitude, 16.0)
            else -> m.post {
                val box = org.osmdroid.util.BoundingBox.fromGeoPointsSafe(points).increaseByScale(1.4f)
                m.zoomToBoundingBox(box, true, 80, 17.0, 600L)
            }
        }
    }
}

@Composable
fun SkenaMap(
    places: List<Place>,
    selectedId: String?,
    userLocation: Location?,
    modifier: Modifier = Modifier,
    moments: List<Moment> = emptyList(),
    style: MapStyle = MapStyle.DARK,
    mapController: SkenaMapController = remember { SkenaMapController() },
    initialZoom: Double = 15.0,
    onPlaceClick: (Place) -> Unit = {},
    onMomentClick: (Moment) -> Unit = {},
    onMapTap: () -> Unit = {},
    onLongPress: ((GeoPoint) -> Unit)? = null,
    /** Kalau diisi, ketukan di peta mengirim koordinat titiknya (mode Spill Tempat). */
    onTapAt: ((GeoPoint) -> Unit)? = null,
    /** Titik sementara yang sedang dipilih user (pin Spill Tempat). */
    draftPoint: GeoPoint? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val icons = remember { MarkerIcons(context) }

    val mapView = remember {
        MapView(context).apply {
            // Pasang sumber tile SEBELUM peta tampil. Kalau tidak, osmdroid sempat memakai
            // default (tile.openstreetmap.org) yang menolak aplikasi ini dengan "403 Access blocked".
            setTileSource(style.tileSource())
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 4.0
            maxZoomLevel = 19.5
            controller.setZoom(initialZoom)
            val start = userLocation?.let { GeoPoint(it.latitude, it.longitude) }
                ?: places.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) }
                ?: GeoPoint(-7.2820, 112.7950) // ITS Surabaya
            controller.setCenter(start)
        }
    }
    mapController.map = mapView

    LaunchedEffect(style) {
        val src = style.tileSource()
        if (mapView.tileProvider.tileSource.name() != src.name()) mapView.setTileSource(src)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    val onPlaceClickState by rememberUpdatedState(onPlaceClick)
    val onMomentClickState by rememberUpdatedState(onMomentClick)
    val onTapState by rememberUpdatedState(onMapTap)
    val onLongPressState by rememberUpdatedState(onLongPress)
    val onTapAtState by rememberUpdatedState(onTapAt)

    val eventsOverlay = remember {
        MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                val pick = onTapAtState
                if (pick != null && p != null) { pick(p); return true }
                onTapState(); return false
            }
            override fun longPressHelper(p: GeoPoint?): Boolean {
                val cb = onLongPressState ?: return false
                p?.let(cb); return true
            }
        })
    }
    val copyright = remember { CopyrightOverlay(context).apply { setTextColor(android.graphics.Color.LTGRAY) } }

    val placeMarkers = remember(places, selectedId) {
        // Yang terpilih digambar terakhir supaya selalu di atas.
        places.sortedBy { it.id == selectedId }.map { place ->
            Marker(mapView).apply {
                position = GeoPoint(place.latitude, place.longitude)
                title = place.name
                icon = icons.forPlace(place, place.id == selectedId)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setOnMarkerClickListener { _, _ -> onPlaceClickState(place); true }
            }
        }
    }
    val momentMarkers = remember(moments) {
        moments.filter { it.latitude != null && it.longitude != null }.map { m ->
            Marker(mapView).apply {
                position = GeoPoint(m.latitude!!, m.longitude!!)
                icon = icons.moment()
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                setOnMarkerClickListener { _, _ -> onMomentClickState(m); true }
            }
        }
    }
    val me = remember {
        Marker(mapView).apply {
            icon = icons.me()
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            setInfoWindow(null)
            setOnMarkerClickListener { _, _ -> true }
        }
    }

    val draftMarker = remember {
        Marker(mapView).apply {
            icon = icons.draft()
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            setInfoWindow(null)
            setOnMarkerClickListener { _, _ -> true }
        }
    }

    var centeredOnUser by remember { mutableStateOf(userLocation != null) }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { map ->
            map.overlays.clear()
            map.overlays.add(eventsOverlay)
            map.overlays.add(copyright)
            map.overlays.addAll(momentMarkers)
            userLocation?.let { loc ->
                me.position = GeoPoint(loc.latitude, loc.longitude)
                map.overlays.add(me)
                if (!centeredOnUser) {
                    map.controller.animateTo(me.position, initialZoom, 800L)
                    centeredOnUser = true
                }
            }
            map.overlays.addAll(placeMarkers)
            draftPoint?.let {
                draftMarker.position = it
                map.overlays.add(draftMarker)
            }
            map.invalidate()
        }
    )
}

/** Ikon marker digambar langsung dengan Canvas — tidak perlu file drawable. */
private class MarkerIcons(private val context: Context) {
    private val density = context.resources.displayMetrics.density
    private val cache = HashMap<String, Drawable>()

    fun forPlace(place: Place, selected: Boolean): Drawable {
        val glyph = when {
            place.type == PlaceType.COFFEE_SHOP -> "☕"
            place.isVenueOnly -> "🎵"
            else -> "🎸"
        }
        // Warna sama dengan kartu/tag: mint untuk hasil spill, biru cafe, ungu venue, pink gigs.
        val color = place.accentColor()
        return cache.getOrPut("${color.toArgb()}$glyph$selected") { pin(color.toArgb(), glyph, selected) }
    }

    fun moment(): Drawable = cache.getOrPut("moment") {
        val size = (30 * density).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.WHITE
        c.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size * 0.3f, size * 0.3f, p)
        p.color = Skena.Moment.toArgb()
        val inset = 2.5f * density
        c.drawRoundRect(inset, inset, size - inset, size - inset, size * 0.25f, size * 0.25f, p)
        drawGlyph(c, "📸", size / 2f, size / 2f, size * 0.5f)
        BitmapDrawable(context.resources, bmp)
    }

    /** Pin Spill Tempat: lebih besar, warna aksen, dengan cincin putih. */
    fun draft(): Drawable = cache.getOrPut("draft") { pin(Skena.Spill.toArgb(), "📍", selected = true) }

    fun me(): Drawable = cache.getOrPut("me") {
        val size = (34 * density).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = size / 2f
        p.color = 0x553DA5FF
        c.drawCircle(r, r, r, p)
        p.color = android.graphics.Color.WHITE
        c.drawCircle(r, r, r * 0.45f, p)
        p.color = 0xFF2F80FF.toInt()
        c.drawCircle(r, r, r * 0.33f, p)
        BitmapDrawable(context.resources, bmp)
    }

    private fun pin(color: Int, glyph: String, selected: Boolean): Drawable {
        val d = if (selected) 48 * density else 36 * density
        val tail = d * 0.28f
        val w = d.toInt()
        val h = (d + tail).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = d / 2f

        // ekor pin
        val path = Path().apply {
            moveTo(r - r * 0.42f, r + r * 0.6f)
            lineTo(r, h.toFloat())
            lineTo(r + r * 0.42f, r + r * 0.6f)
            close()
        }
        p.color = android.graphics.Color.WHITE
        c.drawPath(path, p)
        c.drawCircle(r, r, r, p)
        p.color = color
        c.drawCircle(r, r, r - 2.5f * density, p)
        if (selected) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2f * density
            p.color = android.graphics.Color.WHITE
            c.drawCircle(r, r, r - 5.5f * density, p)
            p.style = Paint.Style.FILL
        }
        drawGlyph(c, glyph, r, r, d * 0.45f)
        return BitmapDrawable(context.resources, bmp)
    }

    private fun drawGlyph(c: Canvas, glyph: String, cx: Float, cy: Float, textSize: Float) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            textAlign = Paint.Align.CENTER
        }
        val fm = tp.fontMetrics
        c.drawText(glyph, cx, cy - (fm.ascent + fm.descent) / 2f, tp)
    }
}

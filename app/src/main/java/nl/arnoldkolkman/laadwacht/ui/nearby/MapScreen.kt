package nl.arnoldkolkman.laadwacht.ui.nearby

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import nl.arnoldkolkman.laadwacht.domain.Format
import nl.arnoldkolkman.laadwacht.domain.LocationItem
import nl.arnoldkolkman.laadwacht.location.LocationProvider
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import nl.arnoldkolkman.laadwacht.model.BoundingBox
import nl.arnoldkolkman.laadwacht.ui.common.AvailabilityChip
import nl.arnoldkolkman.laadwacht.ui.theme.StatusColors
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.FolderOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

@Composable
fun MapScreen(
    state: NearbyUiState,
    onAreaChanged: (BoundingBox) -> Unit,
    onMyLocation: () -> Unit,
    onOpen: (LocationItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var selected by remember { mutableStateOf<List<LocationItem>?>(null) }
    val areaCallback by rememberUpdatedState(onAreaChanged)

    val folder = remember { FolderOverlay() }
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 7.0
            maxZoomLevel = 19.0
            val start = state.myLocation ?: state.center ?: LocationProvider.FALLBACK
            controller.setZoom(14.5)
            controller.setCenter(GeoPoint(start.latitude, start.longitude))
            overlays.add(folder)
            addMapListener(
                DelayedMapListener(
                    object : MapListener {
                        override fun onScroll(event: ScrollEvent?) = report()
                        override fun onZoom(event: ZoomEvent?) = report()
                        private fun report(): Boolean {
                            val bb = boundingBox
                            areaCallback(BoundingBox(bb.lonWest, bb.latSouth, bb.lonEast, bb.latNorth))
                            return true
                        }
                    },
                    500,
                ),
            )
        }
    }
    val myLocationOverlay = remember(state.hasLocationPermission) {
        if (!state.hasLocationPermission) null
        else MyLocationNewOverlay(GpsMyLocationProvider(context), mapView).also { mapView.overlays.add(it) }
    }

    DisposableEffect(lifecycle, myLocationOverlay) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { mapView.onResume(); myLocationOverlay?.enableMyLocation() }
                Lifecycle.Event.ON_PAUSE -> { myLocationOverlay?.disableMyLocation(); mapView.onPause() }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume(); myLocationOverlay?.enableMyLocation()
        }
        onDispose {
            lifecycle.removeObserver(observer)
            myLocationOverlay?.disableMyLocation()
            mapView.onPause()
        }
    }
    DisposableEffect(Unit) { onDispose { mapView.onDetach() } }

    // Markers bijwerken als de lijst verandert. Locaties op (vrijwel) dezelfde plek, binnen ~10 m,
    // worden één marker; anders liggen ze precies over elkaar en lijken ze te ontbreken.
    LaunchedEffect(state.items) {
        folder.items.clear()
        val groups = MapGrouping.group(state.items)
        groups.forEach { group ->
            val first = group.first()
            val status = MapGrouping.status(group)
            folder.add(
                Marker(mapView).apply {
                    position = GeoPoint(first.location.latitude, first.location.longitude)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = MarkerIcons.get(context, status, group.sumOf { it.summary.available }, stacked = group.size > 1)
                    title = first.location.address
                    setOnMarkerClickListener { _, _ -> selected = group; true }
                },
            )
        }
        selected = selected?.let { sel ->
            val ids = sel.map { it.location.id }.toSet()
            groups.firstOrNull { g -> g.any { it.location.id in ids } }
        }
        mapView.invalidate()
    }

    Box(modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        state.error?.let {
            Card(Modifier.align(Alignment.TopCenter).padding(12.dp)) {
                Text(it, Modifier.padding(8.dp), color = MaterialTheme.colorScheme.error)
            }
        }
        SmallFloatingActionButton(
            onClick = {
                onMyLocation()
                state.myLocation?.let { mapView.controller.animateTo(GeoPoint(it.latitude, it.longitude)) }
                myLocationOverlay?.myLocation?.let { mapView.controller.animateTo(it) }
            },
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        ) { Icon(Icons.Default.MyLocation, contentDescription = "Mijn locatie") }

        Text(
            "© OpenStreetMap-bijdragers",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
        )

        selected?.let { group ->
            Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp)) {
                Column(Modifier.padding(12.dp).heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    if (group.size > 1) {
                        Text("${group.size} locaties op deze plek", style = MaterialTheme.typography.labelLarge)
                    }
                    group.forEachIndexed { i, item ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Text(item.location.address, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(item.location.operatorName ?: "Onbekende exploitant", style = MaterialTheme.typography.bodyMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AvailabilityChip(item.summary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${Format.power(item.summary.maxPowerKw)} · ${Format.distance(item.distanceMeters)}",
                                Modifier.weight(1f),
                            )
                            Button(onClick = { onOpen(item) }) { Text("Details") }
                        }
                    }
                }
            }
        }
    }
}

/** Groepeert locaties die op dezelfde plek liggen (afgerond op 4 decimalen, ~10 m). */
object MapGrouping {
    fun group(items: List<LocationItem>): List<List<LocationItem>> =
        items.groupBy { Math.round(it.location.latitude * 1e4) to Math.round(it.location.longitude * 1e4) }.values.toList()

    fun status(group: List<LocationItem>): AvailabilityStatus = when {
        group.any { it.summary.status == AvailabilityStatus.AVAILABLE } -> AvailabilityStatus.AVAILABLE
        group.any { it.summary.status == AvailabilityStatus.OCCUPIED } -> AvailabilityStatus.OCCUPIED
        else -> AvailabilityStatus.UNKNOWN
    }
}

/** Ronde markers in de statuskleur met het aantal vrije plekken erin. */
private object MarkerIcons {
    private val cache = HashMap<Triple<AvailabilityStatus, Int, Boolean>, BitmapDrawable>()

    /** [stacked]: meerdere locaties op één plek, met een extra ring als hint. */
    fun get(context: Context, status: AvailabilityStatus, available: Int, stacked: Boolean = false): BitmapDrawable {
        val label = available.coerceAtMost(99)
        return cache.getOrPut(Triple(status, label, stacked)) {
            val density = context.resources.displayMetrics.density
            val size = ((if (stacked) 36 else 30) * density).toInt()
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val r = size / 2f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            if (stacked) {
                paint.color = StatusColors.of(status).toArgb()
                canvas.drawCircle(r, r, r, paint)
                paint.color = android.graphics.Color.WHITE
                canvas.drawCircle(r, r, r - 2.5f * density, paint)
            } else {
                paint.color = android.graphics.Color.WHITE
                canvas.drawCircle(r, r, r, paint)
            }
            paint.color = StatusColors.of(status).toArgb()
            canvas.drawCircle(r, r, r - (if (stacked) 5f else 2.5f) * density, paint)
            paint.color = android.graphics.Color.WHITE
            paint.textSize = 13 * density
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textAlign = Paint.Align.CENTER
            val text = if (status == AvailabilityStatus.UNKNOWN) "?" else label.toString()
            canvas.drawText(text, r, r - (paint.descent() + paint.ascent()) / 2, paint)
            BitmapDrawable(context.resources, bmp)
        }
    }
}

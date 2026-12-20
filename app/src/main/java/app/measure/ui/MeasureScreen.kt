package app.measure.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.measure.R
import app.measure.ResultHolder
import app.measure.ar.ArGlView
import app.measure.ar.ArSessionHolder
import app.measure.ar.ArState
import app.measure.ar.FrameData
import app.measure.geometry.formatArea
import app.measure.geometry.formatLength
import app.measure.geometry.measure.Hint
import app.measure.geometry.measure.MeasureSession
import app.measure.geometry.measure.Mode
import app.measure.geometry.measure.PlaceResult
import app.measure.geometry.measure.Preview
import app.measure.geometry.measure.Warning
import app.measure.settings.UnitPrefs
import app.measure.geometry.allInView
import app.measure.share.Panorama
import app.measure.share.PhotoLabels
import app.measure.share.Shot
import app.measure.ui.theme.Accent
import app.measure.ui.theme.OnAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

@Composable
fun MeasureScreen(mode: Mode, unitPrefs: UnitPrefs, onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    LaunchedEffect(Unit) { if (!hasCamera) askCamera.launch(Manifest.permission.CAMERA) }

    if (!hasCamera) {
        Message(stringResource(R.string.camera_permission_needed), onBack) {
            Button(onClick = { askCamera.launch(Manifest.permission.CAMERA) }) { Text(stringResource(R.string.grant_permission)) }
        }
        return
    }
    ArMeasure(mode, unitPrefs, onBack, onDone)
}

@Composable
private fun ArMeasure(mode: Mode, unitPrefs: UnitPrefs, onBack: () -> Unit, onDone: () -> Unit) {
    val activity = LocalActivity.current ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val holder = remember { ArSessionHolder(activity) }
    val frames = remember { MutableStateFlow<FrameData?>(null) }
    val glView = remember { ArGlView(activity, { holder.session }, { frames.value = it }) }
    var arState by remember { mutableStateOf<ArState>(ArState.Checking) }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    arState = holder.resume()
                    glView.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    glView.onPause()
                    holder.pause()
                }
                else -> Unit
            }
        }
        // addObserver replays the current state, so ON_RESUME arrives here if already resumed.
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            glView.onPause()
            holder.close()
        }
    }

    when (arState) {
        ArState.Unsupported -> return Message(stringResource(R.string.ar_not_supported), onBack)
        ArState.NeedsUpdate -> return Message(stringResource(R.string.ar_needs_update), onBack)
        ArState.CameraUnavailable -> return Message(stringResource(R.string.camera_permission_needed), onBack)
        else -> Unit
    }

    val session = remember { MeasureSession(mode).also { glView.onFloor = mode != Mode.LENGTH } }
    /** The picture that stays on screen once both ends are placed, so nothing can move any more. */
    var frozen by remember { mutableStateOf<Bitmap?>(null) }
    val frame by frames.collectAsState()
    var preview by remember { mutableStateOf<Preview?>(null) }
    var points by remember { mutableStateOf(session.points.toList()) }
    var closed by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val lengthUnit = remember { unitPrefs.lengthUnit }
    val areaUnit = remember { unitPrefs.areaUnit }
    val lengthLabel = lengthUnitLabel(lengthUnit)
    val areaLabel = areaUnitLabel(areaUnit)

    LaunchedEffect(frame) {
        val f = frame ?: return@LaunchedEffect
        if (frozen != null) return@LaunchedEffect
        val before = preview
        if (session.updatePoints(f.anchorPoints)) points = session.points.toList()
        val next = session.onFrame(f.input)
        if (next.snappedToCorner && before?.snappedToCorner != true) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        preview = next
    }

    val scope = rememberCoroutineScope()
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var finishing by remember { mutableStateOf(false) }
    var torch by remember { mutableStateOf(false) }
    var tips by remember { mutableStateOf(!unitPrefs.tipsSeen) }

    /**
     * The camera picture with the sizes written on it. Null when no side is in view, unless
     * [anyView]; the points are taken from the very frame in the picture.
     */
    suspend fun snapshot(anyView: Boolean = false): Bitmap? = withTimeoutOrNull(4000) {
        val wanted = session.points.size
        while (true) {
            val (picture, data, shots) = suspendCancellableCoroutine<Triple<Bitmap?, FrameData?, List<Shot>>> { done ->
                glView.capture { p, d, all -> if (done.isActive) done.resume(Triple(p, d, all)) }
            }
            val corners = data?.anchorPoints.orEmpty()
            // The frame may be from just before the last point reached the camera thread.
            if (picture == null || data == null || corners.size != wanted) { delay(40); continue }
            val links = session.links
            // One view rarely holds a long side: then join what the camera saw on the way.
            if (mode != Mode.ROOM && links.isNotEmpty() && !allInView(corners, data.view, data.projection, data.width, data.height)) {
                val whole = withContext(Dispatchers.Default) {
                    runCatching { Panorama.make(corners, links, shots) { "${formatLength(it, lengthUnit)} $lengthLabel" } }.getOrNull()
                }
                if (whole != null) {
                    if (anyView) session.updatePoints(corners)
                    return@withTimeoutOrNull whole
                }
            }
            val sides = links.map { (a, b) -> corners[a] to corners[b] }
            val shown = PhotoLabels.draw(picture, data, sides) { "${formatLength(it, lengthUnit)} $lengthLabel" }
            if (anyView) session.updatePoints(corners)
            return@withTimeoutOrNull if (shown > 0 || anyView) picture else null
        }
        @Suppress("UNREACHABLE_CODE") null
    }

    fun finish() {
        val r = session.result() ?: return
        if (finishing) return
        finishing = true
        val approximate = frame?.approximate == true
        scope.launch {
            ResultHolder.current = if (r.warning == null && approximate) r.copy(warning = Warning.ESTIMATED) else r
            ResultHolder.photo = photo ?: frozen ?: snapshot()
            onDone()
        }
    }

    fun refresh() {
        points = session.points.toList()
        closed = session.isClosed
        glView.links = session.links
    }

    fun undo() {
        val hadPoints = session.points.size
        session.undo()
        if (session.points.size < hadPoints) glView.removeLastAnchor()
        refresh()
    }

    BackHandler { onBack() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { glView }, modifier = Modifier.fillMaxSize())
        frozen?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().background(Color(0xFF18242C)), contentScale = ContentScale.Fit) }
        if (frozen == null) MeasureOverlay(frame, points, session.links, closed, preview) { m -> "${formatLength(m, lengthUnit)} $lengthLabel" }

        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundTool(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                Spacer(Modifier.weight(1f))
                RoundTool({ tips = true }) { Icon(painterResource(R.drawable.ic_help), stringResource(R.string.settings_tips)) }
                RoundTool({
                    if (holder.setTorch(!torch)) torch = !torch
                    else Toast.makeText(activity, R.string.measure_torch_failed, Toast.LENGTH_SHORT).show()
                }, on = torch) { Icon(painterResource(R.drawable.ic_torch), stringResource(R.string.measure_torch)) }
                if (points.size >= 2 && frozen == null) {
                    RoundTool({
                        scope.launch {
                            val taken = snapshot()
                            if (taken != null) photo = taken
                            val text = if (taken != null) R.string.measure_photo_done else R.string.measure_photo_failed
                            Toast.makeText(activity, text, Toast.LENGTH_SHORT).show()
                        }
                    }, on = photo != null) { Icon(painterResource(R.drawable.ic_camera), stringResource(R.string.measure_photo)) }
                }
            }
            val result = session.result()
            val instruction = when {
                frozen != null -> null
                preview?.hint == Hint.TRACKING_POOR -> stringResource(R.string.hint_tracking_poor)
                preview?.hint == Hint.MOVE_SLOWLY_TO_FIND_SURFACE -> stringResource(R.string.hint_find_surface)
                preview?.hint == Hint.AIM_AT_FLOOR -> stringResource(R.string.hint_aim_floor)
                points.isEmpty() && mode == Mode.WALL -> stringResource(R.string.wall_step_start)
                mode == Mode.WALL && session.hasWidth -> stringResource(R.string.measure_wall_height)
                mode == Mode.WALL && session.hasHeight -> stringResource(R.string.wall_step_width)
                mode == Mode.WALL -> stringResource(R.string.wall_step_either)
                points.isEmpty() -> stringResource(R.string.measure_tap_first)
                points.size == 1 -> stringResource(R.string.measure_tap_end)
                mode == Mode.ROOM && points.size >= 3 && !closed -> stringResource(R.string.measure_close_hint)
                else -> null
            }
            instruction?.let { Banner(it) }
            // The last side and the total, shown once a side exists (never while walking to a point).
            val sides = session.links.map { (a, b) -> session.points[a].distanceTo(session.points[b]) }
            if (sides.isNotEmpty()) {
                val last = "${formatLength(sides.last(), lengthUnit)} $lengthLabel"
                val text = when {
                    mode == Mode.WALL -> stringResource(if (session.hasHeight) R.string.result_height else R.string.result_width) + ": " + last
                    sides.size == 1 -> last
                    else -> stringResource(R.string.measure_last_and_total, last, "${formatLength(sides.sum(), lengthUnit)} $lengthLabel")
                }
                // Marked as approximate until ARCore has found the real surface under each point.
                BigReading(if (frame?.approximate == true) "≈ $text" else text)
                if (frame?.approximate == true && frozen == null) Banner(stringResource(R.string.measure_approximate))
            }
            if (mode == Mode.ROOM && points.size == 3 && !closed && result?.areaM2 != null) {
                Banner(
                    stringResource(R.string.rectangle_area_now, "${formatArea(result.areaM2!!, areaUnit)} $areaLabel") +
                        "\n" + stringResource(R.string.continue_corners),
                )
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(onClick = { frozen = null; undo() }, enabled = points.isNotEmpty()) {
                Text(stringResource(R.string.measure_undo))
            }
            Button(
                onClick = {
                    if (frozen != null) { frozen = null; return@Button }
                    val placed = session.place()
                    if (placed == PlaceResult.ADDED || placed == PlaceResult.COMPLETE) glView.addAnchor(session.points.last(), session.lastPlacedEstimateEye, session.lastPlacedNormal)
                    when (placed) {
                        PlaceResult.COMPLETE, PlaceResult.CLOSED -> { refresh(); finish() }
                        PlaceResult.ADDED -> {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            refresh()
                            if (mode == Mode.LENGTH && session.points.size >= 2) scope.launch { frozen = snapshot(anyView = true); points = session.points.toList() }
                        }
                        else -> Unit
                    }
                },
                enabled = (preview?.canPlace == true || frozen != null) && !finishing,
                modifier = Modifier.heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
            ) { Text(stringResource(if (frozen != null) R.string.measure_another_side else R.string.measure_add_point)) }
            FilledTonalButton(onClick = ::finish, enabled = session.result() != null && points.isNotEmpty() && !finishing) {
                Text(stringResource(R.string.measure_finish))
            }
        }
    }
    if (tips) TipsDialog { tips = false; unitPrefs.tipsSeen = true }
}

@Composable
private fun RoundTool(onClick: () -> Unit, on: Boolean = false, icon: @Composable () -> Unit) {
    FilledIconButton(
        onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (on) Accent else Color.Black.copy(alpha = 0.5f),
            contentColor = if (on) OnAccent else Color.White,
        ),
        content = icon,
    )
}

@Composable
private fun BigReading(text: String) {
    Text(
        text,
        color = Color.Black,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(Accent, RoundedCornerShape(16.dp))
            .padding(12.dp),
    )
}

@Composable
private fun Banner(text: String) {
    Text(
        text,
        color = Color.White,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(12.dp),
    )
}

@Composable
private fun Message(text: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        action()
        FilledTonalButton(onClick = onBack) { Text(stringResource(R.string.back)) }
    }
}

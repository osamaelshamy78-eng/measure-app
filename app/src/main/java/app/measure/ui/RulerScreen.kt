package app.measure.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.measure.AppGraph
import app.measure.R
import app.measure.geometry.CARD_LENGTH_MM
import app.measure.geometry.Ruler
import app.measure.geometry.TickKind
import app.measure.geometry.formatCm
import app.measure.geometry.formatMm
import kotlinx.coroutines.launch

private val Ink = Color(0xFF1B1B1B)
private val Handle = Color(0xFFE53935)

/**
 * A millimetre ruler down the left edge of the screen, starting at the very top.
 * The user drags the red line to the item's end; in calibration mode, to a bank card's end.
 */
@Composable
fun RulerScreen(graph: AppGraph, onBack: () -> Unit, onSaved: () -> Unit) {
    val view = LocalView.current
    val activity = LocalActivity.current
    val dpi = remember { view.resources.displayMetrics.ydpi.toDouble() }
    var calibration by remember { mutableDoubleStateOf(graph.unitPrefs.rulerCalibration) }
    val ruler = Ruler(dpi, calibration)
    var handleY by remember { mutableFloatStateOf(ruler.px(50.0).toFloat()) }
    var calibrating by remember { mutableStateOf(false) }
    var calibrationError by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()

    // Full screen and screen kept on, so the ruler really starts at the top edge.
    DisposableEffect(activity) {
        view.keepScreenOn = true
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            view.keepScreenOn = false
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val mm = ruler.mm(handleY.toDouble())

    Box(Modifier.fillMaxSize().background(Color(0xFFFFF8E1))) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { handleY = it.y } }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ -> handleY = change.position.y.coerceIn(0f, size.height.toFloat()) }
                },
        ) {
            for (t in ruler.ticks(size.height.toDouble())) {
                val y = t.px.toFloat()
                val len = when (t.kind) {
                    TickKind.CM -> 46.dp.toPx()
                    TickKind.HALF_CM -> 32.dp.toPx()
                    TickKind.MM -> 18.dp.toPx()
                }
                drawLine(Ink, Offset(0f, y), Offset(len, y), strokeWidth = if (t.kind == TickKind.MM) 2f else 3f)
                if (t.kind == TickKind.CM && t.mm > 0) {
                    val label = measurer.measure("${t.mm / 10}", TextStyle(color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                    drawText(label, topLeft = Offset(len + 6.dp.toPx(), y - label.size.height / 2f))
                }
            }
            drawLine(Handle, Offset(0f, handleY), Offset(size.width, handleY), strokeWidth = 4f)
            drawCircle(Handle, 14.dp.toPx(), Offset(size.width - 40.dp.toPx(), handleY))
        }

        Column(
            Modifier.align(Alignment.Center).padding(start = 96.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!calibrating) {
                Text(
                    "${formatMm(mm)} ${stringResource(R.string.unit_mm_short)}",
                    style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = Ink,
                )
                Text("${formatCm(mm)} ${stringResource(R.string.unit_cm_short)}", style = MaterialTheme.typography.titleLarge, color = Ink)
            }
            Text(
                stringResource(if (calibrating) R.string.ruler_calibrate_hint else R.string.ruler_hint),
                textAlign = TextAlign.Center, color = Ink, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 12.dp),
            )
            if (calibrating && calibrationError) {
                Text(stringResource(R.string.ruler_calibrate_bad), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
        }

        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Ink)
        }

        Row(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(start = 80.dp, end = 16.dp, bottom = 16.dp)
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            if (calibrating) {
                TextButton(onClick = {
                    calibration = 1.0
                    graph.unitPrefs.rulerCalibration = 1.0
                    calibrating = false
                }) { Text(stringResource(R.string.ruler_calibrate_reset)) }
                Button(onClick = {
                    val factor = Ruler.calibrationFor(handleY.toDouble(), dpi, CARD_LENGTH_MM)
                    if (factor == null) {
                        calibrationError = true
                    } else {
                        calibration = factor
                        graph.unitPrefs.rulerCalibration = factor
                        calibrating = false
                    }
                }) { Text(stringResource(R.string.ruler_calibrate_done)) }
            } else {
                FilledTonalButton(onClick = {
                    calibrating = true
                    calibrationError = false
                    handleY = Ruler(dpi, 1.0).px(CARD_LENGTH_MM).toFloat()
                }) { Text(stringResource(R.string.ruler_calibrate)) }
                Button(onClick = { naming = true }, enabled = mm >= 1.0) { Text(stringResource(R.string.save)) }
            }
        }
    }

    if (naming) {
        SaveDialog(
            onConfirm = { name ->
                naming = false
                scope.launch { graph.repository.saveRuler(name, mm / 1000); onSaved() }
            },
            onDismiss = { naming = false },
        )
    }
}

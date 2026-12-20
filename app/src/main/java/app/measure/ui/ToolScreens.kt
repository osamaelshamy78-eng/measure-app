package app.measure.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.measure.R
import app.measure.geometry.AreaUnit
import app.measure.geometry.LengthUnit
import app.measure.geometry.Tilt
import app.measure.geometry.parseUserNumber
import app.measure.geometry.tiltOf
import app.measure.ui.theme.Accent
import java.math.BigDecimal
import java.math.MathContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

private val LevelGreen = Color(0xFF1E9E5A)

/** A spirit level: a round bubble with the phone lying flat, a tilting line with it on its edge. */
@Composable
fun LevelScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    var tilt by remember { mutableStateOf<Tilt?>(null) }
    var missing by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val smooth = DoubleArray(3)
        var first = true
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                for (i in 0..2) smooth[i] = if (first) e.values[i].toDouble() else smooth[i] * 0.85 + e.values[i] * 0.15
                first = false
                tilt = tiltOf(smooth[0], smooth[1], smooth[2])
            }

            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit
        }
        if (sensor == null) missing = true else manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        view.keepScreenOn = true
        onDispose {
            manager.unregisterListener(listener)
            view.keepScreenOn = false
        }
    }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.level_title), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (missing) Text(stringResource(R.string.level_none)) else tilt?.let { LevelContent(it) }
        }
    }
}

@Composable
fun LevelContent(raw: Tilt) {
    // Setting zero lets the user compare with any surface, and hides a phone's own small error.
    var zero by remember { mutableStateOf<Tilt?>(null) }
    val z = zero?.takeIf { it.flat == raw.flat }
    val x = raw.x - (z?.x ?: 0.0)
    val y = raw.y - (z?.y ?: 0.0)
    val angle = if (z == null) raw.angle else if (raw.flat) hypot(x, y) else raw.angle - z.angle
    val level = abs(angle) < 0.35
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(level) { if (level) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }

    val ink = MaterialTheme.colorScheme.onSurface
    val color = if (level) LevelGreen else Accent
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(if (raw.flat) R.string.level_flat else R.string.level_upright), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(Modifier.fillMaxWidth(0.85f).aspectRatio(1f)) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension / 2 - 8f
            drawCircle(ink.copy(alpha = 0.06f), r, c)
            drawCircle(ink.copy(alpha = 0.35f), r, c, style = Stroke(4f))
            if (raw.flat) {
                val bubble = r * 0.18f
                drawCircle(ink.copy(alpha = 0.35f), bubble * 1.25f, c, style = Stroke(4f))
                drawLine(ink.copy(alpha = 0.2f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 3f)
                drawLine(ink.copy(alpha = 0.2f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 3f)
                // Full travel at 15 degrees; the bubble floats to the high side.
                var dx = (x / 15 * r).toFloat()
                var dy = (-y / 15 * r).toFloat()
                val far = hypot(dx, dy)
                val limit = r - bubble
                if (far > limit) { dx *= limit / far; dy *= limit / far }
                drawCircle(color, bubble, Offset(c.x + dx, c.y + dy))
            } else {
                drawLine(ink.copy(alpha = 0.25f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 4f)
                rotate(angle.toFloat(), c) {
                    drawLine(color, Offset(c.x - r * 0.9f, c.y), Offset(c.x + r * 0.9f, c.y), 14f)
                }
            }
        }
        Text(
            String.format(Locale.US, "%.1f°", abs(angle)),
            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            if (level) stringResource(R.string.level_ok) else " ",
            color = LevelGreen,
            style = MaterialTheme.typography.titleLarge,
        )
        OutlinedButton(onClick = { zero = if (z == null) raw else null }) {
            Text(stringResource(if (z == null) R.string.level_zero else R.string.level_reset))
        }
    }
}

/** One number shown in every unit at once. */
@Composable
fun ConvertScreen(onBack: () -> Unit) {
    var area by rememberSaveable { mutableStateOf(false) }
    var length by rememberSaveable { mutableStateOf(LengthUnit.M) }
    var surface by rememberSaveable { mutableStateOf(AreaUnit.M2) }
    var text by rememberSaveable { mutableStateOf("1") }
    val value = parseUserNumber(text)
    Scaffold(topBar = { BackTopBar(stringResource(R.string.convert_title), onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!area, { area = false }, { Text(stringResource(R.string.convert_length)) })
                FilterChip(area, { area = true }, { Text(stringResource(R.string.convert_area)) })
            }
            val from = if (area) areaUnitLabel(surface) else lengthUnitLabel(length)
            NumberField(text, { text = it }, "${stringResource(R.string.convert_value)} ($from)", Modifier.fillMaxWidth())
            SelectionContainer {
                Panel {
                    if (area) {
                        AreaUnit.entries.forEach { u -> UnitRow(areaUnitLabel(u), value?.let { u.fromM2(surface.toM2(it)) }, u == surface) { surface = u } }
                    } else {
                        LengthUnit.entries.forEach { u -> UnitRow(lengthUnitLabel(u), value?.let { u.fromMetres(length.toMetres(it)) }, u == length) { length = u } }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitRow(name: String, value: Double?, selected: Boolean, onSelect: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(selected, onSelect, { Text(name) })
        Text(
            value?.let(::sixDigits) ?: "—",
            Modifier.weight(1f),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** Six significant digits without an exponent: enough for building work, and easy to read. */
internal fun sixDigits(v: Double): String =
    BigDecimal(v).round(MathContext(6)).stripTrailingZeros().toPlainString()

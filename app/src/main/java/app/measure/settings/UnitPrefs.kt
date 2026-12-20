package app.measure.settings

import android.content.Context
import androidx.core.content.edit
import app.measure.geometry.AreaUnit
import app.measure.geometry.LengthUnit

/** The units the user wants to see. Values are always stored in metres. */
class UnitPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("units", Context.MODE_PRIVATE)

    var lengthUnit: LengthUnit
        get() = prefs.getString("length", null)?.let { runCatching { LengthUnit.valueOf(it) }.getOrNull() } ?: LengthUnit.M
        set(v) = prefs.edit { putString("length", v.name) }

    var areaUnit: AreaUnit
        get() = prefs.getString("area", null)?.let { runCatching { AreaUnit.valueOf(it) }.getOrNull() } ?: AreaUnit.M2
        set(v) = prefs.edit { putString("area", v.name) }

    /** "ar", "en", or null to follow the phone. */
    var language: String?
        get() = prefs.getString("language", null)
        set(v) = prefs.edit { putString("language", v) }

    /** Written after prices; null until the user picks one. */
    var currency: String?
        get() = prefs.getString("currency", null)
        set(v) = prefs.edit { putString("currency", v) }

    var tipsSeen: Boolean
        get() = prefs.getBoolean("tips_seen", false)
        set(v) = prefs.edit { putBoolean("tips_seen", v) }

    /** On-screen ruler correction from the card calibration; 1.0 = trust the phone's dpi. */
    var rulerCalibration: Double
        get() = prefs.getFloat("ruler_calibration", 1f).toDouble()
        set(v) = prefs.edit { putFloat("ruler_calibration", v.toFloat()) }
}

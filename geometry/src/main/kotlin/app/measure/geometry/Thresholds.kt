package app.measure.geometry

/** Tuning constants (metres / degrees). Adjust after device testing. */
object Thresholds {
    /** Distance moved from the start point before a side's direction locks. */
    const val LOCK_DISTANCE_M = 0.20
    /** A wall line within this angle of vertical/horizontal snaps to it. */
    const val AXIS_SNAP_DEG = 5.0
    /** The live point snaps to a detected corner within this distance. */
    const val CORNER_SNAP_M = 0.08
    /** In a room, the live point snaps back to the first corner within this distance. */
    const val CLOSE_SNAP_M = 0.10
    /** Low-pass factor for the displayed length (higher = more responsive). */
    const val SMOOTH_ALPHA = 0.25
    /** Shorter sides are rejected. */
    const val MIN_SEGMENT_M = 0.01
    /** How far past a detected wall's edge a corner may lie. */
    const val CORNER_EXTENT_MARGIN_M = 0.30
}

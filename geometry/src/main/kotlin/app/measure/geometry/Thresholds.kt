package app.measure.geometry

/** Tuning constants (metres / degrees). Adjust after device testing. */
object Thresholds {
    /** Aim points within this distance of each other count as "holding still" and are averaged. */
    const val STEADY_RADIUS_M = 0.05
    /** How many recent aim points are averaged when a point is placed (about 1/3 s at 30 fps). */
    const val STEADY_FRAMES = 10
    /** A first point without a detected surface must wait this many frames (about 2 s at 30 fps)... */
    const val ROUGH_WAIT_FRAMES = 60
    /** ...and its recent aim points must agree this closely, or its depth is still a guess. */
    const val ROUGH_SPREAD_M = 0.02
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

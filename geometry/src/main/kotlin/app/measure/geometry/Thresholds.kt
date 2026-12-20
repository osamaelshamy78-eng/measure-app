package app.measure.geometry

/** Tuning constants (metres / degrees). Adjust after device testing. */
object Thresholds {
    /** Aim points within this distance of each other count as "holding still" and are averaged. */
    const val STEADY_RADIUS_M = 0.05
    /** How many recent aim points are averaged when a point is placed (about 1/3 s at 30 fps). */
    const val STEADY_FRAMES = 10
    /** ...or within this share of the distance to it: far away, the same hand shake covers more. */
    const val STEADY_RADIUS_RATIO = 0.03
    /** The aim is kept this many frames when the surface under the crosshair flickers out. */
    const val HOLD_FRAMES = 15
    /** An aim this close to the surface already being measured counts as on it. */
    const val SAME_SURFACE_M = 0.10
    /** The same, as a share of the distance to the aim (depth gets noisier with distance). */
    const val SAME_SURFACE_RATIO = 0.06
    /** An estimated point is corrected along its line of sight by at most this share of its distance. */
    const val REFINE_MAX_RATIO = 0.5
    /** Nothing is measured further from the camera than this: errors grow too fast with distance. */
    const val MAX_RANGE_M = 8.0
    /** A single estimated reading is trusted only up to here. */
    const val MAX_ESTIMATE_RANGE_M = 5.0
    /** A hand-held phone is between these heights above the floor or table it looks down on. */
    const val MIN_CAMERA_HEIGHT_M = 0.20
    const val MAX_CAMERA_HEIGHT_M = 2.20
    /** A level surface needs this many feature points, within a band this thick, to be believed. */
    const val LEVEL_MIN_POINTS = 8
    const val LEVEL_BAND_M = 0.05
    /** ...and they must be at least this share of the points seen around the crosshair. */
    const val LEVEL_MIN_SHARE = 0.35
    /** Aiming this close (as a share of the distance) to straight above a point measures upright from it. */
    const val UPRIGHT_RATIO = 0.035
    /** On a wall, where going up is one of only two choices, the aim may be looser. */
    const val WALL_UPRIGHT_RATIO = 0.12
    /** Below this an upright aim is taken for a wobble around the point itself. */
    const val MIN_UPRIGHT_M = 0.20
    /** A slanted surface needs this many feature points on it, and this share of those in view. */
    const val PLANE_MIN_POINTS = 12
    const val PLANE_MIN_SHARE = 0.45
    /** Corrections smaller than this are not worth a visible jump. */
    const val REFINE_MIN_M = 0.01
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

package app.measure.data

/** Stores side lengths as a plain "[1.0,2.5]" string. */
object SegmentsCodec {
    fun encode(segments: List<Double>): String = segments.joinToString(",", "[", "]")

    fun decode(json: String): List<Double> {
        val body = json.trim().removePrefix("[").removeSuffix("]").trim()
        if (body.isEmpty()) return emptyList()
        return body.split(",").map { it.trim().toDouble() }
    }
}

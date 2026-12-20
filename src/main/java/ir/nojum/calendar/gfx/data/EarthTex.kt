package ir.nojum.calendar.gfx.data

/** Earth day texture choice: with Persian country names (default) or plain. */
object EarthTex {
    @Volatile @JvmStatic var labels = true
    val day: String get() = if (labels) "tex/earth_labels.webp" else "tex/earth_day.webp"
}

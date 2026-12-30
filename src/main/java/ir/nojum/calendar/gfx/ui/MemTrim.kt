package ir.nojum.calendar.gfx.ui

/**
 * review M7: one place that releases the big process-wide caches when the system asks for memory.
 * The host calls [trim] from `ComponentCallbacks2.onTrimMemory(level)` (and `trim(80)` from `onLowMemory`).
 * Levels are the framework's TRIM_MEMORY_* values; pure Kotlin so the JVM harness can call it too.
 *
 *  - ≥ RUNNING_LOW (10) or ≥ UI_HIDDEN (20): decoded globe / Moon textures (TexPix, up to 40 MB) and the GL scenes'
 *    decoded-bitmap cache (up to 64 MB) are dropped — both are rebuilt on demand off the UI thread.
 *  - every level ≥ RUNNING_MODERATE (5): registered trimmers run with the level and decide for themselves (feature pages
 *    register theirs, e.g. the decoded Quran translations; the host may register its own bitmap caches).
 */
object MemTrim {
    const val RUNNING_MODERATE = 5; const val RUNNING_LOW = 10; const val RUNNING_CRITICAL = 15
    const val UI_HIDDEN = 20; const val BACKGROUND = 40; const val MODERATE = 60; const val COMPLETE = 80

    private val trimmers = java.util.concurrent.ConcurrentHashMap<String, (Int) -> Unit>()
    /** Registers (or replaces) a named trimmer; it is called with the trim level. Keep it cheap and thread-safe. */
    @JvmStatic fun register(name: String, trimmer: (Int) -> Unit) { trimmers[name] = trimmer }
    @JvmStatic fun unregister(name: String) { trimmers.remove(name) }

    /** Level of the last trim (diagnostics). */
    @Volatile @JvmStatic var lastLevel = 0; private set

    @JvmStatic fun trim(level: Int) {
        lastLevel = level
        if (level < RUNNING_MODERATE) return
        if (level >= RUNNING_LOW) {
            try { TexPix.trim() } catch (_: Throwable) {}
            try { ir.nojum.calendar.gfx.gl.Textures.trimDecoded() } catch (_: Throwable) {}   // android-only class: absent in the JVM harness
        }
        if (level >= UI_HIDDEN) Ui.cacheGen++   // cached card layers are re-rendered on the next visible frame (host clears its layer store)
        for ((_, t) in trimmers) try { t(level) } catch (_: Throwable) {}
    }
}

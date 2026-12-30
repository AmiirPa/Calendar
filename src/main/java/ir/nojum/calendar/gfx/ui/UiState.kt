package ir.nojum.calendar.gfx.ui

/**
 * review M10: what the user was looking at survives an activity recreation (system font / language change) and a process death:
 * the selected tab, the stack of open feature pages (by id, bottom → top) and the scroll position of the top surface.
 * The host calls [save] from `onSaveInstanceState` and [restore] from `onCreate` AFTER its [NojumApp] is constructed (and before or
 * after its first layout — both work). Pages built by the shell itself (day details, reminders) are not restorable and are skipped.
 * Android only (Bundle); the pure UI side is [NojumApp.stateSnapshot] / [NojumApp.restoreState].
 */
object UiState {
    private const val K_TAB = "nj.ui.tab"
    private const val K_PAGES = "nj.ui.pages"
    private const val K_POS = "nj.ui.pos"

    @JvmStatic fun save(out: android.os.Bundle) {
        val a = Ui.app ?: return
        val (tab, ids, pos) = try { a.stateSnapshot() } catch (_: Throwable) { return }
        out.putInt(K_TAB, tab); out.putStringArrayList(K_PAGES, ArrayList(ids)); out.putFloat(K_POS, pos)
    }

    @JvmStatic fun restore(state: android.os.Bundle?) {
        if (state == null || !state.containsKey(K_TAB)) return
        val a = Ui.app ?: return
        try { a.restoreState(state.getInt(K_TAB, 0), state.getStringArrayList(K_PAGES) ?: emptyList<String>(), state.getFloat(K_POS, 0f)) } catch (_: Throwable) {}
    }
}

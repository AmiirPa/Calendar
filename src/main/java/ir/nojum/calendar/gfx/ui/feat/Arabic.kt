package ir.nojum.calendar.gfx.ui.feat

import ir.nojum.calendar.gfx.ui.*

/**
 * Arabic paragraph with coloured diacritics (Mafatih, Islamic pages). Kept from the former Quran page (13.2.1: the Quran feature
 * was removed at the user's request): ONE shaped paragraph (G2.textBlock → StaticLayout on Android), harakat coloured with spans
 * inside the same run, line height 2.1× for stacked marks.
 */
class TashkeelLabel(val text: String, val size: Float, val color: Int, val harakat: Int, val font: Int, val lh: Float = 2.1f) : Node() {
    override fun measure(width: Float): Float { w = width; h = Measure.g?.textBlock(text, 0f, 0f, width, size, color, harakat, font, lh, 1, false) ?: (size * lh * 3); return h }
    override fun draw(g: G2) { g.textBlock(text, 0f, 0f, w, size, color, harakat, font, lh, 1, true) }
}

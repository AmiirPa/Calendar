package ir.nojum.calendar.app

import android.app.Activity
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import ir.nojum.calendar.gfx.ui.*
import ir.nojum.calendar.gfx.ui.feat.FInput

/**
 * v12.3 (#136, #131): text entry through the phone's own keyboard (default). A native search bar is pinned under the status
 * bar; the canvas UI gets that bar's height as extra top inset and is shrunk above the soft keyboard (IME insets — with
 * targetSdk 35 edge-to-edge, adjustResize alone no longer resizes the window), so the field and the live results stay
 * visible and the results list keeps scrolling. The bar has a switch to the in-app keyboard; the choice is remembered
 * (kv «input.system»).
 */
class ImeBar(private val act: Activity, private val root: FrameLayout, private val host: UiHostView, private val kv: KV) {
    private val d = act.resources.displayMetrics.density
    private val bar = LinearLayout(act)
    private val edit = EditText(act)
    private val toApp = TextView(act)
    private val done = TextView(act)
    private var onChange: ((String) -> Unit)? = null
    private var statusTop = 0
    private var imeBottom = 0
    val visible get() = bar.visibility == View.VISIBLE

    init {
        bar.orientation = LinearLayout.HORIZONTAL; bar.gravity = Gravity.CENTER_VERTICAL; bar.visibility = View.GONE
        bar.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val p = (10 * d).toInt(); bar.setPadding(p, p / 2, p, p / 2)
        edit.isSingleLine = true; edit.imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        edit.textDirection = View.TEXT_DIRECTION_FIRST_STRONG_RTL; edit.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        edit.textSize = 16f; edit.setPadding(p + p / 2, 0, p + p / 2, 0)
        edit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { onChange?.invoke(s?.toString() ?: ""); Ui.frame(); host.invalidate() }
        })
        edit.setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_DONE) { hide(); true } else false }
        for (t in listOf(toApp, done)) { t.textSize = 13.5f; t.gravity = Gravity.CENTER; t.setPadding(p, 0, p, 0) }
        toApp.text = "کیبورد برنامه"; done.text = "تأیید"
        toApp.setOnClickListener { val ch = onChange; val title = edit.hint?.toString() ?: ""; val v = edit.text.toString(); hide(); kv.put("input.system", false)
            val a = host.surface as? NojumApp; if (a != null && ch != null) FInput.edit(a, title, v, FInput.FA, ch) }
        done.setOnClickListener { hide() }
        bar.addView(edit, LinearLayout.LayoutParams(0, (48 * d).toInt(), 1f))
        bar.addView(toApp, LinearLayout.LayoutParams(-2, (40 * d).toInt()).apply { marginStart = (6 * d).toInt() })
        bar.addView(done, LinearLayout.LayoutParams(-2, (40 * d).toInt()).apply { marginStart = (6 * d).toInt() })
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        root.setOnApplyWindowInsetsListener { _, ins -> applyInsets(ins); ins }
    }

    private fun applyInsets(ins: WindowInsets) {
        val ime: Int; val top: Int
        if (Build.VERSION.SDK_INT >= 30) {
            val sb = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            top = sb.top; ime = maxOf(0, ins.getInsets(WindowInsets.Type.ime()).bottom - sb.bottom)
        } else { @Suppress("DEPRECATION") run { top = ins.systemWindowInsetTop; ime = maxOf(0, ins.systemWindowInsetBottom - ins.stableInsetBottom) } }
        statusTop = top
        (bar.layoutParams as FrameLayout.LayoutParams).let { if (it.topMargin != top) { it.topMargin = top; bar.layoutParams = it } }
        if (ime != imeBottom) { imeBottom = ime
            val lp = host.layoutParams as FrameLayout.LayoutParams; lp.bottomMargin = ime; host.layoutParams = lp }
    }

    private fun style() {
        val light = Theme.isLight
        val bg = GradientDrawable(); bg.setColor(if (light) 0xF7FFFFFF.toInt() else 0xF21A1C2D.toInt()); bar.background = bg
        val f = GradientDrawable(); f.cornerRadius = 16 * d; f.setColor(if (light) 0xFFF1F0FA.toInt() else 0xFF24273B.toInt()); f.setStroke((1.2f * d).toInt(), Theme.accent)
        edit.background = f; edit.setTextColor(Theme.TEXT); edit.setHintTextColor(Theme.TEXT3)
        try { edit.typeface = NFont.faces(act, 0).first } catch (_: Throwable) {}
        for ((t, filled) in listOf(toApp to false, done to true)) { val b = GradientDrawable(); b.cornerRadius = 20 * d
            if (filled) { b.setColor(Theme.accent); t.setTextColor(Theme.ON_ACCENT) } else { b.setColor(if (light) 0xFFF1F0FA.toInt() else 0xFF24273B.toInt()); t.setTextColor(Theme.accent) }
            t.background = b; try { t.typeface = NFont.faces(act, 0).second } catch (_: Throwable) {} }
    }

    fun show(title: String, initial: String, mode: Int, cb: (String) -> Unit) {
        onChange = null; style()
        edit.hint = title; edit.setText(initial); edit.setSelection(initial.length)
        edit.inputType = if (mode == FInput.NUM) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        onChange = cb
        bar.visibility = View.VISIBLE
        bar.measure(View.MeasureSpec.makeMeasureSpec(root.width.coerceAtLeast(1), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        host.extraTop = bar.measuredHeight / d; host.relayout()
        edit.requestFocus()
        edit.post { (act.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT) }
    }

    fun hide() {
        if (!visible) return
        (act.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(edit.windowToken, 0)
        edit.clearFocus(); bar.visibility = View.GONE; onChange = null
        host.extraTop = 0f; host.relayout(); host.requestFocus()
    }

    companion object {
        /** Wires [FInput.system]: the phone keyboard is used unless the user switched to the in-app keyboard. */
        fun install(act: Activity, root: FrameLayout, host: UiHostView, kv: KV): ImeBar {
            val b = ImeBar(act, root, host, kv)
            FInput.system = { _, title, initial, mode, cb -> if (kv.bool("input.system", true)) { b.show(title, initial, mode, cb); true } else false }
            return b
        }
    }
}

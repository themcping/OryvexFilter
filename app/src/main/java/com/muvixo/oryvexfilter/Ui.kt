package com.muvixo.oryvexfilter

import android.app.Dialog
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView

/** Floating Neo-Glassmorphic dark modals, pickers, and input sheets for Oryvex Filter. */
object Ui {

    class SheetHandle(
        val dialog: Dialog,
        private val backdrop: View,
        private val panel: View,
        private val dpUnit: Float
    ) {
        private var closing = false

        fun dismiss(after: (() -> Unit)? = null) {
            if (closing) return
            closing = true
            Anim.sheetDismiss(backdrop, panel, dpUnit) {
                try {
                    if (dialog.isShowing) dialog.dismiss()
                } catch (_: Exception) {
                }
                after?.invoke()
            }
        }
    }

    fun sheet(
        a: MainActivity,
        title: String,
        subtitle: String?,
        builder: (LinearLayout, SheetHandle) -> Unit
    ): SheetHandle {
        val d = Dialog(a, android.R.style.Theme_Translucent_NoTitleBar)
        d.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            @Suppress("DEPRECATION")
            statusBarColor = 0x00000000
            @Suppress("DEPRECATION")
            navigationBarColor = 0xff050811.toInt()
        }

        val dpUnit = a.resources.displayMetrics.density
        val backdrop = FrameLayout(a).apply {
            setBackgroundColor(0xD802050E.toInt())
        }

        // Modern floating glass card sheet (detached with rounded all-4 corners)
        val panel = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(a.dp(20), a.dp(12), a.dp(20), a.dp(22))
            isClickable = true
            elevation = a.dp(24).toFloat()
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xff131f3a.toInt(), 0xff0b1326.toInt())
            ).apply {
                cornerRadius = a.dp(28).toFloat()
                setStroke(maxOf(1, a.dp(1)), 0x4438bdf8)
            }
        }

        val sheetHandle = SheetHandle(d, backdrop, panel, dpUnit)
        backdrop.setOnClickListener { sheetHandle.dismiss() }
        d.setOnCancelListener { sheetHandle.dismiss() }

        // Luminous drag handle pill
        val handlePill = View(a).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0x5522d3ee, 0x55818cf8)
            ).apply { cornerRadius = a.dp(4).toFloat() }
        }
        val hlp = LinearLayout.LayoutParams(a.dp(44), a.dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = a.dp(14)
        }
        panel.addView(handlePill, hlp)

        // Header row
        val head = a.box(panel, true, 0, 0)
        val titles = a.box(head, false, 0, 0)
        a.weighted(titles)
        a.txt(titles, title, 18, MainActivity.INK, true)
        if (!subtitle.isNullOrEmpty()) a.txt(titles, subtitle, 12, MainActivity.BLUE, false)

        val close = a.txt(head, "×", 19, MainActivity.DIM, true)
        a.fixed(close)
        close.gravity = Gravity.CENTER
        close.minWidth = a.dp(34)
        close.minHeight = a.dp(34)
        close.background = a.shape(0xff1a2947.toInt(), 17).apply {
            setStroke(maxOf(1, a.dp(1)), 0x2694a3b8)
        }
        a.tap(close) { sheetHandle.dismiss() }

        val div = View(a).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0x0022d3ee, 0x4422d3ee, 0x00818cf8)
            )
        }
        val dlp = LinearLayout.LayoutParams(-1, maxOf(1, a.dp(1))).apply {
            topMargin = a.dp(10)
            bottomMargin = a.dp(12)
        }
        panel.addView(div, dlp)

        val sv = ScrollView(a).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        val content = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        sv.addView(content)
        panel.addView(sv, LinearLayout.LayoutParams(-1, -2))

        builder(content, sheetHandle)

        val plp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        ).apply {
            setMargins(a.dp(10), a.dp(24), a.dp(10), a.dp(14))
        }
        backdrop.addView(panel, plp)

        d.setContentView(backdrop)
        d.setCanceledOnTouchOutside(true)
        d.show()

        Anim.sheetEnter(backdrop, panel, dpUnit)
        return sheetHandle
    }

    fun confirm(
        a: MainActivity,
        title: String,
        message: String,
        positiveLabel: String,
        destructive: Boolean,
        onPositive: () -> Unit,
        neutralLabel: String? = null,
        onNeutral: (() -> Unit)? = null
    ) {
        sheet(a, title, null) { body, handle ->
            a.txt(body, message, 14, MainActivity.DIM, false)
            if (neutralLabel != null && onNeutral != null) {
                a.btn(body, neutralLabel, MainActivity.SUB) {
                    handle.dismiss { onNeutral() }
                }
            }
            val row = a.box(body, true, 0, 0)
            (row.layoutParams as LinearLayout.LayoutParams).topMargin = a.dp(14)
            a.btn(row, "Cancel", MainActivity.SUB) { handle.dismiss() }
            val ok = a.btn(
                row,
                positiveLabel,
                if (destructive) 0xff4c1d2e.toInt() else MainActivity.MINT
            ) {
                handle.dismiss { onPositive() }
            }
            if (destructive) ok.setTextColor(MainActivity.ROSE)
        }
    }

    fun menu(
        a: MainActivity,
        title: String,
        subtitle: String?,
        labels: Array<String>,
        descs: Array<String>?,
        onPick: (Int) -> Unit
    ) {
        sheet(a, title, subtitle) { body, handle ->
            for (i in labels.indices) {
                val item = a.box(body, true, 0xff14213d.toInt(), 14)
                item.background = a.shape(0xff14213d.toInt(), 16).apply {
                    setStroke(maxOf(1, a.dp(1)), 0x3338bdf8)
                }
                (item.layoutParams as LinearLayout.LayoutParams).topMargin = a.dp(8)

                val col = a.box(item, false, 0, 0)
                a.weighted(col)
                a.txt(col, labels[i], 15, MainActivity.INK, true)
                if (descs != null && i < descs.size) {
                    a.txt(col, descs[i], 12, MainActivity.DIM, false)
                }
                val chev = a.txt(item, "›", 20, MainActivity.MINT, true)
                a.fixed(chev)
                a.tap(item) { handle.dismiss { onPick(i) } }
            }
        }
    }

    fun picker(
        a: MainActivity,
        title: String,
        labels: Array<String>,
        selected: Int,
        onPick: (Int) -> Unit
    ) {
        sheet(a, title, "Choose an option") { body, handle ->
            for (i in labels.indices) {
                val active = i == selected
                val row = a.box(
                    body,
                    true,
                    if (active) 0xff112b42.toInt() else 0xff131e36.toInt(),
                    14
                )
                row.background = a.shape(
                    if (active) 0xff112b42.toInt() else 0xff131e36.toInt(),
                    16
                ).apply {
                    setStroke(maxOf(1, a.dp(1)), if (active) MainActivity.MINT else 0x2694a3b8)
                }
                (row.layoutParams as LinearLayout.LayoutParams).topMargin = a.dp(8)

                a.weighted(a.txt(row, labels[i], 14, if (active) MainActivity.MINT else MainActivity.INK, active))
                val dot = a.txt(row, if (active) "●" else "○", 15, if (active) MainActivity.MINT else MainActivity.DIM, true)
                a.fixed(dot)
                a.tap(row) { handle.dismiss { onPick(i) } }
            }
        }
    }

    fun input(
        a: MainActivity,
        title: String,
        hintText: String,
        initial: String?,
        saveLabel: String,
        onSave: (String) -> Unit
    ) {
        sheet(a, title, null) { body, handle ->
            val et = EditText(a).apply {
                setText(initial ?: "")
                hint = hintText
                setHintTextColor(MainActivity.DIM)
                setTextColor(MainActivity.INK)
                textSize = 15f
                isSingleLine = true
                typeface = a.regular
                setPadding(a.dp(16), a.dp(14), a.dp(16), a.dp(14))
                background = a.shape(0xff070d1c.toInt(), 16).apply {
                    setStroke(maxOf(1, a.dp(1)), MainActivity.MINT)
                }
            }
            val lp = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = a.dp(6)
                bottomMargin = a.dp(14)
            }
            body.addView(et, lp)

            val row = a.box(body, true, 0, 0)
            a.btn(row, "Cancel", MainActivity.SUB) { handle.dismiss() }
            a.btn(row, saveLabel, MainActivity.MINT) {
                val text = et.text.toString().trim()
                handle.dismiss { onSave(text) }
            }
        }
    }
}

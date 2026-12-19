package uz.m1.v5.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/** v5 dizayn tizimi: bitta joyda ranglar, o'lchamlar va tayyor elementlar. */
object Palette {
    val bg = Color.parseColor("#0B0F17")
    val surface = Color.parseColor("#151B26")
    val surfaceHi = Color.parseColor("#1E2633")
    val line = Color.parseColor("#2A3443")
    val text = Color.parseColor("#EEF2F8")
    val textDim = Color.parseColor("#93A0B4")
    val accent = Color.parseColor("#4DA3FF")
    val good = Color.parseColor("#3DDC97")
    val warn = Color.parseColor("#FFC24B")
    val bad = Color.parseColor("#FF5D6C")
    val hand = Color.parseColor("#4DA3FF")
    val face = Color.parseColor("#FFB86B")
    val body = Color.parseColor("#B78CFF")
}

fun Context.dp(v: Float) = v * resources.displayMetrics.density
fun Context.dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
fun View.dp(v: Int) = context.dp(v)

fun rounded(color: Int, radiusPx: Float, stroke: Int = 0, strokeColor: Int = 0) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = radiusPx
    if (stroke > 0) setStroke(stroke, strokeColor)
}

/** Bosilganda to'lqin beradigan fon. */
fun pressable(color: Int, radiusPx: Float, stroke: Int = 0, strokeColor: Int = 0) =
    RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), rounded(color, radiusPx, stroke, strokeColor), rounded(Color.WHITE, radiusPx))

object Ui {
    fun title(ctx: Context, s: String) = TextView(ctx).apply {
        text = s; setTextColor(Palette.text); textSize = 26f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    fun subtitle(ctx: Context, s: String) = TextView(ctx).apply {
        text = s; setTextColor(Palette.textDim); textSize = 14f
    }

    fun label(ctx: Context, s: String, size: Float = 15f, color: Int = Palette.text, bold: Boolean = false) = TextView(ctx).apply {
        text = s; setTextColor(color); textSize = size
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    /** Asosiy tugma: katta (kamida 56 dp), qo'l kursori bilan ham oson bosiladi. */
    fun button(ctx: Context, s: String, primary: Boolean = true, onClick: () -> Unit) = TextView(ctx).apply {
        text = s; textSize = 16f; gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (primary) Color.WHITE else Palette.text)
        minHeight = ctx.dp(56); setPadding(ctx.dp(20), 0, ctx.dp(20), 0)
        background = pressable(if (primary) Palette.accent else Palette.surfaceHi, ctx.dp(16f))
        isClickable = true; isFocusable = true
        setOnClickListener { onClick() }
    }

    /** Kichik "chip" tugma: holatni yoqish/o'chirish uchun. */
    fun chip(ctx: Context, s: String, on: Boolean, color: Int = Palette.accent, onToggle: (Boolean) -> Unit): TextView {
        var state = on
        val v = TextView(ctx)
        fun paint() {
            v.background = pressable(if (state) color else Palette.surfaceHi, ctx.dp(20f), ctx.dp(1), if (state) color else Palette.line)
            v.setTextColor(if (state) Color.WHITE else Palette.textDim)
        }
        v.text = s; v.textSize = 14f; v.gravity = Gravity.CENTER
        v.minHeight = ctx.dp(44); v.setPadding(ctx.dp(16), 0, ctx.dp(16), 0)
        v.isClickable = true
        v.setOnClickListener { state = !state; paint(); onToggle(state) }
        paint()
        return v
    }

    /** Bosh menyudagi bo'lim kartasi. */
    fun card(ctx: Context, title: String, body: String, badge: String?, enabled: Boolean, onClick: () -> Unit) =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ctx.dp(18), ctx.dp(16), ctx.dp(18), ctx.dp(16))
            background = if (enabled) pressable(Palette.surface, ctx.dp(20f), ctx.dp(1), Palette.line)
            else rounded(Palette.surface, ctx.dp(20f))
            alpha = if (enabled) 1f else 0.55f
            val head = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(label(ctx, title, 18f, bold = true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                if (badge != null) addView(TextView(ctx).apply {
                    text = badge; textSize = 12f; setTextColor(if (enabled) Palette.good else Palette.textDim)
                    setPadding(ctx.dp(10), ctx.dp(4), ctx.dp(10), ctx.dp(4))
                    background = rounded(Palette.surfaceHi, ctx.dp(12f))
                })
            }
            addView(head)
            addView(label(ctx, body, 14f, Palette.textDim).apply { setPadding(0, ctx.dp(6), 0, 0) })
            if (enabled) { isClickable = true; setOnClickListener { onClick() } }
        }

    fun vspace(ctx: Context, dp: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(1, ctx.dp(dp)) }
}

fun LinearLayout.addFull(v: View, topMarginDp: Int = 0) {
    addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        topMargin = context.dp(topMarginDp)
    })
}

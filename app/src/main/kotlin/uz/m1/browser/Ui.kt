package uz.m1.browser

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

object Palette {
    val bg = Color.parseColor("#0E1116")
    val surface = Color.parseColor("#1A2029")
    val raised = Color.parseColor("#252D38")
    val text = Color.parseColor("#E8EDF2")
    val muted = Color.parseColor("#9AA7B5")
    val amber = Color.parseColor("#FFB454")
    val blue = Color.parseColor("#6FB7FF")
    val red = Color.parseColor("#FF6B5E")
    val private = Color.parseColor("#2A2036")
}

const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun rounded(color: Int, radiusPx: Int): GradientDrawable =
    GradientDrawable().apply { setColor(color); cornerRadius = radiusPx.toFloat() }

fun Context.ripple(content: Drawable?, radiusDp: Int): Drawable =
    RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, rounded(Color.WHITE, dp(radiusDp)))

fun Context.iconButton(icon: Int, label: String, onClick: () -> Unit): ImageButton =
    ImageButton(this).apply {
        setImageResource(icon)
        contentDescription = label
        tooltipText = label
        scaleType = ImageView.ScaleType.CENTER
        background = ripple(null, 24)
        imageTintList = ColorStateList.valueOf(Palette.text)
        setOnClickListener { onClick() }
    }

fun Context.label(value: String, sizeSp: Float = 15f, color: Int = Palette.text): TextView =
    TextView(this).apply { text = value; textSize = sizeSp; setTextColor(color) }

/** Ikki qatorli, 56 dp balandlikdagi ro'yxat elementi; [action] — o'ngdagi tugma. */
fun Context.row(
    title: String, subtitle: String?, onClick: () -> Unit,
    action: Triple<Int, String, () -> Unit>? = null,
): View = LinearLayout(this).apply {
    gravity = Gravity.CENTER_VERTICAL
    minimumHeight = dp(56)
    setPadding(dp(16), dp(6), dp(4), dp(6))
    background = ripple(null, 12)
    setOnClickListener { onClick() }
    addView(LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(label(title).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        if (!subtitle.isNullOrEmpty()) addView(label(subtitle, 13f, Palette.muted).apply {
            maxLines = 1; ellipsize = TextUtils.TruncateAt.MIDDLE
        })
    }, LinearLayout.LayoutParams(0, WRAP, 1f))
    if (action != null) addView(
        iconButton(action.first, action.second, action.third),
        LinearLayout.LayoutParams(dp(48), dp(48)),
    )
}

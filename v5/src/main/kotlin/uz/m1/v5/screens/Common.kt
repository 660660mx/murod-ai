package uz.m1.v5.screens

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.pressable

/** Bo'lim sarlavhasi: katta "orqaga" tugmasi (qo'l bilan ham oson bosiladi) va nom. */
fun header(host: MainActivity, title: String, extra: View? = null): LinearLayout = LinearLayout(host).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8))
    addView(TextView(host).apply {
        text = "‹  Orqaga"; textSize = 16f; setTextColor(Palette.text); gravity = Gravity.CENTER
        minHeight = host.dp(48); setPadding(host.dp(14), 0, host.dp(16), 0)
        background = pressable(0xCC1E2633.toInt(), host.dp(24f))
        isClickable = true
        setOnClickListener { host.back() }
    })
    addView(Ui.label(host, title, 18f, bold = true).apply {
        setPadding(host.dp(14), 0, 0, 0)
        setShadowLayer(6f, 0f, 1f, 0xAA000000.toInt())
    }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    if (extra != null) addView(extra)
}

/** Kamera ruxsati yo'q bo'lsa ko'rsatiladigan tushuntirish (ilova baribir ishlaydi). */
fun cameraNeeded(host: MainActivity, why: String): View = LinearLayout(host).apply {
    orientation = LinearLayout.VERTICAL
    gravity = Gravity.CENTER
    setPadding(host.dp(28), host.dp(28), host.dp(28), host.dp(28))
    addView(Ui.label(host, "Kamera kerak", 20f, bold = true).apply { gravity = Gravity.CENTER })
    addView(Ui.label(host, why, 15f, Palette.textDim).apply {
        gravity = Gravity.CENTER; setPadding(0, host.dp(8), 0, host.dp(20))
    })
    addView(Ui.button(host, "Ruxsat berish") { host.requestCamera() })
    addView(Ui.label(host, "Kadrlar faqat telefonda ishlanadi: saqlanmaydi va hech qayerga yuborilmaydi.", 12f, Palette.textDim).apply {
        gravity = Gravity.CENTER; setPadding(0, host.dp(16), 0, 0)
    })
}

fun Context.vertical(block: LinearLayout.() -> Unit) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    block()
}

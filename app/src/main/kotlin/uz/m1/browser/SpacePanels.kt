package uz.m1.browser

import android.content.Intent
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import uz.m1.core.*

// Fazoviy rejim varaqlari. Ular alohida oyna (Dialog) emas, shuning uchun qo'l bilan ham bosiladi.

internal class SheetBuilder(val s: SpaceScreen, val box: LinearLayout) {
    private val c = s.act
    private fun add(v: View, h: Int = WRAP, top: Int = 0) = box.addView(v, LinearLayout.LayoutParams(MATCH, h).apply { topMargin = c.dp(top) })

    fun text(t: String, size: Float = 14f, color: Int = Palette.muted): TextView =
        c.label(t, size, color).apply { setPadding(c.dp(16), c.dp(4), c.dp(16), c.dp(8)); setLineSpacing(0f, 1.2f) }.also { add(it) }
    fun heading(t: String) = add(c.label(t, 14f, Palette.amber).apply { setPadding(c.dp(16), c.dp(14), c.dp(16), c.dp(2)) })
    fun row(title: String, sub: String? = null, action: Triple<Int, String, () -> Unit>? = null, click: () -> Unit) = add(c.row(title, sub, click, action))
    fun choice(title: String, sub: String?, on: Boolean, click: () -> Unit) = add(c.row((if (on) "●  " else "○  ") + title, sub, click))

    fun switch(title: String, value: Boolean, change: (Boolean) -> Unit) = add(Switch(c).apply {
        text = title; textSize = 15f; setTextColor(Palette.text); minimumHeight = c.dp(52); isChecked = value
        setPadding(c.dp(16), 0, c.dp(16), 0)
        setOnCheckedChangeListener { _: CompoundButton, v: Boolean -> change(v) }
    })

    fun slider(title: String, lo: Float, hi: Float, value: Float, show: (Float) -> String, change: (Float) -> Unit) {
        val t = c.label("$title: ${show(value)}", 15f).apply { setPadding(c.dp(16), c.dp(8), c.dp(16), 0) }
        add(t)
        add(SeekBar(c).apply {
            max = 100; progress = ((value - lo) / (hi - lo) * 100).toInt(); contentDescription = title
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar, p: Int, user: Boolean) { val v = lo + (hi - lo) * p / 100; t.text = "$title: ${show(v)}"; if (user) change(v) }
                override fun onStartTrackingTouch(b: SeekBar) = Unit
                override fun onStopTrackingTouch(b: SeekBar) = Unit
            })
        }, c.dp(44))
    }

    fun button(title: String, click: () -> Unit) = Button(c).apply { text = title; isAllCaps = false; setOnClickListener { click() } }.also { box.addView(it, LinearLayout.LayoutParams(MATCH, c.dp(52)).apply { setMargins(c.dp(12), c.dp(6), c.dp(12), 0) }) }
    fun buttons(vararg b: Pair<String, () -> Unit>) = add(LinearLayout(c).apply {
        for ((t, f) in b) addView(Button(c).apply { text = t; isAllCaps = false; setOnClickListener { f() } }, LinearLayout.LayoutParams(0, c.dp(52), 1f))
    }, WRAP, 4)
    fun input(hint: String): EditText = EditText(c).apply {
        this.hint = hint; textSize = 16f; isSingleLine = true; setTextColor(Palette.text); setHintTextColor(Palette.muted); inputType = InputType.TYPE_CLASS_TEXT
    }.also { box.addView(it, LinearLayout.LayoutParams(MATCH, c.dp(52)).apply { setMargins(c.dp(12), 0, c.dp(12), 0) }) }
    fun progress(): ProgressBar = ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }.also { box.addView(it, LinearLayout.LayoutParams(MATCH, c.dp(10)).apply { setMargins(c.dp(16), c.dp(4), c.dp(16), c.dp(8)) }) }
}

internal fun SpaceScreen.openSheet(title: String, back: (() -> Unit)? = null, tall: Boolean = true, build: SheetBuilder.() -> Unit) {
    onTick = null
    sheet.removeAllViews()
    sheet.addView(LinearLayout(act).apply {
        gravity = Gravity.CENTER_VERTICAL
        if (back != null) addView(act.iconButton(R.drawable.ic_back, "Orqaga") { back() }, LinearLayout.LayoutParams(act.dp(48), act.dp(48)))
        addView(act.label(title, 18f).apply { setPadding(act.dp(if (back == null) 16 else 4), 0, 0, 0) }, LinearLayout.LayoutParams(0, WRAP, 1f))
        addView(act.iconButton(R.drawable.ic_close, "Yopish") { closeSheet() }, LinearLayout.LayoutParams(act.dp(48), act.dp(48)))
    }, LinearLayout.LayoutParams(MATCH, act.dp(52)))
    val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, act.dp(12)) }
    SheetBuilder(this, box).build()
    val limit = (height * if (tall) .58f else .36f).toInt().coerceAtLeast(act.dp(220))
    sheet.addView(object : ScrollView(act) {
        override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST))
    }.apply { addView(box) }, LinearLayout.LayoutParams(MATCH, WRAP))
    sheet.visibility = View.VISIBLE
}

internal fun SpaceScreen.closeSheet() {
    onTick = null; calibrating = null; ui.buttons.clear(); needTilt(false)
    if (studio != null) endStudioScene()
    sheet.visibility = View.GONE
    sheet.removeAllViews()
}

// ---------- Rejim va umumiy menyu ----------

internal fun SpaceScreen.modeSheet(): Unit = openSheet("Fazo rejimi") {
    fun pick(m: SpaceMode, t: String, d: String) = choice(t, d, mode == m) { closeSheet(); setMode(m) }
    pick(SpaceMode.SCREEN, "Ekran", "Oynalar telefon ekrani ichida, hamma telefonda ishlaydi")
    pick(SpaceMode.WORLD, "Xona", "Oynalar xonangizda joyida turadi, orqa kamera kerak")
    pick(SpaceMode.FREE, "Erkin", "Bo‘sh joyni surib, oynalar atrofida aylaning; ikki barmoq bilan yaqinlashing")
    if (dualSupported) switch("Xona rejimida ikki kamera: fon orqadan, qo‘l olddan", dual) { dual = it; if (mode == SpaceMode.WORLD) setMode(SpaceMode.WORLD) }
    if (mode != SpaceMode.WORLD) switch("Qo‘lni old kamera ko‘rsin", prefs.frontCamera) { prefs.frontCamera = it; if (cameraOn) cameraStart() }
}

internal fun SpaceScreen.moreSheet(): Unit = openSheet("Yana") {
    row("Joriy sahifa", "Yangi oyna, xatcho‘p, tarix, yuklamalar") { closeSheet(); host.pageMenu() }
    row("Sahifadagi media", "Video, rasm va 3D modelni alohida oynaga chiqarish") { val w = focused(); val web = w?.tab?.web; if (w == null || web == null) host.say("Avval sayt oching") else Media.scan(web) { f -> if (f.isEmpty()) host.say("Bu sahifada video, katta rasm yoki 3D model topilmadi") else findsSheet(w.tab, f) } }
    row("Ish maydonlari", "Oynalar joylashuvini saqlash va tiklash") { workspaceSheet() }
    row("Masofa", "Qo‘l qanchalik uzoqda turishi") { distanceSheet() }
    row("Qo‘l ko‘rinishi", "Haqiqiy tasvir va 3D model aralashmasi") { handSheet() }
    row("Imo-ishoralar", "Buyruqlar, sezgirlik, o‘z shakllaringiz") { gestureSheet() }
    row("Kalibrovka", "Qo‘lingiz va telefoningizga moslash") { calibrationSheet() }
    row("Sinov studiyasi", "Realizm va aniqlikni o‘lchash") { studioSheet() }
    row("Grafika", "Sifat: ${prefs.tier?.title ?: "avtomatik (${plan.tier.title})"}") { graphicsSheet() }
    row("Oxirgi oyna harakatini bekor qilish") { if (!ui.undo()) host.say("Bekor qiladigan harakat yo‘q") }
}

internal fun SpaceScreen.windowSheet(v: WindowView): Unit = openSheet("Oyna") {
    val w = v.window
    switch("Joyida qulflash", w.locked) { w.locked = it; v.refresh() }
    if (layer.childCount > 1) switch("Guruhga qo‘shish: guruhdagilar birga ko‘chadi", w.group != 0) { w.group = if (it) 1 else 0; v.refresh() }
    slider("Uzoqligi", .30f, 1.5f, -view3.worldToCamera.apply(w.pose.pos).z, { "${(it * 100).toInt()} sm" }) { d ->
        val c = view3.worldToCamera.apply(w.pose.pos); w.pose = w.pose.copy(pos = camera.apply(c * (d / -c.z)))
    }
    slider("Kattaligi", .5f, 2.5f, w.scale, { "${(it * 100).toInt()}%" }) { w.scale = it }
    var turn = 0f
    slider("Burchagi", -70f, 70f, 0f, { "${it.toInt()}°" }) { a -> w.pose = w.pose.copy(rot = (w.pose.rot * Quat.axis(Vec3(0f, 1f, 0f), Math.toRadians((a - turn).toDouble()).toFloat())).normalized()); turn = a }
    row("Qarshimga keltirish") { glide(w, camera * Pose(Vec3(0f, 0f, -.5f))); w.scale = 1f; closeSheet() }
    row("Sahifadagi media") { val web = v.tab.web; if (web == null) host.say("Avval sayt oching") else Media.scan(web) { f -> if (f.isEmpty()) host.say("Media topilmadi") else findsSheet(v.tab, f) } }
}

internal fun SpaceScreen.findsSheet(tab: Tab, list: List<PageFind>): Unit = openSheet("Nima qilamiz?") {
    for (f in list.take(24)) {
        val t = when (f.kind) {
            PageFind.Kind.IMAGE -> "Rasmni alohida oynaga"; PageFind.Kind.VIDEO, PageFind.Kind.LIVE_VIDEO -> "Videoni alohida oynaga"
            PageFind.Kind.MODEL -> "3D modelni ochish"; PageFind.Kind.LINK -> "Havolani yangi oynada ochish"
        }
        row(t, f.label.ifBlank { f.url.take(90) }) { closeSheet(); host.openMedia(f, tab) }
    }
}

// ---------- 3D jismlar ----------

internal fun SpaceScreen.objectsSheet() {
    openSheet("3D jismlar") {
        for (t in objects.things.toList()) row(t.name, if (t.split) "${t.parts.size} qismga ajratilgan" else "Boshqarish uchun bosing") { thingSheet(t) }
        heading("Qo‘shish")
        for (p in Objects.Preset.entries) row(p.title) { if (objects.things.size >= 10) host.say("Eng ko‘pi 10 ta jism") else { objects.add(p, view3); closeSheet() } }
        row("Telefondagi GLB fayl") { closeSheet(); host.pickModel() }
        switch("Tortishish kuchi", prefs.gravity) { prefs.gravity = it; applySettings() }
        if (objects.things.isNotEmpty()) row("Hammasini o‘chirish") { objects.things.toList().forEach(objects::remove); closeSheet() }
    }
}

private fun SpaceScreen.thingSheet(t: Thing): Unit = openSheet(t.name, { objectsSheet() }) {
    row(if (t.inspecting) "Ko‘zdan kechirishni tugatish" else "Ko‘zdan kechirish", "Jism qarshingizda sekin aylanadi") { if (t.inspecting) objects.stopInspect(t) else { if (t.split) objects.join(t, t.bodies.first().pose); t.inspecting = true }; closeSheet() }
    if (t.parts.size > 1) row(if (t.split) "Qismlarni yig‘ish" else "Qismlarga ajratish", "${t.parts.size} qism") { if (t.split) objects.join(t, t.bodies.first().pose) else objects.separate(t); closeSheet() }
    row("Boshlang‘ich joyiga qaytarish") { objects.reset(t, view3); closeSheet() }
    row("O‘chirish") { objects.remove(t); objectsSheet() }
}

// ---------- Ish maydonlari ----------

internal fun SpaceScreen.workspaceSheet() {
    openSheet("Ish maydonlari", { moreSheet() }) {
        val name = input("Nomi, masalan: Ish")
        button("Hozirgi joylashuvni saqlash") {
            val items = layer.windows.filter { !it.tab.private && !it.tab.home && it.tab.media == null && it.tab.url?.startsWith("http") == true }.map { v ->
                Workspace.Item(v.tab.url!!, v.tab.title, camera.inverse() * v.window.pose, v.window.width, v.window.height, v.window.scale, v.window.locked, v.window.group)
            }
            val n = name.text.toString().trim().ifEmpty { "Maydon ${prefs.workspaces.size + 1}" }
            if (items.isEmpty()) host.say("Saqlash uchun ochiq sayt yo‘q") else { prefs.workspaces = prefs.workspaces.filter { it.name != n } + Workspace(n, items); host.say("“$n” saqlandi"); workspaceSheet() }
        }
        text("Maxfiy oynalar saqlanmaydi.")
        for (w in prefs.workspaces) row(w.name, "${w.items.size} oyna", Triple(R.drawable.ic_close, "O‘chirish") { prefs.workspaces = prefs.workspaces.filter { it.name != w.name }; workspaceSheet() }) { restore(w); closeSheet() }
    }
}

private fun SpaceScreen.restore(w: Workspace) {
    for (i in w.items) {
        val tab = host.openTab(i.url)
        val v = windowFor(tab) ?: continue
        v.window.apply { pose = camera * i.pose; width = i.w; height = i.h; scale = i.scale; locked = i.locked; group = i.group }
        v.refresh()
    }
    layer.requestLayout()
}

// ---------- Sozlamalar ----------

internal fun SpaceScreen.distanceSheet() {
    openSheet("Masofa", { moreSheet() }) {
        fun pick(m: DistanceMode, t: String, d: String) = choice(t, d, prefs.distance == m) { prefs.distance = m; applySettings(); distanceSheet() }
        pick(DistanceMode.AUTO, "Avtomatik", "Qo‘lingiz odatda qayerda turishini o‘rganadi")
        pick(DistanceMode.NEAR, "Yaqin", "Taxminan 25 sm")
        pick(DistanceMode.MID, "O‘rta", "Taxminan 40 sm")
        pick(DistanceMode.FAR, "Uzoq", "Taxminan 60 sm")
        pick(DistanceMode.CUSTOM, "O‘zim belgilayman", "${(prefs.customDistance * 100).toInt()} sm")
        if (prefs.distance == DistanceMode.CUSTOM) slider("Masofa", .15f, .9f, prefs.customDistance, { "${(it * 100).toInt()} sm" }) { prefs.customDistance = it; applySettings() }
        heading("Har bir qo‘l uchun tuzatish")
        val show = { v: Float -> "${(v * 100).toInt()} sm" }
        slider("Chap qo‘l", -.15f, .15f, prefs.offsetLeft, show) { prefs.offsetLeft = it; applySettings() }
        slider("O‘ng qo‘l", -.15f, .15f, prefs.offsetRight, show) { prefs.offsetRight = it; applySettings() }
        val now = text("")
        onTick = { now.text = if (placed.isEmpty()) "Qo‘l ko‘rsating: bu yerda masofa chiqadi." else placed.joinToString("\n") { "${if (it.side == Side.LEFT) "Chap" else "O‘ng"}: ${(it.distance * 100).toInt()} sm, " + if (it.source == DepthSource.ARCORE) "ARCore o‘lchovi" else "taxminiy baho" } }
    }
}

internal fun SpaceScreen.handSheet(): Unit = openSheet("Qo‘l ko‘rinishi", { moreSheet() }) {
    val pct = { v: Float -> "${(v * 100).toInt()}%" }
    text("0% — faqat 3D model, 100% — faqat kameradagi haqiqiy qo‘l tasviri. Old kamera kaftingizni ko‘radi, orqa tomonini emas, shuning uchun u yerda kamroq ulush tabiiyroq.")
    slider("Old kamerada haqiqiy tasvir", 0f, 1f, prefs.realFront, pct) { prefs.realFront = it }
    slider("Orqa kamerada haqiqiy tasvir", 0f, 1f, prefs.realRear, pct) { prefs.realRear = it }
    switch("Ikki qo‘lni kuzatish", prefs.twoHands) { prefs.twoHands = it; if (cameraOn) cameraStart() }
    heading("Qo‘l aniqlanadigan hudud")
    val z = prefs.zone
    slider("Chetlardan", 0f, .3f, z.left, pct) { v -> prefs.zone = prefs.zone.copy(left = v, right = 1 - v); applySettings() }
    slider("Tepa va pastdan", 0f, .3f, z.top, pct) { v -> prefs.zone = prefs.zone.copy(top = v, bottom = 1 - v); applySettings() }
}

internal fun SpaceScreen.graphicsSheet() {
    openSheet("Grafika", { moreSheet() }) {
        val top = governor?.ceiling ?: Tier.LITE
        choice("Avtomatik", "Qizish, batareya va FPS ga qarab o‘zi moslaydi", prefs.tier == null) { prefs.tier = null; governor?.let { it.manual = null; apply(it.plan()) }; graphicsSheet() }
        for (t in Tier.entries.filter { it <= top }) choice(t.title, when (t) { Tier.LITE -> "Kontakt soyasi, eng kam quvvat"; Tier.STANDARD -> "Yumshoq soya"; Tier.ADVANCED -> "Batafsil qo‘l, aniq soya"; Tier.ULTRA -> "Eng yuqori sifat" }, prefs.tier == t) { prefs.tier = t; governor?.let { it.manual = t; apply(it.plan()) }; graphicsSheet() }
        switch("Unumdorlik ko‘rsatkichlari", prefs.monitor) { prefs.monitor = it; applySettings() }
        switch("Qo‘l modelini GPU’da ishlatish", prefs.gpu) { prefs.gpu = it; if (cameraOn) cameraStart() }
        text("$gpuName\n90 va 120 FPS faqat ekran qo‘llasa va telefon sovuq bo‘lsa yoqiladi. Ilova GPU yuklanishini foizda ko‘ra olmaydi, shuning uchun kadr vaqti ko‘rsatiladi.")
    }
}

internal fun SpaceScreen.gestureSheet() {
    openSheet("Imo-ishoralar", { moreSheet() }) {
        slider("Sezgirlik", .6f, 1.6f, gestures.profile.sensitivity, { "${(it * 100).toInt()}%" }) { gestures.profile = gestures.profile.copy(sensitivity = it); saveProfile() }
        switch("Bosishni tasdiqlash: barmoq biroz ushlab turilsin", prefs.confirmTouch) { prefs.confirmTouch = it; applySettings() }
        switch("2D rejimda ham imo-ishoralar ishlasin", prefs.gestures2d) { prefs.gestures2d = it }
        heading("Buyruqlar")
        for (g in listOf(Gesture.SWIPE_LEFT, Gesture.SWIPE_RIGHT, Gesture.SWIPE_UP, Gesture.SWIPE_DOWN, Gesture.DOUBLE_PINCH, Gesture.OPEN_PALM, Gesture.FIST)) row(g.title, prefs.command(g.name).title) { commandSheet(g.title, g.name) }
        heading("O‘z shakllaringiz")
        for (t in gestures.templates.toList()) row(t.name, prefs.command("c:${t.name}").title, Triple(R.drawable.ic_close, "O‘chirish") {
            gestures.templates -= t; prefs.templates = gestures.templates; prefs.dropCommand("c:${t.name}"); gestureSheet()
        }) { commandSheet(t.name, "c:${t.name}") }
        row("Yangi shakl yaratish", "Qo‘lingizni ko‘rsatib yozib olasiz") { if (!cameraOn) host.say("Avval qo‘l kuzatuvini yoqing") else recordSheet() }
        row("O‘rganilganlarni tozalash", "Sezgirlik boshlang‘ich holatga qaytadi") { gestures.profile = GestureProfile(); saveProfile(); gestureSheet() }
        text("Chimchilash doim ushlash va bosish, uzoq ushlash — menyu, ko‘rsatkich barmoq — tegish. Ilova xato buyruqni bekor qilganingizni hisobga olib, sezgirlikni o‘zi moslaydi. Filtr to‘xtatgan tasodifiy harakatlar: ${gestures.filtered}.")
    }
}

private fun SpaceScreen.commandSheet(title: String, key: String): Unit = openSheet(title, { gestureSheet() }) {
    for (c in Command.entries) choice(c.title, null, prefs.command(key) == c) { prefs.setCommand(key, c); gestureSheet() }
}

private fun SpaceScreen.recordSheet(): Unit = openSheet("Yangi shakl", { gestureSheet() }, false) {
    val name = input("Nomi, masalan: Ikki barmoq")
    val info = text("Shaklni kameraga ko‘rsatib, 2 soniya qimirlatmay turing.")
    val p = progress()
    val got = ArrayList<List<Float>>()
    onTick = {
        val h = placed.singleOrNull()
        if (h == null) { got.clear(); info.text = if (placed.isEmpty()) "Qo‘l ko‘rinmayapti." else "Faqat bitta qo‘l ko‘rsating." }
        else {
            val f = PoseTemplate.features(h, camera)
            if (got.isNotEmpty() && PoseTemplate("", got.last()).distance(f) > .09f) got.clear()
            got += f; info.text = "Qimirlatmay turing…"
            if (got.size >= 90) {
                onTick = null
                val mean = List(10) { k -> got.map { it[k] }.average().toFloat() }
                val n = name.text.toString().trim().ifEmpty { "Shakl ${gestures.templates.size + 1}" }
                val same = gestures.templates.firstOrNull { it.name != n && it.distance(mean) < PoseTemplate.MATCH }
                if (same != null) { host.say("Bu shakl “${same.name}”ga juda o‘xshash. Boshqasini tanlang."); gestureSheet() }
                else { gestures.templates.removeAll { it.name == n }; gestures.templates += PoseTemplate(n, mean); prefs.templates = gestures.templates; commandSheet(n, "c:$n") }
            }
        }
        p.progress = got.size * 100 / 90
    }
}

// ---------- Kalibrovka ----------

internal fun SpaceScreen.calibrationSheet() {
    if (!cameraOn) { cameraStart() }
    val flow = CalibrationFlow(prefs.calibration.copy(profile = gestures.profile))
    openSheet("Kalibrovka", { closeSheet(); moreSheet() }, false) {
        val title = text("", 18f, Palette.text); val hint = text("", 15f); val p = progress(); val warn = text("", 14f, Palette.amber)
        buttons("O‘tkazib yuborish" to { if (flow.step != CalibrationFlow.Step.DONE) flow.skip() }, "Asl holatga" to { prefs.calibration = Calibration(); gestures.profile = GestureProfile(); applySettings(); host.say("Kalibrovka tozalandi"); closeSheet() })
        needTilt(true)
        calibrating = flow
        onTick = {
            title.text = if (flow.step == CalibrationFlow.Step.DONE) flow.step.title else "${flow.step.ordinal + 1}/5. ${flow.step.title}"
            hint.text = flow.step.hint; p.progress = (flow.progress * 100).toInt(); warn.text = flow.warning.orEmpty()
            if (flow.step == CalibrationFlow.Step.DONE) {
                val r = flow.result
                prefs.calibration = r; prefs.customDistance = r.neutral; gestures.profile = r.profile
                applySettings(); space.reset()
                host.say("Kalibrovka saqlandi"); closeSheet()
            }
        }
    }
}

// ---------- Realism Testing Studio ----------

internal fun SpaceScreen.studioSheet() {
    endStudioScene()
    openSheet("Sinov studiyasi", { moreSheet() }) {
        val r = prefs.studio
        val ok = r.values.count { it.startsWith("+") }
        text("Har sinov ko‘rsatma bo‘yicha o‘tadi, natija o‘sha harakatga nisbatan o‘lchanadi. O‘tgan: $ok / ${StudioTest.entries.size}.")
        button("Hammasini ketma-ket o‘tkazish") { runTest(StudioTest.entries.first(), true) }
        for (t in StudioTest.entries) {
            val v = r[t.name]
            row((if (v == null) "" else if (v.startsWith("+")) "✓ " else if (v.startsWith("-")) "✗ " else "? ") + t.title, v?.drop(1) ?: "Sinalmagan") { runTest(t, false) }
        }
        if (r.isNotEmpty()) {
            row("Natijalarni ulashish") {
                val body = "3D M1 sinov natijalari\n${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}, $gpuName, ${plan.tier.title}\n" +
                    StudioTest.entries.joinToString("\n") { t -> "${t.title}: " + (r[t.name]?.let { (if (it.startsWith("+")) "o‘tdi" else if (it.startsWith("-")) "o‘tmadi" else "aniqlanmadi") + ", " + it.drop(1) } ?: "sinalmagan") }
                act.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body), null))
            }
            row("Natijalarni tozalash") { prefs.studio = emptyMap(); studioSheet() }
        }
    }
}

private fun SpaceScreen.runTest(t: StudioTest, all: Boolean) {
    if (!cameraOn) cameraStart()
    endStudioScene()
    // Sinov uchun kerakli jism yoki tugma ko'z oldiga qo'yiladi.
    when (t) {
        StudioTest.BUTTON -> ui.buttons += SpaceButton(1, camera * Pose(Vec3(0f, .04f, -.46f)), .032f, .032f)
        StudioTest.GRAB, StudioTest.ROTATE, StudioTest.DUAL -> studioThing = objects.add(Objects.Preset.BOX, view3)
        else -> Unit
    }
    val hadGravity = physics.gravity
    if (studioThing != null) { physics.gravity = 0f }
    openSheet(t.title, { studio = null; studioSheet() }, false) {
        val hint = text(t.hint, 16f, Palette.text); val p = progress(); val out = text("", 15f, Palette.amber)
        if (t == StudioTest.SHADOW) buttons("Tabiiy" to { studio?.judge(true) }, "Tabiiy emas" to { studio?.judge(false) })
        studio = StudioRun(t, android.os.SystemClock.uptimeMillis())
        var shown = false
        onTick = {
            studio?.let { s ->
                hint.text = s.prompt; p.progress = (s.progress * 100).toInt()
                val r = s.result
                if (r != null && !shown) {
                    shown = true
                    physics.gravity = hadGravity
                    prefs.studio = prefs.studio + (t.name to (when (r.passed) { true -> "+"; false -> "-"; null -> "?" } + r.value))
                    out.text = (when (r.passed) { true -> "O‘tdi. "; false -> "O‘tmadi. "; null -> "" }) + r.value
                    val next = StudioTest.entries.getOrNull(t.ordinal + 1)
                    buttons("Qayta" to { runTest(t, all) }, (if (all && next != null) "Keyingisi" else "Tayyor") to { if (all && next != null) runTest(next, true) else studioSheet() })
                }
            }
        }
    }
}

internal fun SpaceScreen.endStudioScene() {
    studio = null; ui.buttons.clear()
    studioThing?.let(objects::remove); studioThing = null
    physics.gravity = if (prefs.gravity) -5.5f else 0f
}

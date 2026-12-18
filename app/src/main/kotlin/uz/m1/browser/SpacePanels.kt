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

internal fun SpaceScreen.openSheet(title: String, back: (() -> Unit)? = null, tall: Boolean = true, full: Boolean = false, build: SheetBuilder.() -> Unit) {
    onTick = null; lobby = null; palmMenu.visibility = View.GONE; keyboard.close()
    calibrationDot?.let(chrome::removeView); calibrationDot = null
    sheet.removeAllViews()
    sheet.addView(LinearLayout(act).apply {
        gravity = Gravity.CENTER_VERTICAL
        if (back != null) addView(act.iconButton(R.drawable.ic_back, "Orqaga") { back() }, LinearLayout.LayoutParams(act.dp(48), act.dp(48)))
        addView(act.label(title, 18f).apply { setPadding(act.dp(if (back == null) 16 else 4), 0, 0, 0) }, LinearLayout.LayoutParams(0, WRAP, 1f))
        addView(act.iconButton(R.drawable.ic_close, "Yopish") { closeSheet() }, LinearLayout.LayoutParams(act.dp(48), act.dp(48)))
    }, LinearLayout.LayoutParams(MATCH, act.dp(52)))
    val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, act.dp(12)) }
    SheetBuilder(this, box).build()
    val limit = (height * if (full) (if (width > height) .80f else .74f) else if (tall) .58f else .36f).toInt().coerceAtLeast(act.dp(220))
    sheet.addView(object : ScrollView(act) {
        override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST))
    }.apply { addView(box) }, LinearLayout.LayoutParams(MATCH, WRAP))
    sheet.visibility = View.VISIBLE
}

internal fun SpaceScreen.closeSheet() {
    onTick = null; lobby = null; calibrating = null; ui.buttons.clear(); needTilt(false)
    calibrationDot?.let(chrome::removeView); calibrationDot = null
    if (studio != null) endStudioScene()
    sheet.visibility = View.GONE
    sheet.removeAllViews()
}

// ---------- Rejim va umumiy menyu ----------

internal fun SpaceScreen.modeSheet(): Unit = openSheet("Fazo rejimi") {
    fun pick(m: SpaceMode, t: String, d: String) = choice(t, d, mode == m) { closeSheet(); setMode(m) }
    pick(SpaceMode.SCREEN, "Ekran", "Oynalar virtual xona ichida, hamma telefonda ishlaydi")
    pick(SpaceMode.WORLD, "Xona", "Oynalar xonangizda joyida turadi, orqa kamera kerak")
    row("Dunyo ko‘rinishi: ${uz.m1.core.Reality.styles[prefs.look].name}", "Kamera orqali haqiqiy dunyoni boshqacha ko‘rish") { lookSheet() }
    pick(SpaceMode.FREE, "Erkin", "Bo‘sh joyni surib, oynalar atrofida aylaning; ikki barmoq bilan yaqinlashing")
    if (dualSupported) switch("Xona rejimida ikki kamera: fon orqadan, qo‘l olddan", dual) { dual = it; if (mode == SpaceMode.WORLD) setMode(SpaceMode.WORLD) }
    if (mode != SpaceMode.WORLD) switch("Qo‘lni old kamera ko‘rsin", prefs.frontCamera) { prefs.frontCamera = it; if (cameraOn) cameraStart() }
}

/** AIRTE X: haqiqiy dunyoni kamera orqali boshqacha ko'rish. */
internal fun SpaceScreen.lookSheet(): Unit = openSheet("Dunyo ko‘rinishi") {
    text("Orqa kamera tasviri shu uslubda ko‘rinadi. Tasvir telefondan chiqmaydi va saqlanmaydi.")
    for ((i, st) in uz.m1.core.Reality.styles.withIndex()) choice(st.name, if (looks.full(i)) st.about else "${st.about} (Android 13 dan boshlab)", prefs.look == i) {
        look(i); if (i != 0 && mode != SpaceMode.WORLD) { host.say("Xona rejimi yoqildi: orqa kamera"); setMode(SpaceMode.WORLD) }; lookSheet()
    }
}

/** 3D skaner: ARCore chuqurligi bor telefonlarda buyum yoki xonani aylanib, nuqtalar bulutini olish. */
internal fun SpaceScreen.scanSheet(): Unit = openSheet("3D skaner") {
    text("Buyum atrofida telefonni sekin aylantiring: kamera chuqurligidan rangli 3D nuqtalar buluti yig‘iladi. Tasvir telefondan chiqmaydi.")
    text("Hozir: ${scan.count} nuqta" + if (scanning && !scanDepthSeen) " · chuqurlik kutilmoqda (ARCore Depth kerak)" else "", 16f, Palette.amber)
    if (!scanning) button("▶  Skanerlashni boshlash") { scanning = true; scanDepthSeen = false; if (mode != SpaceMode.WORLD) setMode(SpaceMode.WORLD); if (!cameraOn) cameraStart(); postDelayed({ if (scanning && !scanDepthSeen) host.say("Bu telefonda ARCore chuqurligi topilmadi: skaner ishlamaydi") }, 6000); scanSheet() }
    else button("⏸  To‘xtatish") { scanning = false; scanSheet() }
    buttons("Ko‘rish" to { if (scan.count == 0) host.say("Avval skanerlang") else { closeSheet(); leaveGame(); openGame { uz.m1.core.games.ScanView(scan) } } }, "Ulashish (.ply)" to { shareScan() }, "Tozalash" to { scan.clear(); scanSheet() })
}
private fun SpaceScreen.shareScan() {
    if (scan.count == 0) { host.say("Skan bo‘sh"); return }
    val text = scan.ply()
    Thread({ runCatching {
        val dir = java.io.File(act.cacheDir, "share").apply { mkdirs() }; val f = java.io.File(dir, "3D-M1-skan.ply"); f.writeText(text)
        val u = androidx.core.content.FileProvider.getUriForFile(act, "uz.m1.browser.files", f)
        post { runCatching { act.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/octet-stream").putExtra(android.content.Intent.EXTRA_STREAM, u).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "3D skanni yuborish")) } }
    } }, "M1-Scan").start()
}

internal fun SpaceScreen.moreSheet(): Unit = openSheet("Yana") {
    row(if (Recorder.running) "⏺ Video yozilmoqda — to‘xtatish" else "Video studiya: ekranni yozish", "Uslublar, 3D va o‘yinlar bilan; Galereya → Movies / 3D M1") { closeSheet(); host.recordScreen() }
    row("3D skaner", "Haqiqiy buyumni kamera orqali 3D ga aylantirish (ARCore Depth)") { scanSheet() }
    row("Dunyo ko‘rinishi (AIRTE X)", uz.m1.core.Reality.styles[prefs.look].name + " — multfilm, neon, tungi, issiqlik, eskiz…") { lookSheet() }
    row("O‘rgatish", "Qo‘l bilan ishlashni 2 daqiqada mashq qilish") { tutorSheet() }
    row("Kalibrovka", if (prefs.calibration.done) "Bajarilgan, qayta o‘tkazish mumkin" else "30 soniya, hech narsa kerak emas") { calibrationSheet() }
    row("Joriy sahifa", "Yangi oyna, xatcho‘p, tarix, yuklamalar") { closeSheet(); host.pageMenu() }
    row("Sahifadagi media", "Video, rasm va 3D modelni alohida oynaga chiqarish") { val w = focused(); val web = w?.tab?.web; if (w == null || web == null) host.say("Avval sayt oching") else Media.scan(web) { f -> if (f.isEmpty()) host.say("Bu sahifada video, katta rasm yoki 3D model topilmadi") else findsSheet(w.tab, f) } }
    row("3D buyumlar", "Ushlash, otish, qismlarga ajratish") { objectsSheet() }
    row("Muhit", "Xona, tog‘ ayvoni, tungi shahar, koinot") { envSheet() }
    heading("Asboblar")
    row("Havo klaviaturasi") { closeSheet(); keyboard.open() }
    switch("Qarab turib yozish: qo‘l tugma ustida to‘xtasa — bosiladi", prefs.dwellType) { prefs.dwellType = it }
    switch("Qarab turib bosish: menyu va tugmalar 1 soniyada bosiladi", prefs.dwellClick) { prefs.dwellClick = it }
    row("Ovozli yozish va qidiruv") { closeSheet(); listen() }
    row("Sahifani o‘qib berish", "Yana bosilsa to‘xtaydi") { closeSheet(); readPage() }
    row("Havoda chizish", "Chiziqlar fazoda qoladi") { inkSheet() }
    row("Eslatma oynasi") { closeSheet(); host.openMedia(PageFind(PageFind.Kind.NOTE, "note", "Eslatma"), act.currentTab) }
    row("Sahna surati", "Galereyaga saqlanadi") { closeSheet(); photo() }
    row("Ish maydonlari", "Oynalar joylashuvini saqlash va tiklash") { workspaceSheet() }
    heading("Sozlash")
    row("Bosish va qulaylik", "Masofadan bosish, magnit, klaviatura, tanaffus") { comfortSheet() }
    row("Imo-ishoralar", "Buyruqlar, sezgirlik, o‘z shakllaringiz") { gestureSheet() }
    row("Yuz va bosh", "Bosh burish, mimika, derazadan qarash") { faceSheet() }
    row("Masofa", "Qo‘l qanchalik uzoqda turishi") { distanceSheet() }
    row("Qo‘l ko‘rinishi", "3D model va haqiqiy tasvir") { handSheet() }
    row("Grafika", "Sifat: ${prefs.tier?.title ?: "avtomatik (${plan.tier.title})"}") { graphicsSheet() }
    row("Sinov studiyasi", "Realizm va aniqlikni o‘lchash") { studioSheet() }
    row("Oxirgi oyna harakatini bekor qilish") { if (!ui.undo()) host.say("Bekor qiladigan harakat yo‘q") }
}

internal fun SpaceScreen.layoutSheet(): Unit = openSheet("Oynalarni joylash", tall = false) {
    for (l in Layout.entries) choice(l.title, l.hint, prefs.layout == l) { closeSheet(); arrange(layout = l) }
    row("Hamma tablarni fazoga chiqarish", "30 tagacha oyna; uzoqdagilari surat bo‘lib turadi") { closeSheet(); host.command(Command.SHOW_ALL); arrange(layout = if (prefs.layout == Layout.FOCUS) Layout.WALL else prefs.layout) }
    text("Keng joylashuvda atrofga qarash: boshingizni burang, bo‘sh joyni ushlab torting yoki ekranni barmoq bilan suring. Ikki barmoq uzoqlashtiradi.")
}

internal fun SpaceScreen.envSheet() {
    openSheet("Muhit", { moreSheet() }, false) {
        for ((i, t) in listOf("Yorug‘ xona", "Tog‘ ayvoni", "Tungi shahar", "Koinot").withIndex()) choice(t, null, prefs.env == i) { prefs.env = i; envSheet() }
        choice("Muhitsiz", "Eng kam quvvat sarfi", prefs.env < 0) { prefs.env = -1; envSheet() }
        text("Xona yorug‘ligi kameradagi haqiqiy xonangizga moslashadi.")
    }
}

internal fun SpaceScreen.comfortSheet(): Unit = openSheet("Bosish va qulaylik", { moreSheet() }) {
    text("Bosish: ko‘k ramka nishonda yonganda barmoqlaringizni chimchilab qo‘yib yuboring. Surish: chimchilab turib siljiting. Yozish: klaviatura ochilganda istalgan barmoqni pianino bosgandek pastga bukib uring, yoki chimchilab harflar ustidan bir chiziqda suring — so‘z o‘zi chiqadi.")
    switch("Oson boshqaruv: qo‘l doim oyna oldida, masofadan bosadi", prefs.easy) { prefs.easy = it; applySettings() }
    switch("Havoda bosish: ko‘rsatkich barmoqni bukib yozish", prefs.airTap) { prefs.airTap = it; applySettings() }
    switch("Ushlab turib bosish: barmoq bir joyda 1 soniya tursa", prefs.dwell) { prefs.dwell = it; applySettings() }
    switch("Magnit: yaqin havola va tugmaga tortilish", prefs.magnet) { prefs.magnet = it }
    switch("Oyna qo‘yilganda qo‘shnisiga jipslashsin", prefs.snapWindows) { prefs.snapWindows = it }
    switch("Yozish maydonida havo klaviaturasi ochilsin", prefs.airKeyboard) { prefs.airKeyboard = it }
    switch("Tovushlar", prefs.sound) { prefs.sound = it; applySettings() }
    switch("Qorong‘i sahifalar", prefs.darkPages) { prefs.darkPages = it; host.say("Yangi ochilgan sahifalarda ishlaydi") }
    switch("25 daqiqada tanaffusni eslatish", prefs.breaks) { prefs.breaks = it }
    switch("Ekran ko‘zga yaqin bo‘lsa ogohlantirish", prefs.eyeCare) { prefs.eyeCare = it }
}

internal fun SpaceScreen.faceSheet(): Unit = openSheet("Yuz va bosh", { moreSheet() }) {
    switch("Yuz kuzatuvi (faqat old kamera)", prefs.faceOn) { prefs.faceOn = it; if (!it) faceSeen = false; applySettings() }
    switch("Derazadan qarash: bosh siljisa olam ham siljiydi", prefs.parallax) { prefs.parallax = it }
    switch("Bosh burib atrofga qarash", prefs.headLook) { prefs.headLook = it }
    switch("Ekrandan ketsam video to‘xtasin", prefs.pauseAway) { prefs.pauseAway = it }
    switch("Yuz buyruqlari", prefs.faceCommands) { prefs.faceCommands = it }
    val now = text("")
    onTick = { now.text = if (!faceSeen) "Yuzingiz ko‘rinmayapti." else "Burilish ${Math.toDegrees(face.yaw.toDouble()).toInt()}°, egilish ${Math.toDegrees(face.roll.toDouble()).toInt()}°, masofa ${((face.head?.distance ?: 0f) * 100).toInt()} sm" }
    heading("Buyruqlar")
    for (f in listOf(FaceSign.TURN_LEFT, FaceSign.TURN_RIGHT, FaceSign.TILT_LEFT, FaceSign.TILT_RIGHT, FaceSign.BROWS, FaceSign.MOUTH, FaceSign.EYES, FaceSign.SMILE)) row(f.title, prefs.command("f:${f.name}").title) { openSheet(f.title, { faceSheet() }) { for (c in Command.entries) choice(c.title, null, prefs.command("f:${f.name}") == c) { prefs.setCommand("f:${f.name}", c); faceSheet() } } }
    row("Hozirgi holatimni “to‘g‘ri qarash” deb ol") { face.head?.let { face.calibrate(it); host.say("Saqlandi") } ?: host.say("Yuzingiz ko‘rinmayapti") }
    text("Yuz tasviri telefondan chiqmaydi va saqlanmaydi. Ilova kimligingizni aniqlamaydi, faqat bosh burilishi va mimikani o‘qiydi.")
}

internal fun SpaceScreen.inkSheet() {
    ink.active = true
    openSheet("Havoda chizish", tall = false) {
        text("Chimchilab turib chizing. Bu panelni yopsangiz ham chizish davom etadi; “orqaga” to‘xtatadi.")
        for ((n, c) in listOf("Sariq" to Palette.amber, "Ko‘k" to Palette.blue, "Qizil" to Palette.red, "Oq" to Palette.text)) choice(n, null, ink.color == c) { ink.color = c; inkSheet() }
        buttons("Oxirgisini o‘chirish" to { ink.undo() }, "Tozalash" to { ink.clear() })
        row("Chizishni tugatish") { ink.active = false; closeSheet() }
    }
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
            PageFind.Kind.MODEL -> "3D modelni ochish"; PageFind.Kind.LINK -> "Havolani yangi oynada ochish"; PageFind.Kind.NOTE -> "Eslatma"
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
    slider("Qo‘l kattaligi", .5f, 1.2f, prefs.handSize, pct) { prefs.handSize = it; easyHands() }
    text("3D model teri rangi va barmoq uzunligini sizdan oladi. Old kamera faqat kaftingizni ko‘radi, shuning uchun u yerda haqiqiy tasvirni 0% da qoldirish eng tabiiy ko‘rinadi.")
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
        text("Chimchilash doim ushlash va bosish, uzoq ushlash — menyu. Ikki qo‘l ko‘ringanda kaft va musht buyruqlari ishlamaydi. Ilova xato buyruqni bekor qilganingizni hisobga olib, sezgirlikni o‘zi moslaydi. Filtr to‘xtatgan tasodifiy harakatlar: ${gestures.filtered}.")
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

// ---------- Kalibrovka va o'rgatish ----------

internal fun SpaceScreen.calibrationSheet(after: () -> Unit = { closeSheet() }) {
    if (!cameraOn) cameraStart()
    val flow = CalibrationFlow(prefs.calibration.copy(profile = gestures.profile), withFace = prefs.faceOn && prefs.frontCamera && mode != SpaceMode.WORLD)
    openSheet("Kalibrovka", { closeSheet(); moreSheet() }, false) {
        val title = text("", 19f, Palette.text); val hint = text("", 16f, Palette.text); val p = progress(); val warn = text("", 15f, Palette.amber)
        buttons("O‘tkazib yuborish" to { if (flow.step != CalibrationFlow.Step.DONE) flow.skip() }, "Asl holatga" to { prefs.calibration = Calibration(); gestures.profile = GestureProfile(); applySettings(); host.say("Kalibrovka tozalandi"); closeSheet() })
        needTilt(true)
        calibrating = flow
        val dot = View(act).apply { background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(Palette.amber); setStroke(act.dp(5), 0x66FFB454) }; visibility = View.GONE }
        val size = act.dp(40); chrome.addView(dot, android.widget.FrameLayout.LayoutParams(size, size)); calibrationDot = dot
        var was = flow.step
        onTick = {
            title.text = if (flow.step == CalibrationFlow.Step.DONE) flow.step.title else "${flow.number}/${flow.total}. ${flow.step.title}"
            hint.text = flow.step.hint; p.progress = (flow.progress * 100).toInt(); warn.text = flow.warning.orEmpty()
            if (flow.step != was) { was = flow.step; sounds.play(uz.m1.core.games.Sound.WIN, 0f, .3f) }
            val t = flow.target
            dot.visibility = if (t == null) View.GONE else View.VISIBLE
            if (t != null) { dot.translationX = t.first * width - size / 2; dot.translationY = t.second * height - size / 2; val k = 1 + .15f * kotlin.math.sin(android.os.SystemClock.uptimeMillis() / 160f); dot.scaleX = k; dot.scaleY = k }
            if (flow.step == CalibrationFlow.Step.DONE) {
                val r = flow.result
                prefs.calibration = r; prefs.customDistance = r.neutral; gestures.profile = r.profile
                flow.headBase?.let(face::calibrate)
                applySettings(); space.reset()
                host.say("Tayyor: telefon qo‘lingizga moslashdi"); closeSheet(); after()
            }
        }
    }
}

/** Mashqlar: har biri haqiqatan bajarilganda o'tadi. */
private class Lesson(val title: String, val text: String, val start: () -> Unit = {}, val done: () -> Boolean)

internal fun SpaceScreen.tutorSheet() {
    if (!cameraOn) cameraStart()
    var mark = 0L; var base = 0f; var thing: Thing? = null; var taps = 0
    fun clean() { thing?.let(objects::remove); thing = null; ui.buttons.clear() }
    fun box() { clean(); thing = objects.add(Objects.Preset.BOX, view3) }
    val list = listOfNotNull(
        Lesson("Qo‘lingizni ko‘rsating", "Kaftingizni kameradan 30–50 sm uzoqda tuting. Ekranda o‘z qo‘lingizni ko‘rasiz.") { if (placed.isEmpty()) mark = 0L else if (mark == 0L) mark = now(); mark != 0L && now() - mark > 1500 },
        Lesson("Bosish", "Halqani tugma ustiga olib boring, bosh va ko‘rsatkich barmoqni chimchilab qo‘yib yuboring. Ekranga tegmaysiz! 3 marta bosing. Ko‘rsatkich barmoqni tez bukib yozsangiz ham bosiladi.", { clean(); taps = 0; ui.buttons += SpaceButton(50, camera * Pose(Vec3(0f, .05f, -.50f)), .036f, .036f) }) { if (tutorTap()) taps++; taps >= 3 },
        Lesson("Ushlash va ko‘chirish", "Qutini bosh va ko‘rsatkich barmoq bilan chimchilab oling, siljiting va qo‘yib yuboring.", { box() }) { heldFar() > .06f && !heldNow() },
        Lesson("Musht bilan burish", "Endi qutini musht bilan ushlab, qo‘lingizni buring.", { box() }) { heldTurned() > .7f },
        Lesson("Ikki qo‘l", "Ikkala qo‘lingiz ham kadrda bo‘lsin. Qutini ikkalasi bilan ushlab, qo‘llaringizni uzoqlashtiring: u kattalashadi.", { box() }) { heldGrown() > 1.25f },
        if (prefs.faceOn && prefs.frontCamera) Lesson("Boshingiz ham boshqaradi", "Telefonga qarab, boshingizni sekin o‘ngga, keyin chapga buring.", { clean(); base = 0f }) { if (face.yaw > .25f) base = maxOf(base, 1f); face.yaw < -.25f && base >= 1f } else null,
        Lesson("Kaft menyusi", "Ochiq kaftingizni bir soniya qimirlatmay tuting: menyu chiqadi.", { clean(); mark = 0L }) { val h = placed.firstOrNull(); val ok = h != null && states[h.id]?.let { it.openPalm && it.steady } == true; if (!ok) mark = 0L else if (mark == 0L) mark = now(); mark != 0L && now() - mark > 900 },
    )
    fun step(i: Int) {
        if (i >= list.size) { clean(); prefs.onboarded = true; sounds.play(uz.m1.core.games.Sound.WIN); openSheet("Zo‘r, tayyorsiz!", tall = false) {
            text("Endi istalgan narsani qo‘lingiz bilan boshqarishingiz mumkin. O‘rgatishni “Yana” menyusidan istalgan payt takrorlaysiz.", 16f, Palette.text)
            button("Brauzerni boshlash") { closeSheet() }; button("O‘yin o‘ynash") { gamesSheet() } }; return }
        val l = list[i]; val was = physics.gravity
        l.start(); if (thing != null) physics.gravity = 0f; resetHeld()
        openSheet("${i + 1}/${list.size}. ${l.title}", tall = false) {
            text(l.text, 16f, Palette.text); val state = text("", 15f, Palette.amber)
            buttons("O‘tkazib yuborish" to { physics.gravity = was; step(i + 1) }, "Tugatish" to { physics.gravity = was; clean(); prefs.onboarded = true; closeSheet() })
            var over = false
            onTick = {
                state.text = if (placed.isEmpty()) "Qo‘l ko‘rinmayapti: kaftni kameraga qarating, yorug‘likni tekshiring." else if (taps in 1..2 && ui.buttons.isNotEmpty()) "$taps / 3" else ""
                if (!over && l.done()) { over = true; buzzOk(); physics.gravity = was; postDelayed({ if (sheet.visibility == View.VISIBLE) step(i + 1) }, 450) }
            }
        }
    }
    step(0)
}
private fun now() = android.os.SystemClock.uptimeMillis()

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
        studio = StudioRun(t, android.os.SystemClock.uptimeMillis()); easyHands()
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
    studio = null; ui.buttons.clear(); easyHands()
    studioThing?.let(objects::remove); studioThing = null
    physics.gravity = if (prefs.gravity) -5.5f else 0f
}

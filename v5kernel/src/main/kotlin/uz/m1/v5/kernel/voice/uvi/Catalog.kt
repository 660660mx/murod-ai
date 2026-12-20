package uz.m1.v5.kernel.voice.uvi

/** Buyruq xavfi: shunga qarab tasdiq so'raladi. */
enum class Risk { LOW, MEDIUM, HIGH, CRITICAL }

/** Gapdagi o'zgaruvchan qism: nima kutiladi. */
enum class Slot { NONE, TEXT, APP, SITE, GAME, CONTACT, PLACE, TIME, DURATION, EXPR, NUMBER }

/** Buyruq ishlashi uchun telefonda yoqilishi kerak bo'lgan narsa. */
enum class Need { ACCESSIBILITY, CONTACTS, WRITE_SETTINGS, NOTIFICATION_POLICY, CAMERA, IN_APP }

/**
 * Bitta buyruq ta'rifi (ma'lumot, kod emas): qanday aytiladi, nima bajariladi, qanchalik xavfli.
 * @param action bajaruvchi kalit: ilova niyati nomi (masalan "HOME") yoki tizim amali ("sys.torch.on").
 * @param phrases aytilish namunalari; "{}" — o'zgaruvchan qism (ilova nomi, matn, son...).
 * @param arg qat'iy qiymat (sozlamalar sahifasi, sayt manzili, o'yin nomi).
 */
data class CommandDef(
    val id: String,
    val action: String,
    val title: String,
    val category: String,
    val phrases: List<String>,
    val slot: Slot = Slot.NONE,
    val arg: String = "",
    val risk: Risk = Risk.LOW,
    val needs: Set<Need> = emptySet(),
    val enabled: Boolean = true,
    val user: Boolean = false,
    val version: Int = 1,
) {
    val confirm get() = risk >= Risk.HIGH
}

/**
 * Ichki buyruqlar katalogi. Har yozuv — alohida, haqiqiy amal (bir xil amalning sinonimlari
 * alohida buyruq sanalmaydi: ular [CommandDef.phrases] ichida).
 */
object Catalog {
    private val list = ArrayList<CommandDef>()
    private val counters = HashMap<String, Int>()

    private fun c(
        cat: String, action: String, title: String, vararg phrases: String,
        slot: Slot = Slot.NONE, arg: String = "", risk: Risk = Risk.LOW, needs: Set<Need> = emptySet(),
    ) {
        val prefix = cat.uppercase().take(4)
        val n = (counters[prefix] ?: 0) + 1
        counters[prefix] = n
        list += CommandDef("UVI-$prefix-%04d".format(n), action, title, cat, phrases.toList(), slot, arg, risk, needs)
    }

    private val A = setOf(Need.ACCESSIBILITY)
    private val IN = setOf(Need.IN_APP)

    init {
        // ---------- Ilova ichida ----------
        c("ilova", "HOME", "Bosh sahifa", "bosh sahifa", "asosiy menyu", "bosh menyuga qayt", "uyga", "главная", "home page", needs = IN)
        c("ilova", "BACK", "Orqaga", "orqaga", "ortga qayt", "oldingi sahifa", "назад", "go back")
        c("ilova", "OPEN_LAB", "Kuzatuv laboratoriyasi", "laboratoriyani och", "kuzatuvni ko'rsat", "qo'l va yuz kuzatuvi", "skeletni ko'rsat", needs = IN)
        c("ilova", "OPEN_CLICK_TEST", "Bosish sinovi", "bosish sinovini och", "bosish testi", "aniqlik sinovi", needs = IN)
        c("ilova", "OPEN_PARALLAX", "Deraza", "derazani och", "parallaks", "bosh parallaksi", needs = IN)
        c("ilova", "OPEN_PEGASUS", "Buyruqlar ro'yxati", "buyruqlar ro'yxati", "buyruqlarni ko'rsat", "pegasus markazi", "qanday buyruqlar bor", needs = IN)
        c("ilova", "HAND_ON", "Qo'l boshqaruvini yoqish", "qo'lni yoq", "qo'l bilan boshqarish", "qo'l kursorini yoq", needs = IN)
        c("ilova", "HAND_OFF", "Qo'l boshqaruvini o'chirish", "qo'lni o'chir", "qo'l kursorini o'chir", "qo'l kerakmas", needs = IN)
        c("ilova", "DIAG_SHOW", "Diagnostikani ko'rsatish", "diagnostikani ko'rsat", "fps ni ko'rsat", needs = IN)
        c("ilova", "DIAG_HIDE", "Diagnostikani yashirish", "diagnostikani yashir", "diagnostikani yop", needs = IN)
        c("ilova", "RECENTER", "Markazlash", "markazla", "markazga qaytar", needs = IN)
        c("ilova", "GAMES", "O'yinlar", "o'yinlar", "o'yinlarni och", "o'ynaymiz", "игры", "games", needs = IN)
        c("ilova", "OPEN_GAME", "O'yinni ochish", "{} o'yna", "{} ni och", "{} o'ynaymiz", "{} boshla", slot = Slot.GAME, needs = IN)
        c("ilova", "FRIENDS", "Do'stlar", "do'stlar", "do'stlarimni ko'rsat", "друзья", needs = IN)
        c("ilova", "INVITE", "Do'stni chaqirish", "{} ni chaqir", "{} ni taklif qil", "{} bilan o'ynayman", slot = Slot.TEXT, needs = IN)
        c("ilova", "OPEN_BROWSER", "Brauzer", "brauzerni och", "internetni och", "brauzer", "браузер", needs = IN)
        c("ilova", "UNDO", "Yurishni qaytarish", "yurishni qaytar", "xato yurdim", "yurishni bekor qil", needs = IN)
        c("ilova", "RESTART", "Qaytadan boshlash", "qaytadan boshla", "yangi o'yin", "boshidan boshla", needs = IN)
        c("ilova", "RESIGN", "Taslim bo'lish", "taslim bo'laman", "taslim", risk = Risk.MEDIUM, needs = IN)
        c("ilova", "HINT", "Maslahat", "maslahat ber", "qanday yuray", "qaysi yurish yaxshi", needs = IN)

        // ---------- Brauzer va media (ilova ichida) ----------
        c("brauzer", "SEARCH", "Qidirish", "{} qidir", "{} ni izla", "{} topib ber", "qidir {}", "найди {}", "search {}", slot = Slot.TEXT)
        c("brauzer", "OPEN_SITE", "Saytni ochish", "{} ni och", "{} ga kir", "{} ochgin", slot = Slot.SITE)
        c("brauzer", "SCROLL_DOWN", "Pastga surish", "pastga", "pastga tushir", "pastga sur", "вниз", "scroll down")
        c("brauzer", "SCROLL_UP", "Yuqoriga surish", "tepaga", "yuqoriga", "tepaga chiq", "вверх", "scroll up")
        c("brauzer", "CLICK", "Matn bo'yicha bosish", "{} ni bos", "{} tugmasini bos", "{} ni tanla", "нажми {}", "click {}", slot = Slot.TEXT)
        c("brauzer", "NEW_TAB", "Yangi oyna", "yangi oyna", "yangi varaq och", needs = IN)
        c("brauzer", "CLOSE_TAB", "Oynani yopish", "oynani yop", "varaqni yop", needs = IN)
        c("media", "PAUSE", "Pauza", "pauza", "to'xtat", "videoni to'xtat", "пауза", "pause")
        c("media", "PLAY", "Davom ettirish", "davom et", "ijro et", "qo'y", "videoni qo'y", "играй", "play")
        c("media", "SEEK_FORWARD", "Oldinga o'tkazish", "{} soniya oldinga", "oldinga o'tkaz", "oldinga sur", slot = Slot.NUMBER)
        c("media", "SEEK_BACK", "Orqaga o'tkazish", "{} soniya orqaga", "orqaga o'tkaz", "orqaga sur", slot = Slot.NUMBER)
        c("media", "NEXT", "Keyingisi", "keyingisi", "keyingi qo'shiq", "keyingi video", "следующий", "next")
        c("media", "PREVIOUS", "Oldingisi", "oldingisi", "oldingi qo'shiq", "avvalgi video", "предыдущий", "previous")
        c("media", "FULLSCREEN", "To'liq ekran", "to'liq ekran", "katta ekran", "на весь экран", "full screen")

        // ---------- Yozish ----------
        c("yozish", "DICTATE_START", "Diktovka", "diktovka", "yozib ol", "aytganimni yoz", "yozishni boshla", "диктовка")
        c("yozish", "DICTATE_STOP", "Diktovkani to'xtatish", "yozishni to'xtat", "diktovkani tugat", "yozish bo'ldi")
        c("yozish", "TYPE", "Matn yozish", "{} deb yoz", "yoz {}", "{} yozib qo'y", "напиши {}", "type {}", slot = Slot.TEXT)
        c("yozish", "CLEAR", "Matnni tozalash", "matnni tozala", "hammasini o'chir", "yozganimni o'chir", "очисти")
        c("yozish", "ENTER", "Yuborish", "yubor", "jo'nat", "отправь", "send")
        c("yozish", "sys.edit.copy", "Nusxa olish", "nusxa ol", "nusxala", "копируй", "copy", needs = A)
        c("yozish", "sys.edit.paste", "Qo'yish", "joylashtir", "nusxani qo'y", "вставь", "paste", needs = A)
        c("yozish", "sys.edit.cut", "Kesib olish", "kesib ol", "вырежи", "cut", needs = A)
        c("yozish", "sys.edit.selectall", "Hammasini belgilash", "hammasini belgila", "hammasini tanla", "выдели всё", "select all", needs = A)

        // ---------- Suhbat va ma'lumot ----------
        c("suhbat", "TIME", "Soat", "soat necha", "vaqt qancha", "hozir soat nechchi", "который час", "what time")
        c("suhbat", "DATE", "Sana", "bugun nechanchi", "sana qanaqa", "bugun qaysi kun", "какое число", "what date")
        c("suhbat", "HELP", "Yordam", "nima qila olasan", "yordam", "nimalar bilasan", "что умеешь", "help")
        c("suhbat", "WHO", "Pegasus kim", "sen kimsan", "isming nima", "кто ты", "who are you")
        c("suhbat", "REPEAT", "Qaytarish", "qaytar", "takrorla", "nima deding", "повтори", "repeat")
        c("suhbat", "STOP", "Yetarli", "rahmat", "bas", "bo'ldi", "jim", "спасибо", "stop")
        c("suhbat", "sys.info.battery", "Batareya", "batareya qancha", "zaryad necha foiz", "quvvat qancha qoldi", "заряд", "battery")
        c("suhbat", "sys.info.network", "Internet holati", "internet bormi", "tarmoq holati", "ulanganmi", "есть интернет")
        c("suhbat", "sys.info.storage", "Xotira", "xotira qancha", "bo'sh joy qancha", "память", "storage")
        c("suhbat", "sys.info.day", "Hafta kuni", "bugun qaysi hafta kuni", "hafta kuni", "какой день недели")
        c("suhbat", "calc", "Hisoblash", "{} necha bo'ladi", "hisobla {}", "{} hisobla", "сколько будет {}", "calculate {}", slot = Slot.EXPR)
        c("suhbat", "sys.weather", "Ob-havo", "ob-havo qanday", "havo qanday", "bugun havo", "погода", "weather")

        // ---------- Ovoz ----------
        c("ovoz", "VOLUME_UP", "Ovozni balandlatish", "ovozni ko'tar", "ovozni oshir", "ovozni baland qil", "balandroq", "tovushni kuchaytir", "громче", "volume up")
        c("ovoz", "VOLUME_DOWN", "Ovozni pasaytirish", "ovozni pasaytir", "pastroq", "tovushni kamaytir", "sekinroq gapir", "тише", "volume down")
        c("ovoz", "MUTE", "Ovozsiz", "ovozni o'chir", "ovozsiz qil", "без звука", "mute")
        c("ovoz", "sys.volume.max", "Eng baland ovoz", "ovozni eng baland qil", "maksimal ovoz", "максимальная громкость")
        c("ovoz", "sys.volume.set", "Ovozni foizga qo'yish", "ovozni {} foiz qil", "ovoz {} foiz", "громкость {}", slot = Slot.NUMBER)
        c("ovoz", "sys.ringer.vibrate", "Tebranish rejimi", "tebranishga qo'y", "vibratsiya rejimi", "вибрация", "vibrate")
        c("ovoz", "sys.ringer.normal", "Qo'ng'iroq ovozi", "qo'ng'iroq ovozini yoq", "oddiy rejim", "обычный режим")
        c("ovoz", "sys.ringer.silent", "Jim rejim", "jim rejim", "bezovta qilmasin", "не беспокоить", "do not disturb", needs = setOf(Need.NOTIFICATION_POLICY))
        c("ovoz", "sys.panel.volume", "Ovoz paneli", "ovoz sozlamasi", "ovoz panelini och")

        // ---------- Telefon tizimi (Maxsus imkoniyatlar orqali) ----------
        c("tizim", "sys.nav.home", "Telefon bosh ekrani", "bosh ekranga chiq", "telefon bosh ekrani", "ilovadan chiq", "домой", "go home", needs = A)
        c("tizim", "sys.nav.back", "Telefonda orqaga", "telefonda orqaga", "tizim orqaga", needs = A)
        c("tizim", "sys.nav.recents", "Oxirgi ilovalar", "oxirgi ilovalar", "ochiq ilovalar", "недавние", "recent apps", needs = A)
        c("tizim", "sys.nav.notifications", "Bildirishnomalar", "bildirishnomalarni och", "xabarnomalar", "уведомления", "notifications", needs = A)
        c("tizim", "sys.nav.quicksettings", "Tezkor sozlamalar", "tezkor sozlamalar", "shtorkani och", "быстрые настройки", needs = A)
        c("tizim", "sys.nav.lock", "Ekranni qulflash", "ekranni qulfla", "telefonni qulfla", "заблокируй", "lock screen", needs = A)
        c("tizim", "sys.nav.screenshot", "Skrinshot", "skrinshot ol", "ekranni rasmga ol", "скриншот", "screenshot", needs = A)
        c("tizim", "sys.nav.power", "O'chirish menyusi", "o'chirish menyusi", "quvvat menyusi", "меню питания", needs = A)
        c("tizim", "sys.nav.split", "Ekranni bo'lish", "ekranni ikkiga bo'l", "ikki oyna", "разделить экран", needs = A)
        c("tizim", "sys.screen.read", "Ekranni o'qish", "ekranni o'qi", "ekranda nima yozilgan", "o'qib ber", "прочитай экран", needs = A)
        c("tizim", "sys.screen.click", "Yozuvni bosish (tizimda)", "{} ni bos", "{} tugmasini bos", slot = Slot.TEXT, needs = A)
        c("tizim", "sys.screen.longclick", "Uzoq bosish", "{} ni uzoq bos", "{} ni bosib tur", slot = Slot.TEXT, needs = A)
        c("tizim", "sys.screen.scrolldown", "Ekranni pastga", "ekranni pastga sur", "pastga aylantir", needs = A)
        c("tizim", "sys.screen.scrollup", "Ekranni tepaga", "ekranni tepaga sur", "tepaga aylantir", needs = A)
        c("tizim", "sys.screen.swipeleft", "Chapga surish", "chapga sur", "chapga varaqla", "свайп влево", needs = A)
        c("tizim", "sys.screen.swiperight", "O'ngga surish", "o'ngga sur", "o'ngga varaqla", "свайп вправо", needs = A)
        c("tizim", "sys.screen.type", "Maydonga yozish (tizimda)", "{} deb yoz", slot = Slot.TEXT, needs = A)

        // ---------- Kursor (sichqoncha kabi, boshqa ilovalar ustida) ----------
        c("kursor", "sys.cursor.show", "Kursorni ko'rsatish", "kursorni ko'rsat", "sichqonchani yoq", "kursor", "курсор", needs = A)
        c("kursor", "sys.cursor.hide", "Kursorni yashirish", "kursorni yashir", "sichqonchani o'chir", needs = A)
        c("kursor", "sys.cursor.left", "Kursor chapga", "chapga", "kursor chapga", "{} chapga", slot = Slot.NUMBER, needs = A)
        c("kursor", "sys.cursor.right", "Kursor o'ngga", "o'ngga", "kursor o'ngga", "{} o'ngga", slot = Slot.NUMBER, needs = A)
        c("kursor", "sys.cursor.up", "Kursor yuqoriga", "kursor tepaga", "kursor yuqoriga", "{} tepaga", slot = Slot.NUMBER, needs = A)
        c("kursor", "sys.cursor.down", "Kursor pastga", "kursor pastga", "{} pastga", slot = Slot.NUMBER, needs = A)
        c("kursor", "sys.cursor.center", "Kursor markazga", "kursorni markazga", "o'rtaga", needs = A)
        c("kursor", "sys.cursor.click", "Kursorda bosish", "bos", "shu yerni bos", "klik", "нажми", "click", needs = A)
        c("kursor", "sys.cursor.double", "Ikki marta bosish", "ikki marta bos", "dabl klik", "двойной клик", needs = A)
        c("kursor", "sys.cursor.long", "Uzoq bosish (kursor)", "uzoq bos", "bosib tur", "долгое нажатие", needs = A)
        c("kursor", "sys.cursor.drag", "Sudrash", "sudra", "ushlab sudra", "перетащи", needs = A)
        c("kursor", "sys.cursor.drop", "Qo'yib yuborish", "qo'yib yubor", "tashla", needs = A)
        c("kursor", "sys.cursor.faster", "Kursor tezroq", "kursor tezroq", "katta qadam", needs = A)
        c("kursor", "sys.cursor.slower", "Kursor sekinroq", "kursor sekinroq", "kichik qadam", "aniqroq", needs = A)
        c("kursor", "sys.grid.show", "Katakchalar", "katakchalarni ko'rsat", "to'r", "setka", "сетка", "grid", needs = A)
        c("kursor", "sys.labels.show", "Raqamlarni ko'rsatish", "raqamlarni ko'rsat", "tugmalarni raqamla", "номера", "show numbers", needs = A)
        c("kursor", "sys.labels.pick", "Raqamni tanlash", "{} ni bos", "{} raqam", "raqam {}", slot = Slot.NUMBER, needs = A)
        c("kursor", "sys.labels.hide", "Raqamlarni yashirish", "raqamlarni yashir", "katakchalarni yashir", needs = A)

        // ---------- Chiroq, ekran, aloqa ----------
        c("qurilma", "sys.torch.on", "Chiroqni yoqish", "chiroqni yoq", "fonarni yoq", "yoritgichni yoq", "включи фонарик", "flashlight on")
        c("qurilma", "sys.torch.off", "Chiroqni o'chirish", "chiroqni o'chir", "fonarni o'chir", "выключи фонарик", "flashlight off")
        c("qurilma", "sys.brightness.up", "Yorqinlikni oshirish", "yorqinlikni oshir", "ekranni yorqinroq qil", "ярче", "brighter", needs = setOf(Need.WRITE_SETTINGS))
        c("qurilma", "sys.brightness.down", "Yorqinlikni kamaytirish", "yorqinlikni kamaytir", "ekranni xiraroq qil", "темнее", "dimmer", needs = setOf(Need.WRITE_SETTINGS))
        c("qurilma", "sys.brightness.set", "Yorqinlikni foizga", "yorqinlikni {} foiz qil", "yorqinlik {}", slot = Slot.NUMBER, needs = setOf(Need.WRITE_SETTINGS))
        c("qurilma", "sys.panel.wifi", "Wi-Fi", "wifi ni yoq", "vay fay", "wifi sozlamasi", "wifi", "вай фай")
        c("qurilma", "sys.panel.internet", "Internet paneli", "internetni yoq", "mobil internet", "internet sozlamasi", "мобильный интернет")
        c("qurilma", "sys.panel.bluetooth", "Bluetooth", "blyutuzni yoq", "bluetooth", "блютуз")
        c("qurilma", "sys.panel.nfc", "NFC", "nfc ni yoq", "nfc", "нфс")
        c("qurilma", "sys.rotate.toggle", "Ekran burilishi", "ekran burilishini yoq", "avtoburilish", "поворот экрана", needs = setOf(Need.WRITE_SETTINGS))

        // ---------- Sozlamalar sahifalari ----------
        val settings = listOf(
            Triple("settings", "Sozlamalar", listOf("sozlamalarni och", "sozlamalar", "настройки", "settings")),
            Triple("display", "Ekran sozlamalari", listOf("ekran sozlamalari", "displey sozlamasi")),
            Triple("sound", "Ovoz sozlamalari", listOf("ovoz sozlamalari", "tovush sozlamalari", "настройки звука")),
            Triple("battery", "Batareya sozlamalari", listOf("batareya sozlamalari", "quvvatni tejash", "энергосбережение")),
            Triple("storage", "Xotira sozlamalari", listOf("xotira sozlamalari", "xotirani tozala")),
            Triple("apps", "Ilovalar ro'yxati", listOf("ilovalar sozlamasi", "barcha ilovalar", "приложения")),
            Triple("location", "Joylashuv", listOf("joylashuvni yoq", "gps ni yoq", "joylashuv sozlamasi", "геолокация")),
            Triple("security", "Xavfsizlik", listOf("xavfsizlik sozlamalari", "parol sozlamasi", "безопасность")),
            Triple("accessibility", "Maxsus imkoniyatlar", listOf("maxsus imkoniyatlar", "accessibility", "специальные возможности")),
            Triple("language", "Til sozlamalari", listOf("til sozlamalari", "tilni o'zgartir", "язык")),
            Triple("date", "Sana va vaqt sozlamasi", listOf("vaqt sozlamalari", "sana sozlamasi")),
            Triple("developer", "Dasturchi sozlamalari", listOf("dasturchi sozlamalari", "для разработчиков")),
            Triple("about", "Telefon haqida", listOf("telefon haqida", "telefon modeli", "о телефоне")),
            Triple("wifi", "Wi-Fi sozlamalari", listOf("wifi sozlamalari", "simsiz tarmoqlar")),
            Triple("bluetooth", "Bluetooth sozlamalari", listOf("bluetooth sozlamalari", "blyutuz sozlamasi")),
            Triple("data", "Mobil tarmoq", listOf("mobil tarmoq sozlamasi", "sim karta sozlamasi", "мобильная сеть")),
            Triple("airplane", "Parvoz rejimi", listOf("parvoz rejimi", "samolyot rejimi", "режим полета", "airplane mode")),
            Triple("notifications", "Bildirishnoma sozlamalari", listOf("bildirishnoma sozlamalari")),
            Triple("privacy", "Maxfiylik", listOf("maxfiylik sozlamalari", "конфиденциальность")),
            Triple("accounts", "Hisoblar", listOf("hisoblar sozlamasi", "akkauntlar", "аккаунты")),
            Triple("hotspot", "Modem rejimi", listOf("modem rejimi", "hotspot", "internet tarqat", "точка доступа")),
            Triple("vpn", "VPN", listOf("vpn sozlamasi", "vpn")),
            Triple("cast", "Ekranni uzatish", listOf("ekranni televizorga uzat", "cast", "трансляция")),
            Triple("keyboard", "Klaviatura sozlamasi", listOf("klaviatura sozlamalari", "клавиатура")),
            Triple("dnd", "Bezovta qilmang", listOf("bezovta qilmang sozlamasi")),
            Triple("night", "Tungi rejim", listOf("tungi rejim", "qorong'i mavzu", "тёмная тема", "dark mode")),
            Triple("usage", "Foydalanish statistikasi", listOf("foydalanish vaqti", "ekran vaqti", "цифровое благополучие")),
            Triple("sync", "Sinxronlash", listOf("sinxronlash sozlamasi")),
            Triple("print", "Chop etish", listOf("printer sozlamasi", "chop etish")),
            Triple("overlay", "Boshqa ilovalar ustida", listOf("ustida ko'rsatish ruxsati")),
        )
        for ((key, title, ph) in settings) c("sozlamalar", "sys.settings", title, *ph.toTypedArray(), arg = key)

        // ---------- Ilovalar ----------
        c("ilovalar", "sys.app.open", "Ilovani ochish", "{} ni och", "{} ga kir", "{} ishga tushir", "открой {}", "open {}", slot = Slot.APP)
        c("ilovalar", "sys.app.info", "Ilova ma'lumoti", "{} haqida ma'lumot", "{} sozlamalari", slot = Slot.APP)
        c("ilovalar", "sys.app.uninstall", "Ilovani o'chirish", "{} ni o'chirib tashla", "{} ni olib tashla", "удали {}", slot = Slot.APP, risk = Risk.HIGH)
        c("ilovalar", "sys.app.store", "Do'kondan topish", "{} ni yuklab ol", "play marketdan {}", "скачай {}", slot = Slot.TEXT)
        c("ilovalar", "sys.app.camera", "Kamera", "kamerani och", "rasmga ol", "surat ol", "камера", "take photo")
        c("ilovalar", "sys.app.video", "Video yozish", "video yoz", "videoga ol", "запиши видео", "record video")
        c("ilovalar", "sys.app.gallery", "Galereya", "galereyani och", "rasmlarimni ko'rsat", "галерея", "gallery")
        c("ilovalar", "sys.app.contacts", "Kontaktlar", "kontaktlarni och", "telefon kitobi", "контакты", "contacts")
        c("ilovalar", "sys.app.dialer", "Telefon (raqam terish)", "raqam terish", "telefonni och", "звонилка")
        c("ilovalar", "sys.app.messages", "Xabarlar", "xabarlarni och", "sms larni och", "сообщения", "messages")
        c("ilovalar", "sys.app.calendar", "Kalendar", "kalendarni och", "taqvim", "календарь", "calendar")
        c("ilovalar", "sys.app.calculator", "Kalkulyator", "kalkulyatorni och", "калькулятор", "calculator")
        c("ilovalar", "sys.app.clock", "Soat ilovasi", "soat ilovasi", "budilniklarni ko'rsat", "будильники")
        c("ilovalar", "sys.app.files", "Fayllar", "fayllarni och", "fayl menejer", "файлы", "files")
        c("ilovalar", "sys.app.email", "Pochta", "pochtani och", "email yoz", "почта", "email")
        c("ilovalar", "sys.app.music", "Musiqa qo'yish", "{} qo'shig'ini qo'y", "{} ni eshittir", "musiqa qo'y {}", "включи музыку {}", slot = Slot.TEXT)
        c("ilovalar", "sys.app.youtube", "YouTube'da qidirish", "youtubeda {} qidir", "{} videosini qo'y", slot = Slot.TEXT)

        // ---------- Aloqa ----------
        c("aloqa", "sys.call.contact", "Qo'ng'iroq qilish", "{} ga qo'ng'iroq qil", "{} ga tel qil", "{} ga zvonit", "позвони {}", "call {}", slot = Slot.CONTACT, risk = Risk.HIGH, needs = setOf(Need.CONTACTS))
        c("aloqa", "sys.call.number", "Raqamga qo'ng'iroq", "{} raqamiga qo'ng'iroq", "{} ni ter", slot = Slot.NUMBER, risk = Risk.HIGH)
        c("aloqa", "sys.sms.contact", "SMS tayyorlash", "{} ga sms yoz", "{} ga xabar yoz", "напиши смс {}", slot = Slot.CONTACT, risk = Risk.MEDIUM, needs = setOf(Need.CONTACTS))
        c("aloqa", "sys.share.text", "Matnni ulashish", "{} ni ulash", "{} ni jo'nat", "поделись {}", slot = Slot.TEXT, risk = Risk.MEDIUM)

        // ---------- Vaqt: budilnik, taymer, eslatma ----------
        c("vaqt", "sys.alarm.set", "Budilnik qo'yish", "soat {} ga budilnik qo'y", "{} da uyg'ot", "budilnik {}", "разбуди в {}", "alarm {}", slot = Slot.TIME)
        c("vaqt", "sys.timer.set", "Taymer", "{} ga taymer qo'y", "taymer {}", "{} dan keyin signal", "таймер {}", "timer {}", slot = Slot.DURATION)
        c("vaqt", "sys.reminder.set", "Eslatma", "{} eslat", "eslatib qo'y {}", "напомни {}", "remind me {}", slot = Slot.TEXT)
        c("vaqt", "sys.reminder.list", "Eslatmalar ro'yxati", "eslatmalarim", "nimalarni eslatishing kerak", "мои напоминания")
        c("vaqt", "sys.note.add", "Yozib qo'yish (qayd)", "qayd qil {}", "yozib qo'y {}", "zametka {}", "заметка {}", slot = Slot.TEXT)
        c("vaqt", "sys.note.read", "Qaydlarni o'qish", "qaydlarimni o'qi", "nimalarni yozib qo'ydim")
        c("vaqt", "sys.calendar.add", "Tadbir qo'shish", "kalendarga {} qo'sh", "uchrashuv {}", slot = Slot.TEXT)

        // ---------- Xarita ----------
        c("xarita", "sys.map.search", "Xaritada topish", "{} xaritada", "{} qayerda", "{} ni xaritada ko'rsat", "где {}", slot = Slot.PLACE)
        c("xarita", "sys.map.navigate", "Yo'l ko'rsatish", "{} ga yo'l", "{} ga olib bor", "{} ga qanday boraman", "маршрут до {}", "navigate to {}", slot = Slot.PLACE)
        c("xarita", "sys.map.nearby", "Yaqin atrofda", "yaqin atrofda {}", "eng yaqin {}", "рядом {}", slot = Slot.PLACE)
        c("xarita", "sys.map.where", "Men qayerdaman", "men qayerdaman", "joylashuvim", "где я")

        // ---------- Pegasus o'zi ----------
        c("pegasus", "peg.wake.on", "Doimiy tinglash", "doim tingla", "doimiy rejim", "har doim eshit")
        c("pegasus", "peg.wake.off", "Doimiy tinglashni o'chirish", "tinglashni to'xtat", "doimiy rejimni o'chir")
        c("pegasus", "peg.everywhere.on", "Hamma joyda ishlash", "hamma joyda ishla", "fonda ishla", "ilova yopiq bo'lsa ham ishla")
        c("pegasus", "peg.everywhere.off", "Fonda ishlashni o'chirish", "fonda ishlama", "fon rejimini o'chir")
        c("pegasus", "peg.speak.faster", "Tezroq gapirish", "tezroq gapir", "говори быстрее")
        c("pegasus", "peg.speak.slower", "Sekinroq gapirish", "sekinroq gapir", "говори медленнее")
        c("pegasus", "peg.quiet", "Javobni ovozsiz", "ovoz chiqarmay javob ber", "jim javob ber")
        c("pegasus", "peg.loud", "Javobni ovozli", "ovoz bilan javob ber")
        c("pegasus", "peg.teach", "Yangi buyruq o'rgatish", "yangi buyruq", "buyruq o'rgat", "seni o'rgataman", "новая команда")
        c("pegasus", "peg.forget", "Oxirgi o'rganganini unutish", "buni unut", "oxirgi o'rganganingni unut", "забудь")
        c("pegasus", "peg.count", "Nechta buyruq bilasan", "nechta buyruq bilasan", "qancha buyruq bor")
        c("pegasus", "peg.cancel", "Bekor qilish", "bekor qil", "kerakmas", "отмена", "cancel")
    }

    val builtins: List<CommandDef> get() = list
}

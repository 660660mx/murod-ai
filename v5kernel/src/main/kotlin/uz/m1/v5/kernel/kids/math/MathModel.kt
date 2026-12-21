package uz.m1.v5.kernel.kids.math

/**
 * VIRTUAL MATH WORLD 3D — o'yin modeli. 5 olam, 20 mini-o'yin, har savol deterministik (urug' bilan) yasaladi:
 * ID, to'g'ri javob, ruxsat etilgan javoblar, tushuntirish, maslahat zinapoyasi va xato turlari bilan.
 * Matematik to'g'rilikni faqat [Validator] tekshiradi — hech narsa taxmin qilinmaydi.
 */
enum class World(val title: String, val emoji: String, val color: Int, val blurb: String) {
    NUMBERS("Sonlar olami", "🔢", 0xFF3FA9F5.toInt(), "Sonlarni topish, tartiblash, taqqoslash va yig'ish"),
    ARITHMETIC("Amallar shahri", "🏙️", 0xFFFF8A3D.toInt(), "Qo'shish, ayirish, ko'paytirish, bo'lish"),
    GEOMETRY("Geometriya olami", "🔷", 0xFF7C5CFF.toInt(), "Shakllar, jismlar, simmetriya, qurish"),
    LOGIC("Mantiq labirinti", "🧩", 0xFF2EC27E.toInt(), "Labirint, ketma-ketlik, xatoni topish, detektiv"),
    LIFE("Hayotiy matematika", "🛒", 0xFFE5484D.toInt(), "O'lchov, vaqt, do'kon, qurilish"),
}

enum class Topic(val title: String) {
    COUNTING("Sanash va sonlarni tanish"), PLACE_VALUE("Birlik, o'nlik, yuzlik"), COMPARE("Taqqoslash"),
    ADD("Qo'shish"), SUB("Ayirish"), MUL("Ko'paytirish"), DIV("Bo'lish"), FRACTION("Kasrlar"), PERCENT("Foizlar"),
    EQUATION("Oddiy tenglamalar"), SEQUENCE("Ketma-ketlik"), SHAPES2D("Tekis shakllar"), SHAPES3D("Hajmli jismlar"),
    SYMMETRY("Simmetriya"), SPATIAL("Fazoviy tasavvur"), LOGIC("Mantiq"), MEASURE("O'lchov birliklari"), TIME("Vaqt"),
    MONEY("Pul va hisob"), AREA("Yuza, perimetr, hajm"),
}

/** Javob qanday beriladi: variant tanlash, qurish (+1/+10/+100 yoki soat strelkasi), son aytish. */
enum class Kind { CHOOSE, BUILD }

/** Javob joylari ko'rinishi: polda disk, darvoza (labirint), ko'prik plitasi. */
enum class PadStyle { DISK, GATE, TILE }

enum class GameId(val num: Int, val world: World, val title: String, val intro: String, val topic: Topic, val emoji: String) {
    HUNT(1, World.NUMBERS, "Sonlarni ovlash", "Xonada sonlar paydo bo'ladi. Aytilgan sonni topib, ustiga boring.", Topic.COUNTING, "🎯"),
    BRIDGE(2, World.NUMBERS, "Sonlar ko'prigi", "Ko'prikda bitta plita yo'q. Qaysi son yetishmayapti?", Topic.SEQUENCE, "🌉"),
    COMPARE(3, World.NUMBERS, "Katta va kichik", "Sonlarni taqqoslang: kattasi yoki kichigi qaysi?", Topic.COMPARE, "⚖️"),
    BUILDER(4, World.NUMBERS, "Sonlar quruvchisi", "Bloklardan sonni yig'ing: kubik — 1, tayoqcha — 10, plita — 100.", Topic.PLACE_VALUE, "🧱"),
    ADD_TOWN(5, World.ARITHMETIC, "Qo'shish shaharchasi", "Ikki guruh birlashadi. Jami nechta bo'ldi?", Topic.ADD, "🏘️"),
    SUB_FIELD(6, World.ARITHMETIC, "Ayirish maydoni", "Ba'zilari ketdi. Nechtasi qoldi?", Topic.SUB, "🎈"),
    MUL_TOWERS(7, World.ARITHMETIC, "Ko'paytirish minoralari", "Har minorada teng qavatlar. Jami nechta?", Topic.MUL, "🗼"),
    DIV_LAB(8, World.ARITHMETIC, "Bo'lish laboratoriyasi", "Narsalarni teng guruhlarga bo'ling.", Topic.DIV, "🧪"),
    SHAPE_HUNT(9, World.GEOMETRY, "Shakllar ovchisi", "Kerakli shaklni toping.", Topic.SHAPES2D, "🔺"),
    SOLIDS(10, World.GEOMETRY, "3D shakllar fabrikasi", "Kub, shar, silindr, konus — jismlarni o'rganing.", Topic.SHAPES3D, "🏭"),
    SYMMETRY(11, World.GEOMETRY, "Simmetriya oynasi", "Oynaning narigi yarmi qanday bo'lishi kerak?", Topic.SYMMETRY, "🪞"),
    GEO_BUILD(12, World.GEOMETRY, "Geometrik quruvchi", "Shakllardan quring va sanang.", Topic.SPATIAL, "🏗️"),
    MAZE(13, World.LOGIC, "Mantiqiy labirint", "To'g'ri javobli eshikdan o'ting — labirintdan chiqing.", Topic.LOGIC, "🌀"),
    PATTERN(14, World.LOGIC, "Ketma-ketlikni davom ettir", "Keyingisi qaysi?", Topic.SEQUENCE, "🔁"),
    FIND_ERROR(15, World.LOGIC, "Xatoni top", "Bittasi noto'g'ri. Qaysi?", Topic.LOGIC, "🔍"),
    DETECTIVE(16, World.LOGIC, "Matematik detektiv", "Iz-dalillarni o'qing va yagona sonni toping.", Topic.LOGIC, "🕵️"),
    MEASURE(17, World.LIFE, "O'lchov ustaxonasi", "Chizg'ich bilan o'lchang, birliklarni o'rganing.", Topic.MEASURE, "📏"),
    TIME(18, World.LIFE, "Vaqt sayohati", "Soatni o'qing va strelkalarni qo'ying.", Topic.TIME, "⏰"),
    SHOP(19, World.LIFE, "Virtual do'kon", "Narxlarni qo'shing, qaytimni hisoblang. Pul — faqat o'yinda.", Topic.MONEY, "🛒"),
    CONSTRUCT(20, World.LIFE, "Matematik qurilish maydoni", "Yuza, perimetr va hajmni hisoblab quring.", Topic.AREA, "🏠");

    val code get() = "%02d".format(num)

    companion object {
        fun of(world: World) = entries.filter { it.world == world }
        fun byNum(n: Int) = entries.first { it.num == n }
    }
}

/** Xato turlari: o'qituvchi shu bo'yicha tushuntiradi, ota-ona hisobotida ko'rinadi. */
enum class ErrorType(val title: String) {
    OFF_BY_ONE("Bittaga adashish"),
    COUNT_SKIP("Sanashda tashlab ketish"),
    WRONG_OP("Boshqa amalni bajarish"),
    PLACE_VALUE("O'nlik va birlikni almashtirish"),
    CARRY("O'nlikka o'tishni unutish"),
    BORROW("O'nlikdan olishni unutish"),
    TABLE_FACT("Ko'paytirish jadvalidagi qo'shni javob"),
    REMAINDER("Qoldiqni hisobga olmaslik"),
    COMPARE_FLIP("Katta va kichikni almashtirish"),
    WRONG_STEP("Qadamni noto'g'ri topish"),
    SHAPE_CONFUSION("Shakllarni adashtirish"),
    PROPERTY("Xususiyatni noto'g'ri sanash"),
    MIRROR("Akslantirish o'rniga ko'chirish"),
    OFFSET("Chizg'ichni noldan boshlamaslik"),
    UNIT("Birliklarni adashtirish"),
    CLOCK_HANDS("Soat strelkalarini almashtirish"),
    CLOCK_HOUR("Soat strelkasini noto'g'ri o'qish"),
    CHANGE("Qaytimni noto'g'ri hisoblash"),
    MISREAD("To'g'ri yozuvni xato deb o'ylash"),
    CLUE("Shartlardan birini tekshirmaslik"),
    AREA_PERIM("Yuza va perimetrni adashtirish"),
    ORDER("Amallar tartibini buzish"),
    PERCENT("Foizni oddiy son deb olish"),
    OTHER("Boshqa xato"),
}

/** Sahnadagi narsa turi (3D mesh). TILE_* — tik turgan yassi shakl, TEXT — hajmli raqam/belgilar, LABEL — so'zli taxtacha. */
enum class Shape {
    CUBE, SPHERE, CYLINDER, CONE, PYRAMID, PRISM, HEXPRISM, STAR,
    TILE_CIRCLE, TILE_SQUARE, TILE_TRIANGLE, TILE_RECT, TILE_PENTAGON, TILE_HEXAGON, TILE_RHOMBUS, TILE_STAR, TILE_RTRI,
    TEXT, LABEL, CLOCK, RULER, BAR, GRID, UNIT, ROD10, FLAT100, COIN, NOTE,
    FRUIT, BOTTLE, GIFT, BALL, HOUSE, TREE, FLAG, BRICK,
}

/** Narsa sahnada qanday ishtirok etadi. */
enum class Role { NORMAL, REMOVED, REVEAL, SLOT }

/**
 * Sahna narsasi. Koordinata — sahna markaziga nisbatan metr (x o'ngga, y yuqoriga, z bolaga qarab).
 * [s] — asosiy o'lcham (m), [sx]/[sy]/[sz] — qo'shimcha cho'zish. [a]/[b] — shaklga xos qiymat
 * (soat: soat va daqiqa; chizg'ich: sm; plita: tekislikdagi burilish). [group] — guruh (rang/animatsiya uchun).
 */
data class Item(
    val shape: Shape,
    val x: Float, val y: Float, val z: Float,
    val s: Float = 0.12f,
    val color: Int = Pal.BLUE,
    val text: String = "",
    val sx: Float = 1f, val sy: Float = 1f, val sz: Float = 1f,
    val rotY: Float = 0f,
    val a: Float = 0f, val b: Float = 0f,
    val spin: Boolean = false,
    val role: Role = Role.NORMAL,
    val group: Int = 0,
)

/** Javob varianti: qiymat (tekshiruv uchun), yozuv (ko'rsatish/ovoz) va ixtiyoriy 3D ko'rinish (javob joyi ustida). */
data class Option(val value: Int, val label: String, val items: List<Item> = emptyList(), val speech: String = label)

/** Qurish rejimi: boshlang'ich qiymat, tugmalar (qadam, yozuv), chegaralar. [clock] — qiymat daqiqada (soat strelkasi). */
data class Build(val start: Int, val steps: List<Pair<Int, String>>, val min: Int, val max: Int, val clock: Boolean = false) {
    fun apply(v: Int, step: Int): Int {
        if (!clock) return (v + step).coerceIn(min, max)
        return ((v + step) % 720 + 720) % 720
    }
}

/** Detektiv iz-dalili: tekshirsa bo'ladigan shart. */
data class Clue(val kind: ClueKind, val n: Int = 0) {
    fun holds(x: Int): Boolean = when (kind) {
        ClueKind.EVEN -> x % 2 == 0
        ClueKind.ODD -> x % 2 != 0
        ClueKind.GREATER -> x > n
        ClueKind.LESS -> x < n
        ClueKind.DIVISIBLE -> n != 0 && x % n == 0
        ClueKind.DIGIT_SUM -> x.toString().sumOf { it - '0' } == n
        ClueKind.TENS -> (x / 10) % 10 == n
        ClueKind.ONES -> x % 10 == n
        ClueKind.DIGITS -> x.toString().length == n
    }

    val text: String get() = when (kind) {
        ClueKind.EVEN -> "Men juft sonman"
        ClueKind.ODD -> "Men toq sonman"
        ClueKind.GREATER -> "Men $n dan kattaman"
        ClueKind.LESS -> "Men $n dan kichikman"
        ClueKind.DIVISIBLE -> "Men $n ga qoldiqsiz bo'linaman"
        ClueKind.DIGIT_SUM -> "Raqamlarim yig'indisi $n"
        ClueKind.TENS -> "O'nliklar xonamda $n"
        ClueKind.ONES -> "Birliklar xonamda $n"
        ClueKind.DIGITS -> "Men $n xonali sonman"
    }
}

enum class ClueKind { EVEN, ODD, GREATER, LESS, DIVISIBLE, DIGIT_SUM, TENS, ONES, DIGITS }

/**
 * Savol. [answer] — to'g'ri javob qiymati, [accepted] — qabul qilinadigan barcha qiymatlar (masalan 3:00 va 15:00).
 * [valueIsIndex] — qiymat son emas (variant raqami, rang yoki shakl kodi): ovozda "uchinchi" yoki yozuvi ("qizil") aytiladi.
 * [errors] — har noto'g'ri variant qaysi xatoni bildiradi. [hints] — javobni aytmasdan, qadam-baqadam.
 */
data class Question(
    val id: String,
    val game: GameId,
    val level: Int,
    val topic: Topic,
    val text: String,
    val speech: String,
    val answer: Int,
    val options: List<Option>,
    val scene: List<Item>,
    val explanation: String,
    val hints: List<String>,
    val accepted: Set<Int> = setOf(answer),
    val errors: Map<Int, ErrorType> = emptyMap(),
    val kind: Kind = Kind.CHOOSE,
    val build: Build? = null,
    val padStyle: PadStyle = PadStyle.DISK,
    val valueIsIndex: Boolean = false,
    val clues: List<Clue> = emptyList(),
) {
    val answerLabel: String get() = options.firstOrNull { it.value == answer }?.label ?: if (build?.clock == true) Clock.label(answer) else answer.toString()
}

/** Bolalarga qulay, ko'zni charchatmaydigan ranglar. */
object Pal {
    val RED = 0xFFE5484D.toInt(); val ORANGE = 0xFFFF8A3D.toInt(); val YELLOW = 0xFFFFC53D.toInt(); val GREEN = 0xFF2EC27E.toInt()
    val TEAL = 0xFF12B5B0.toInt(); val BLUE = 0xFF3FA9F5.toInt(); val INDIGO = 0xFF5B6CFF.toInt(); val PURPLE = 0xFF9B5CFF.toInt()
    val PINK = 0xFFFF6FB1.toInt(); val BROWN = 0xFFA8693C.toInt(); val WHITE = 0xFFF4F6FA.toInt(); val GREY = 0xFF9AA3B2.toInt()
    val DARK = 0xFF2A3142.toInt(); val GOLD = 0xFFF2B33D.toInt(); val SILVER = 0xFFC9D1DC.toInt(); val WOOD = 0xFFC8924F.toInt()
    val ALL = intArrayOf(RED, ORANGE, YELLOW, GREEN, TEAL, BLUE, PURPLE, PINK)
    val NAMES = listOf("qizil", "to'q sariq", "sariq", "yashil", "moviy", "ko'k", "binafsha", "pushti")
    fun name(c: Int) = NAMES.getOrElse(ALL.indexOf(c)) { "rang" }
}

/** Soat qiymati — 0:00 dan beri daqiqa (12 soatlik). */
object Clock {
    fun label(min: Int): String {
        val m = ((min % 720) + 720) % 720
        val h = m / 60; val mm = m % 60
        return "${if (h == 0) 12 else h}:${"%02d".format(mm)}"
    }

    fun speech(min: Int): String {
        val m = ((min % 720) + 720) % 720
        val h = m / 60; val mm = m % 60
        val hh = if (h == 0) 12 else h
        return when (mm) {
            0 -> "soat ${MathWords.words(hh)}"
            30 -> "${MathWords.words(hh)} yarim"
            else -> "soat ${MathWords.words(hh)} dan ${MathWords.words(mm)} daqiqa o'tdi"
        }
    }

    /** Soat strelkasi holati (0..12, kasr bilan) va daqiqa strelkasi (0..60). */
    fun hands(min: Int): Pair<Float, Float> {
        val m = ((min % 720) + 720) % 720
        return (m / 60f) to (m % 60).toFloat()
    }
}

/** Shakllar haqida ma'lumot: nomi, burchaklari, yoqlari, simmetriya o'qlari — savollar va tushuntirishlar uchun. */
object Shapes {
    val FLAT = listOf(Shape.TILE_CIRCLE, Shape.TILE_SQUARE, Shape.TILE_TRIANGLE, Shape.TILE_RECT, Shape.TILE_PENTAGON, Shape.TILE_HEXAGON, Shape.TILE_RHOMBUS, Shape.TILE_STAR)
    val SOLID = listOf(Shape.CUBE, Shape.SPHERE, Shape.CYLINDER, Shape.CONE, Shape.PYRAMID, Shape.PRISM)

    fun name(s: Shape): String = when (s) {
        Shape.TILE_CIRCLE -> "doira"; Shape.TILE_SQUARE -> "kvadrat"; Shape.TILE_TRIANGLE -> "uchburchak"
        Shape.TILE_RECT -> "to'g'ri to'rtburchak"; Shape.TILE_PENTAGON -> "beshburchak"; Shape.TILE_HEXAGON -> "oltiburchak"
        Shape.TILE_RHOMBUS -> "romb"; Shape.TILE_STAR -> "yulduz"; Shape.TILE_RTRI -> "to'g'ri burchakli uchburchak"
        Shape.CUBE -> "kub"; Shape.SPHERE -> "shar"; Shape.CYLINDER -> "silindr"; Shape.CONE -> "konus"
        Shape.PYRAMID -> "piramida"; Shape.PRISM -> "prizma"; Shape.HEXPRISM -> "olti yoqli prizma"; Shape.STAR -> "yulduz"
        else -> s.name.lowercase()
    }

    /** Tekis shakl burchaklari (= tomonlari) soni; doira — 0, yulduz — 10. */
    fun corners(s: Shape): Int = when (s) {
        Shape.TILE_CIRCLE -> 0; Shape.TILE_TRIANGLE, Shape.TILE_RTRI -> 3; Shape.TILE_SQUARE, Shape.TILE_RECT, Shape.TILE_RHOMBUS -> 4
        Shape.TILE_PENTAGON -> 5; Shape.TILE_HEXAGON -> 6; Shape.TILE_STAR -> 10; else -> 0
    }

    /** Simmetriya o'qlari soni (doira cheksiz — so'ralmaydi). */
    fun axes(s: Shape): Int = when (s) {
        Shape.TILE_SQUARE -> 4; Shape.TILE_RECT, Shape.TILE_RHOMBUS -> 2; Shape.TILE_TRIANGLE -> 3
        Shape.TILE_PENTAGON -> 5; Shape.TILE_HEXAGON -> 6; Shape.TILE_STAR -> 5; Shape.TILE_RTRI -> 1; else -> 0
    }

    /** Ko'pyoqlilar: (yoqlar, uchlar, qirralar). Eyler: Y − Q + U = 2. */
    fun polyhedron(s: Shape): Triple<Int, Int, Int>? = when (s) {
        Shape.CUBE -> Triple(6, 8, 12); Shape.PYRAMID -> Triple(5, 5, 8); Shape.PRISM -> Triple(5, 6, 9); Shape.HEXPRISM -> Triple(8, 12, 18)
        else -> null
    }
}

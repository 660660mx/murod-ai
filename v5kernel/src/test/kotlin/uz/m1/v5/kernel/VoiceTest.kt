package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.voice.CommandParser
import uz.m1.v5.kernel.voice.Intent
import uz.m1.v5.kernel.voice.UzText

class VoiceTest {
    private val p = CommandParser()

    /** Haqiqiy gapirish uslubidagi iboralar: qo'shimchalar, apostrof turlari, kirill, kichik xatolar. */
    private val corpus = listOf(
        "bosh sahifaga o't" to Intent.HOME, "Pegasus, bosh sahifa" to Intent.HOME, "uyga" to Intent.HOME,
        "orqaga" to Intent.BACK, "ortga qayt" to Intent.BACK,
        "laboratoriyani och" to Intent.OPEN_LAB, "kuzatuvni ko'rsat" to Intent.OPEN_LAB, "laboratorya" to Intent.OPEN_LAB,
        "bosish sinovini och" to Intent.OPEN_CLICK_TEST, "bosish testi" to Intent.OPEN_CLICK_TEST,
        "derazani och" to Intent.OPEN_PARALLAX, "parallaks" to Intent.OPEN_PARALLAX,
        "buyruqlar ro'yxatini ko'rsat" to Intent.OPEN_PEGASUS,
        "qo'l boshqaruvini yoq" to Intent.HAND_ON, "qoʻlni yoq" to Intent.HAND_ON, "qo‘lni o‘chir" to Intent.HAND_OFF,
        "diagnostikani ko'rsat" to Intent.DIAG_SHOW, "diagnostkani yashir" to Intent.DIAG_HIDE,
        "markazla" to Intent.RECENTER,
        "soat necha bo'ldi" to Intent.TIME, "pegasus soat nechа" to Intent.TIME, "vaqt" to Intent.TIME,
        "bugun nechanchi" to Intent.DATE, "sana" to Intent.DATE,
        "nima qila olasan" to Intent.HELP, "yordam" to Intent.HELP, "sen kimsan" to Intent.WHO, "kim san" to Intent.WHO,
        "qaytar" to Intent.REPEAT, "rahmat" to Intent.STOP, "to'xta" to Intent.STOP,
        "diktovka" to Intent.DICTATE_START, "yozib ol" to Intent.DICTATE_START, "yozishni boshla" to Intent.DICTATE_START,
        "diktovkani to'xtat" to Intent.DICTATE_STOP, "yozishni tugat" to Intent.DICTATE_STOP,
        "salom dunyo deb yoz" to Intent.TYPE, "matnni tozala" to Intent.CLEAR, "hammasini o'chir" to Intent.CLEAR,
        "yubor" to Intent.ENTER,
        "ovozni baland qil" to Intent.VOLUME_UP, "ovozni ko'tar" to Intent.VOLUME_UP, "ovozni pasaytir" to Intent.VOLUME_DOWN,
        "tovushni kamaytir" to Intent.VOLUME_DOWN, "ovozni o'chir" to Intent.MUTE, "ovozsiz" to Intent.MUTE,
        "brauzerni och" to Intent.OPEN_BROWSER, "mushuk videolarini qidir" to Intent.SEARCH,
        "youtube'da qo'shiq qidir" to Intent.SEARCH, "youtube och" to Intent.OPEN_SITE, "instagramni och" to Intent.OPEN_SITE,
        "ютубни оч" to Intent.OPEN_SITE, "kun.uz ga kir" to Intent.OPEN_SITE, "YouTube" to Intent.OPEN_SITE,
        "pastga" to Intent.SCROLL_DOWN, "tepaga" to Intent.SCROLL_UP, "yuqoriga chiq" to Intent.SCROLL_UP,
        "birinchi videoni bos" to Intent.CLICK, "yangi oyna" to Intent.NEW_TAB, "oynani yop" to Intent.CLOSE_TAB,
        "pauza" to Intent.PAUSE, "to'xtat" to Intent.PAUSE, "davom et" to Intent.PLAY, "ijro et" to Intent.PLAY,
        "o'n soniya oldinga" to Intent.SEEK_FORWARD, "30 soniya orqaga" to Intent.SEEK_BACK,
        "keyingi" to Intent.NEXT, "oldingi video" to Intent.PREVIOUS, "to'liq ekran" to Intent.FULLSCREEN,
        "o'yinlar" to Intent.GAMES, "shaxmatni och" to Intent.OPEN_GAME, "tennis o'ynaymiz" to Intent.OPEN_GAME,
        "do'stlar" to Intent.FRIENDS, "alini chaqir" to Intent.INVITE, "do'stimni taklif qil" to Intent.INVITE,
    )

    @Test fun corpusAccuracy() {
        val wrong = corpus.filter { (s, want) -> p.parse(s).intent != want }
            .map { (s, want) -> "\"$s\": ${p.parse(s).intent} (kutilgan $want)" }
        val acc = 100f * (corpus.size - wrong.size) / corpus.size
        println("Buyruq aniqligi: $acc% (${corpus.size} ibora)")
        wrong.forEach { println("  xato $it") }
        assertTrue("aniqlik $acc%: $wrong", acc >= 97f)
    }

    @Test fun slotsAreExtracted() {
        assertEquals("salom dunyo", p.parse("salom dunyo deb yoz").text)
        assertEquals("mushuk videolari", p.parse("mushuk videolarini qidir").text)
        val yt = p.parse("youtube'da qo'shiq qidir")
        assertEquals("qo'shiq", yt.text)
        assertEquals("https://m.youtube.com", yt.site)
        assertEquals("https://www.instagram.com", p.parse("instagramni och").text)
        assertEquals("shaxmat", p.parse("shaxmatni och").text)
        assertEquals(10, p.parse("o'n soniya oldinga").number)
        assertEquals(30, p.parse("30 soniya orqaga").number)
        assertEquals(25, p.parse("yigirma besh").let { UzText.number(UzText.tokens("yigirma besh")) })
    }

    @Test fun gibberishIsUnknown() {
        for (s in listOf("", "hmm", "qizil olma shirin", "ertaga yomg'ir yog'adimi")) {
            assertEquals(s, Intent.UNKNOWN, p.parse(s).intent)
        }
    }

    @Test fun normalization() {
        assertEquals("o'zbekiston", UzText.normalize("Oʻzbekiston!"))
        assertEquals("qo'l", UzText.normalize("ҚЎЛ"))
        assertEquals("kun.uz ga", UzText.normalize("kun.uz ga."))
    }

    @Test fun wakeWordStripped() {
        val (woke, rest) = p.stripWake(UzText.tokens("Pegasus, soat necha"))
        assertTrue(woke)
        assertEquals(listOf("soat", "necha"), rest)
    }
}

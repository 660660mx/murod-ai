package uz.m1.core.games

/**
 * O'yinlar katalogi: sonidan ko'ra sifati muhim. Har birida besh bosqich, bot va tarmoqdagi haqiqiy raqib.
 * Nomlar va dunyolar o'zimizniki.
 */
object Catalog {
    private const val TAP = "Ko‘rsatib chimchilang yoki barmoq bilan bosing: eng yaqin nishon o‘zi tanlanadi."
    private const val AIM = "Qo‘l bilan nishonni yo‘naltiring, u raqibga o‘zi yopishadi. Chimchilab tursangiz o‘q uziladi."

    val all: List<GameDef> = ArrayList<GameDef>().apply {
        fun g(id: Int, gen: Genre, icon: String, name: String, about: String, control: String, rules: String, stages: String, net: Net = Net.SCORE, seats: IntRange = 1..1, make: (GameDef) -> StageGame) { add(GameDef(id, name, gen, icon, about, control, rules, stages.split("|"), net, seats, 1000, make)) }
        val T = Net.TURN
        g(1, Genre.BOARD, "♟", "Shaxmat", "Farzinsiz raqibdan usta darajagacha, do‘st bilan ham.", TAP, "Donani bosing, yashil katakni tanlang. Yoki ushlab tortib qo‘ying.", "Raqib farzinsiz|Raqib ruxsiz|O‘rta raqib|Kuchli raqib|10 daqiqalik final", T, 2..2) { GridTable(it, true) }
        g(2, Genre.BOARD, "⚫", "Shashka", "Rus shashkasi: majburiy urish, uchar damka.", TAP, "Urish majburiy, damka istalgan masofaga yuradi.", "Raqibda kam dona|Oson raqib|O‘rta raqib|Kuchli raqib|10 daqiqalik final", T, 2..2) { GridTable(it, false) }
        g(3, Genre.SPORT, "🎾", "Tennis", "Uch xil qoplamali maydonda tennis.", "Qo‘lni suring: o‘yinchi yuguradi va uradi. Qo‘l turgan tomonga to‘p ketadi. Chimchilash — kuchli zarba.", "Belgilangan ochkoga birinchi yeting. Do‘st bilan — yuzma-yuz, bitta maydonda.", "Mashq|Sopol maydon|O‘t maydon|Kuchli raqib|Katta final", Net.LIVE, 1..2) { NetSport(it, 1) }
        g(4, Genre.SPORT, "⚽", "Futbol: penalti", "Tepasiz va darvozani qo‘lingiz bilan qo‘riqlaysiz.", "Zarba: nishonni ko‘rsating, chimchilab kuch yig‘ing, qo‘yib yuboring. Himoya: qo‘llaringizni to‘p yo‘liga olib boring.", "Navbat bilan besh zarba, ko‘p gol urgan yutadi. Do‘st bilan — biri tepadi, biri qo‘riqlaydi.", "Hovli|Maktab kubogi|Shahar ligasi|Derbi|Katta final", Net.LIVE, 1..2) { Penalty(it) }
        g(5, Genre.SHOOTER, "🎯", "Konter: 5×5", "Jamoaviy taktik otishma, raqib — kompyuter yoki do‘stlar.", AIM, "Jamoangiz 5 talik ustunlikka erishsa, g‘alaba. Sheriklar ham otadi.", "Poligon|Qizil kon|Tungi ko‘cha|Sahro bazasi|Final jangi") { Shooter(it, Fire.TEAM) }
        g(6, Genre.SHOOTER, "📷", "Kamera konter", "Xonangiz ustida uchayotgan energiya dronlari. Odamlar hech qachon nishon emas.", AIM + " Ikki ochiq kaftni oldinga tutsangiz — qalqon.", "Dronlarni yo‘q qiling, sharlarini qalqon bilan qaytaring. Do‘st bilan — Reality Strike: uning golografik avatariga 5 marta tegsangiz, g‘alaba.", "Birinchi dron|Juft dron|Tez dronlar|Dron to‘dasi|Bosh dron", Net.LIVE, 1..2) { Shooter(it, Fire.DRONES) }
        g(8, Genre.SHOOTER, "🕶️", "Konter AR", "Xonangizda yurib, burilib o‘ynaysiz: animatsiyali skelet jangchilar har tomondan chiqadi.", "Xona rejimida telefonni qaratgan joyingizga o‘q uziladi: ekranga bosing yoki chimchilang. Yuring va egiling — energiya o‘qlaridan chap bering. ARCore bo‘lmasa, qo‘lni ekran chetiga olib borib buriling.", "Yolg‘iz: barcha skeletlarni yo‘q qiling. Do‘stlar bilan (2–6 kishi, ikki jamoa): har kim kiyimiga o‘z belgisini taqadi, raqib belgisiga 3 marta tegsangiz u 4 soniya muzlaydi; 10 ta muzlatish — g‘alaba. Belgisiz odamga o‘q tegmaydi.", "Birinchi to‘lqin|Jangchilar keldi|Qurshov|Kechki hujum|Skelet sarkarda", Net.LIVE, 1..6) { ArStrike(it) }
        g(9, Genre.SPORT, "🥅", "Futbol AR", "Darvoza va to‘p xonangizning polida: tepasiz va tanangiz bilan qo‘riqlaysiz.", "Tepish: to‘pdan yuqoriga suring — chap/o‘ng yo‘nalish, balandlik va kuch surishdan. Qo‘riqlash: to‘p sizga uchadi, telefonni ushlagan holda chetga qadam tashlang yoki egiling. ARCore bo‘lmasa, qo‘l bilan ko‘rsatasiz.", "Navbat bilan 5 tadan zarba. Do‘st bilan — biri tepadi, biri o‘z xonasida qo‘riqlaydi.", "Hovli|Maktab|Shahar|Derbi|Final", Net.LIVE, 1..2) { ArFootball(it) }
        g(10, Genre.SPORT, "🚕", "Shahar haydovchisi", "Taksida shahar bo‘ylab: yo‘lovchini olib, vaqtida manzilga yetkazing. Ko‘chalar, svetofor va yo‘l harakati bor.", "Bitta barmoq: qaysi tomonga bossangiz, o‘sha yoqqa buriladi va yuradi; pastki chiziq — tormoz/orqaga. Ikki barmoq: chapda surish — rul, o‘ngda bosish — gaz. Qo‘l: chapga-o‘ngga — rul, chimchilash — gaz. Menyuda kabina ko‘rinishi.", "Bosqichdagi barcha yo‘lovchini yetkazing. Shikast 100% ga yetsa yoki vaqt tugasa — yutqazasiz.", "Birinchi smena|Tungi yo‘lovchilar|Tirbandlik|Yarim tun|Katta shahar") { CityDrive(it) }
        g(7, Genre.KIDS, "🧮", "Matematika", "Bolalar uchun: sanashdan ko‘paytirishgacha, bot yoki do‘st bilan poyga.", "Katta javob tugmasini barmoq bilan bosing yoki qo‘lni ko‘rsatib chimchilang.", "10 ta to‘g‘ri javobni raqibdan oldin bering. Do‘stlar bilan — 4 kishigacha jonli poyga.", "Sanash|Qo‘shish|Ayirish|Ko‘paytirish|Aralash poyga", Net.LIVE, 1..4) { KidsMath(it) }
    }
    private val byId = all.associateBy { it.id }
    fun of(id: Int) = byId[id]
    fun ofKey(key: String) = key.removePrefix("g").toIntOrNull()?.let { byId[it] }
    /** Nom yoki tavsif bo'yicha qidiruv; tutuq belgilari farqi hisobga olinmaydi. */
    fun find(q: String, genre: Genre? = null, net: Net? = null): List<GameDef> { fun n(s: String) = s.lowercase().replace(Regex("[‘’ʻ'`]"), "")
        val k = n(q.trim()); return all.filter { (genre == null || it.genre == genre) && (net == null || it.net == net) && (k.isEmpty() || k in n(it.name) || k in n(it.about) || k in n(it.genre.title)) } }
}

package com.murodai.app.games

/** X-O (krestiki-noliki): mukammal minimax raqib. Sof mantiq — unit-test qilinadi. */
object TicTacToe {
    val lines = listOf(
        intArrayOf(0, 1, 2), intArrayOf(3, 4, 5), intArrayOf(6, 7, 8),
        intArrayOf(0, 3, 6), intArrayOf(1, 4, 7), intArrayOf(2, 5, 8),
        intArrayOf(0, 4, 8), intArrayOf(2, 4, 6),
    )

    /** ' ' bo'sh, 'X', 'O'. Qaytaradi: 'X' / 'O' g'olib, 'D' durang, null davom etmoqda. */
    fun winner(b: CharArray): Char? {
        for (l in lines) if (b[l[0]] != ' ' && b[l[0]] == b[l[1]] && b[l[1]] == b[l[2]]) return b[l[0]]
        return if (b.none { it == ' ' }) 'D' else null
    }

    fun winningLine(b: CharArray): IntArray? = lines.firstOrNull { b[it[0]] != ' ' && b[it[0]] == b[it[1]] && b[it[1]] == b[it[2]] }

    /** level: 0 oson (tasodifiy), 1 o'rta (ba'zan xato), 2 yengilmas. */
    fun bestMove(b: CharArray, me: Char, level: Int = 2, rnd: java.util.Random = java.util.Random()): Int {
        val free = b.indices.filter { b[it] == ' ' }
        require(free.isNotEmpty()) { "Bo'sh katak yo'q" }
        if (level == 0 || (level == 1 && rnd.nextInt(100) < 35)) return free[rnd.nextInt(free.size)]
        val opp = if (me == 'X') 'O' else 'X'
        var best = -1; var bestScore = Int.MIN_VALUE
        for (i in free) {
            b[i] = me
            val s = minimax(b, false, me, opp, 0)
            b[i] = ' '
            if (s > bestScore) { bestScore = s; best = i }
        }
        return best
    }

    private fun minimax(b: CharArray, myTurn: Boolean, me: Char, opp: Char, depth: Int): Int {
        when (winner(b)) { me -> return 10 - depth; opp -> return depth - 10; 'D' -> return 0 }
        var best = if (myTurn) Int.MIN_VALUE else Int.MAX_VALUE
        for (i in b.indices) if (b[i] == ' ') {
            b[i] = if (myTurn) me else opp
            val s = minimax(b, !myTurn, me, opp, depth + 1)
            b[i] = ' '
            best = if (myTurn) maxOf(best, s) else minOf(best, s)
        }
        return best
    }
}

/** AI o'yin ustasi bilan o'ynaladigan o'yinlar: boshlang'ich buyruq agentga yuboriladi. */
data class GameMode(val id: String, val emoji: String, val title: String, val subtitle: String, val starter: String)

object GameModes {
    val all = listOf(
        GameMode("invent", "✨", "Yangi o'yin o'ylab top", "AI siz bilan birga noyob o'yin ixtiro qiladi",
            "Keling, birga butunlay yangi o'yin o'ylab topamiz! 3 ta qisqa g'oya taklif qil (har biri 1-2 jumla), men tanlayman, keyin qoidalarni tushuntirib o'ynashni boshlaymiz."),
        GameMode("20q", "❓", "20 savol", "AI biror narsani o'ylaydi, siz topasiz",
            "20 savol o'ynaymiz: sen biror narsani (hayvon, buyum yoki mashhur joy) o'yla, men \"ha/yo'q\" savollar beraman. Hisobni yuritib bor. Tayyor bo'lsang \"O'yladim!\" de."),
        GameMode("riddle", "🧩", "Topishmoqlar", "Mantiqiy topishmoq va jumboqlar",
            "Menga qiziqarli topishmoq ayt (o'zbekcha). Javobni darhol aytma — men taxmin qilay, kerak bo'lsa ishora ber. Ochkolarni hisobla."),
        GameMode("chain", "🔗", "So'z zanjiri", "Oxirgi harfdan yangi so'z",
            "So'z zanjiri o'ynaymiz: oldingi so'zning oxirgi harfi bilan boshlanadigan o'zbekcha ot aytamiz, takrorlash mumkin emas. Sen boshla."),
        GameMode("quiz", "🏆", "Viktorina", "Bilimingizni sinang, ochko yig'ing",
            "Menga 10 savollik viktorina o'tkaz (umumiy bilim, aralash mavzular). Har safar bitta savol va 4 variant ber, javobimdan keyin to'g'risini ayt va hisobni yurit."),
        GameMode("story", "📖", "Birga hikoya", "Navbatma-navbat sarguzasht yozamiz",
            "Interaktiv sarguzasht o'yini boshla: menga vaziyatni tasvirla va 3 ta tanlov ber. Men tanlaganimdan keyin hikoyani davom ettir. Kerak bo'lsa show_screen bilan sahna rasmini SVG qilib chiz."),
        GameMode("english", "🇬🇧", "English word game", "Ingliz tilida so'z o'yini",
            "Let's play an English word game for my level: give me a word in Uzbek, I translate it to English. Keep score and make it harder as I improve."),
        GameMode("html", "🕹", "AI menga o'yin yasasin", "AI HTML o'yin yaratib ekranda ochadi",
            "Menga bitta faylli HTML5 canvas o'yin yaratib ber (sensorli boshqaruv, hisob, qayta boshlash tugmasi). Uni show_screen asbobi bilan darhol AI ekranida ko'rsat, keyin qoidalarini qisqa tushuntir."),
    )
}

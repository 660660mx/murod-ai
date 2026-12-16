package uz.m1.core.games

/** Yuzta o'yin katalogi. Nomlar va dunyolar o'zimizniki; har o'yinda besh bosqich bor. */
object Catalog {
    private const val RUN = "Qo‘lni chapga-o‘ngga suring — yo‘lak almashadi. Yuqoriga siltash — sakrash, pastga — sirpanish."
    private const val AIM = "Qo‘l bilan nishonni yo‘naltiring, u raqibga o‘zi yopishadi. Chimchilab tursangiz o‘q uziladi."
    private const val RIDE = "Gaz avtomatik. Bitta qo‘lni chapga-o‘ngga suring yoki ikki qo‘lda rul tuting. Chimchilash — tezlanish, ikki ochiq kaft — tormoz."
    private const val HIT = "Havoga musht uring — qahramon uradi. Ikki qo‘lni yuz oldiga olib himoyalaning, yonga siljib chap bering. Chimchilash — kuchli zarba."
    private const val WALK = "Qo‘l qaysi tomonga surilsa, qahramon o‘sha yoqqa yuradi va yaqin raqibni o‘zi uradi. Chimchilash — maxsus kuch."
    private const val FLY = "Kema qo‘l ortidan uchadi, o‘q o‘zi otiladi. Chimchilash — kuchli zarba."
    private const val CARD = "Kartani ko‘rsatib chimchilang yoki ustiga bosing. Yurish mumkin bo‘lgan kartalar ko‘tarilib turadi."
    private const val PUSH = "O‘z qal’angizni chimchilab ushlang va nishonga torting: askarlarning yarmi yo‘lga chiqadi."
    private const val BUILD = "Yer katagini bosing, pastdan binoni tanlang. Binoni qayta bossangiz kattalashtirish chiqadi."
    private const val TAP = "Ko‘rsatib chimchilang yoki barmoq bilan bosing: eng yaqin nishon o‘zi tanlanadi."

    val all: List<GameDef> = ArrayList<GameDef>().apply {
        fun g(id: Int, gen: Genre, icon: String, name: String, about: String, control: String, rules: String, stages: String, net: Net = Net.SCORE, seats: IntRange = 1..1, make: (GameDef) -> StageGame) { add(GameDef(id, name, gen, icon, about, control, rules, stages.split("|"), net, seats, 1000, make)) }
        val A = Genre.ADVENTURE
        g(1, A, "⚔️", "Soya qilichi", "Yashirin ustalar maydonida qilich dueli.", HIT, "Raqib jonini tugating. U qizarib ogohlantirsa, himoyalaning yoki chap bering.", "Ustoz darsi|Bog‘dagi duel|Tungi ko‘prik|Niqobli usta|Soyalar hukmdori", Net.LIVE, 2..2) { Fight(it, FightRules(4, Kit.SWORD, arena = 0)) }
        g(2, A, "🏃", "Tomlar chopqiri", "Shahar tomlarida to‘xtovsiz parkur.", RUN, "Marragacha yetib boring. Uch marta urilsangiz, yugurish tugaydi.", "Birinchi sakrash|Bog‘ yo‘lagi|Qumli tomlar|Neon kecha|Osmono‘par yo‘li") { Runner(it, 5) }
        g(3, A, "🔑", "Qadimiy maqbara", "Ortingizdan ulkan tosh dumalayapti.", RUN, "Toshdan qochib, tuzoqlardan o‘ting va tangalarni yig‘ing.", "Kirish yo‘lagi|Mash’alalar zali|Cho‘l dahlizi|Arrali yo‘lak|Fir’avn xazinasi") { Runner(it, 4) }
        g(4, A, "🌲", "Changalzor yo‘li", "Qalin o‘rmon, jarliklar va ag‘darilgan daraxtlar.", RUN, "To‘siqlardan oshib, marraga yeting.", "So‘qmoq|Quyoshli yalanglik|Qalin o‘rmon|Qizil qoyalar|G‘or chiqishi") { Runner(it, 2) }
        g(5, A, "🏴‍☠️", "Qaroqchidan qochish", "Yog‘och ko‘prik va kemalar bo‘ylab qochish.", RUN, "Suvga tushib ketmang, sandiqlarga urilmang.", "Port|Yashil orol|Kechki iskala|Quturgan dengiz|Kema tumshug‘i") { Runner(it, 3) }
        g(6, A, "🐉", "Ajdar sayohati", "Ajdar ustida osmon jangi.", FLY, "Barcha to‘lqinlarni yo‘q qiling, so‘nggida katta ajdar kutadi.", "Birinchi parvoz|Olovli g‘or|Qizil osmon|Yulduzlar orasida|Ajdarlar podshosi") { Flight(it, 2) }
        g(7, A, "🦸", "Qahramon chopqir", "Tezlik oshib boradigan jasur yugurish.", RUN, "Tanga yig‘ing, chaqmoq magnitni yoqadi.", "Mashq|Sohil|Qizg‘ish vodiy|Qorong‘i g‘or|Afsona yo‘li") { Runner(it, 1) }
        g(8, A, "🎯", "Maxluq ovchisi", "O‘rmondagi maxluqlarni izlab toping.", WALK, "Belgilangan miqdorda maxluqni yenging, keyin boshliq chiqadi.", "Birinchi ov|Cho‘l izlari|Oltin vodiy|Tungi ov|Bahaybat maxluq") { Quest(it, QuestRules(3, hunt = true, biome = 0)) }
        g(9, A, "✈️", "Osmon jangchisi", "Tog‘lar va shaharlar ustida havo jangi.", FLY, "To‘lqinlarni qaytaring, sovg‘alar qurolni kuchaytiradi.", "Tog‘ ustida|Shafaq|Sahro osmoni|Tungi shahar|Havo qal’asi") { Flight(it, 1) }
        g(10, A, "🚁", "Qutqaruv vazifasi", "Asirlarni topib, xavfsiz olib chiqing.", WALK, "Yashil halqadagi odamlarga yetib boring. Hammasi qutqarilsa, boshliq chiqadi.", "Kichik qishloq|Qizil vodiy|Orol|Tungi shahar chekkasi|Oxirgi asir") { Quest(it, QuestRules(0, rescue = true, biome = 0, boss = 3)) }

        val B = Genre.SHOOTER
        g(11, B, "🎯", "Beshga besh", "Jamoaviy taktik otishma.", AIM, "Jamoangiz 5 talik ustunlikka erishsa, g‘alaba. Sheriklar ham otadi.", "Poligon|Qizil kon|Tungi ko‘cha|Sahro bazasi|Final jangi") { Shooter(it, Fire.TEAM) }
        g(12, B, "🔥", "Zamonaviy otryad", "Pana joylardan chiqayotgan raqiblarga qarshi.", AIM, "Belgilangan sonli raqibni yo‘q qiling.", "Yashil vodiy|Kon|Shahar|Qum bo‘roni|Qo‘mondonlik") { Shooter(it, Fire.SQUAD) }
        g(13, B, "🏆", "Yuz jangchi", "Yuz kishidan faqat bittasi qoladi.", AIM, "Maydon torayadi, raqiblar kamayadi. Oxirgacha omon qoling.", "Qo‘nish|Kichik doira|Tungi hudud|Cho‘l doirasi|Oxirgi o‘nlik") { Shooter(it, Fire.ROYALE) }
        g(14, B, "🎯", "Uzoq nishon", "Durbinli miltiq bilan aniq otish.", "Nishonni qo‘l bilan toping va bir marta chimchilang: har chimchilash — bitta o‘q.", "O‘q kam, har biri hisobda.", "Tog‘ yonbag‘ri|Qoyalar|Tomlar|Sahro|Harakatdagi nishon") { Shooter(it, Fire.SNIPER) }
        g(15, B, "🧟", "Zombi qamali", "To‘xtovsiz kelayotgan zombilar.", AIM, "Yaqin kelgani zarar yetkazadi: avval eng yaqinini oting.", "Birinchi kecha|Bo‘sh ko‘cha|G‘or og‘zi|Qora shahar|Bahaybat zombi") { Shooter(it, Fire.ZOMBIE) }
        g(16, B, "🎪", "Tez tir", "50 soniyalik nishon otish musobaqasi.", "Doirani ko‘rsatib chimchilang. Harakat tez bo‘lsa, ko‘p ochko.", "Qizil doirani oting, ko‘kiga tegmang.", "Katta nishonlar|Ikki rang|Siljiydigan nishon|Tez nishon|Chempion") { Shooter(it, Fire.TARGETS) }
        g(17, B, "🛡️", "Maxsus guruh", "Garovdagilarni qutqarish operatsiyasi.", AIM, "Qurolli raqibni oting, oq kiyimli odamlarga tegmang.", "Mashg‘ulot|Ombor|Tungi bino|Sahro lageri|Bosh qarorgoh") { Shooter(it, Fire.HOSTAGE) }
        g(18, B, "🏰", "Hudud jangi", "Belgilangan joyni vaqt tugaguncha ushlab turing.", AIM, "Baza foizi nolga tushmasin.", "Tepalik|Ko‘prik|Maydon|Vohadagi post|Oxirgi chiziq") { Shooter(it, Fire.HOLD) }
        g(19, B, "🤖", "Mex jangi", "Ulkan robot ichida ikki qurol bilan jang.", AIM, "Robotlarning zarbasi sekin, ammo og‘ir.", "Sinov maydoni|Qizil sayyora|Oy bazasi|Qorong‘i shaxta|Titan") { Shooter(it, Fire.MECH) }
        g(20, B, "🚀", "Koinot posti", "Begona mavjudotlardan stansiyani himoya qilish.", AIM, "Vaqt tugaguncha bazani saqlang.", "Birinchi signal|Qizil ufq|Orbita|Sukunat|Ona kema") { Shooter(it, Fire.DEFEND) }

        val C = Genre.RACE
        g(21, C, "🚗", "Katta poyga", "Zamonaviy trassada kuchli raqiblar.", RIDE, "Belgilangan o‘rinda marraga yeting.", "Tog‘ halqasi|Shafaq yo‘li|Yomg‘irli shahar|Sahro trassasi|Final", Net.LIVE, 1..16) { Race(it, RaceRules(0, 60f)) }
        g(22, C, "🔥", "Drift ustasi", "Burilishda sirpanib ochko yig‘ing.", RIDE, "Katta burchakda burilish ochko beradi, devorga urilsangiz yo‘qoladi.", "Keng burilish|Serpantin|Ho‘l asfalt|Qumli yo‘l|Drift qiroli", Net.LIVE, 1..16) { Race(it, RaceRules(0, 46f, .62f, width = 9f, drift = true)) }
        g(23, C, "🌙", "Ko‘cha poygachisi", "Mashinalar orasidan o‘tib ketish.", RIDE, "Oddiy mashinalarga urilmang, raqiblarni ortda qoldiring.", "Shahar chekkasi|Kechki yo‘l|Neon prospekt|Sohil yo‘li|Tungi qirol", Net.LIVE, 1..16) { Race(it, RaceRules(0, 54f, traffic = true, width = 7.6f)) }
        g(24, C, "🏎️", "Formula halqasi", "Eng tez bolidlar.", RIDE, "Tezlik juda yuqori: burilishdan oldin yo‘naltiring.", "Sinov davrasi|Qizil halqa|Tungi Gran-pri|Sahro halqasi|Chempionat", Net.LIVE, 1..16) { Race(it, RaceRules(2, 84f, 1.25f)) }
        g(25, C, "🏍️", "Moto Gran-pri", "Sport mototsikllarda keskin poyga.", RIDE, "Burilishda mototsikl egiladi, tor joydan o‘tish mumkin.", "Birinchi start|Tog‘ dovoni|Tungi halqa|Issiq yo‘l|Final", Net.LIVE, 1..16) { Race(it, RaceRules(1, 64f, 1.15f)) }
        g(26, C, "🎁", "Kart bayrami", "Sovg‘ali quvnoq kartlar.", RIDE, "Sovg‘alar tezlik beradi, to‘siqlar sekinlashtiradi.", "Bog‘|Shirin yo‘l|Tungi park|Qum saroyi|Kart kubogi", Net.LIVE, 1..16) { Race(it, RaceRules(2, 40f, 1.2f, .62f, bonus = true)) }
        g(27, C, "🌵", "Yo‘lsiz sinov", "Tepalik, tosh va loy.", RIDE, "Toshlardan qoching, tepaliklarda tezlikni saqlang.", "Tepaliklar|Quruq vodiy|Qizil qoya|Katta qum|Dovon", Net.LIVE, 1..16) { Race(it, RaceRules(3, 44f, .85f, .82f, rough = 1f, width = 8f)) }
        g(28, C, "🚓", "Politsiya quvgini", "Sirena ovozi ostida qochish.", RIDE, "Vaqt tugaguncha tutilmang, mashinalarga urilmang.", "Birinchi sirena|Trassa|Tungi shahar|Sahro yo‘li|Katta quvgin") { Race(it, RaceRules(0, 58f, traffic = true, police = true, width = 8f)) }
        g(29, C, "🚴", "Velopoyga", "Yo‘l velosipedida musobaqa.", RIDE, "Qisqa masofa, zich guruh. Tezlanishni oxiriga asrang.", "Bog‘ yo‘li|Tepalik|Kechki shahar|Sohil|Marra spurti", Net.LIVE, 1..16) { Race(it, RaceRules(1, 22f, 1.3f, .80f, width = 5f, pedal = true)) }
        g(30, C, "🛻", "Maxluq yuk mashinasi", "Ulkan g‘ildirakli mashinalar arenasi.", RIDE, "To‘siqlarni ezib o‘ting va birinchi bo‘ling.", "Mashq|Loyli halqa|Tungi shou|Katta tramplin|Arena qiroli", Net.LIVE, 1..16) { Race(it, RaceRules(3, 40f, .8f, 1.1f, rough = .6f, wild = true, width = 9f)) }

        val D = Genre.SPORT
        g(31, D, "⚽", "Futbol: penalti", "Tepasiz va darvozani qo‘lingiz bilan qo‘riqlaysiz.", "Zarba: nishonni ko‘rsating, chimchilab kuch yig‘ing, qo‘yib yuboring. Himoya: qo‘llaringizni to‘p yo‘liga olib boring.", "Navbat bilan besh zarba, ko‘p gol urgan yutadi.", "Hovli|Maktab kubogi|Shahar ligasi|Derbi|Katta final") { Penalty(it) }
        g(32, D, "🏀", "Uchlik ustasi", "60 soniyada iloji boricha ko‘p to‘p tushiring.", "Chimchilab kuch yig‘ing, ko‘rsatkich yashil chiziqda bo‘lganda qo‘yib yuboring.", "Ketma-ket tushsa, ochko oshadi.", "Yaqin otish|O‘rta masofa|Himoyachi|Siljiydigan halqa|Final") { Hoops(it) }
        g(33, D, "🏐", "Voleybol", "Sohil va zal voleyboli.", "Qo‘lni chapga-o‘ngga suring: o‘yinchi yuguradi va to‘pni o‘zi uradi. Chimchilab tursangiz — kuchli zarba.", "To‘p sizning maydonga tushmasin.", "Sohil|Zal|Shahar kubogi|Kuchli jamoa|Final") { NetSport(it, 0) }
        g(34, D, "🎾", "Tennis arenasi", "Uch xil maydonda tennis.", "Qo‘lni suring: o‘yinchi yuguradi va uradi. Qo‘l turgan tomonga to‘p ketadi. Chimchilash — kuchli zarba.", "Belgilangan ochkoga birinchi yeting.", "Mashq|Sopol maydon|O‘t maydon|Kuchli raqib|Katta dubulg‘a") { NetSport(it, 1) }
        g(35, D, "⛳", "Golf dunyosi", "Uch chuqurli mini-golf.", "Qo‘l bilan yo‘nalishni tanlang, chimchilab kuch yig‘ing, qo‘yib yuboring.", "Me’yordan kam zarbada tugating. Suv — qo‘shimcha zarba.", "Yashil dala|Qumli yo‘l|Ko‘l bo‘yi|Devorlar|Ustalar kubogi") { Golf(it) }
        g(36, D, "🥊", "Boks mashqi", "Birinchi shaxsdan boks ringi.", HIT, "Nokaut yoki ikki raund yutish kerak. Yaxshi jismoniy mashq.", "Murabbiy|Yangi raqib|Shahar ringi|Chempionlikka da’vogar|Kamar jangi", Net.LIVE, 2..2) { Fight(it, FightRules(0, first = true, arena = 1)) }
        g(37, D, "🤼", "Kurash arenasi", "Gilamda kuchlilar bellashuvi.", HIT, "Ketma-ket hujum bilan raqibni holdan toydiring, kuchli zarba uni yiqitadi.", "Mashg‘ulot|Viloyat|Poytaxt|Polvon|Bosh sovrin", Net.LIVE, 2..2) { Fight(it, FightRules(0, grapple = true, arena = 3)) }
        g(38, D, "🏒", "Muz xokkeyi", "Muz ustida tez xokkey.", "Tayoq — qo‘lingizning o‘zi: shaybani urish uchun qo‘lni suring.", "Belgilangan golga birinchi yeting.", "Hovuz|Kichik arena|Tungi o‘yin|Kuchli jamoa|Kubok") { Hockey(it) }
        g(39, D, "⚾", "Beysbol", "Uchib kelgan to‘pni uzoqqa uring.", "To‘p yetib kelganda qo‘lni siltang yoki chimchilang.", "Halqa yashil bo‘lganda urish eng uzoqqa ketadi.", "Sekin to‘p|Egri to‘p|Aldamchi to‘p|Tez to‘p|Final") { Batting(it, 0) }
        g(40, D, "🏏", "Kriket", "Yerdan sakragan to‘pni qaytaring.", "To‘p yetib kelganda qo‘lni siltang yoki chimchilang.", "Uzoq zarba olti ochko beradi.", "Mashq|Dala o‘yini|Shahar ligasi|Tezkor otuvchi|Final") { Batting(it, 1) }

        val E = Genre.STRATEGY
        g(41, E, "🏰", "Qal’alar jangi", "Qal’alarni egallab, xaritani zabt eting.", PUSH, "Hamma raqib qal’asi sizniki bo‘lsa, g‘alaba.", "Ikki qal’a|Cho‘l|Uch qirollik|Qalqonli qal’alar|To‘rt taxt") { Conquest(it, 0) }
        g(42, E, "🌾", "Qadimiy davr", "Chodirlardan shahargacha.", BUILD, "Aholini ko‘paytiring, bosqinga tayyor turing.", "Birinchi gulxan|Voha|Kon davri|Katta bosqin|Buyuk shahar") { Builder(it, 3) }
        g(43, E, "🚀", "Yulduz koloniyalari", "Qizil sayyoradagi bazalar urushi.", PUSH, "Chaqmoqli bazalar tez askar beradi, qalqonlilar mustahkam.", "Qo‘nish|Krater|Uch koloniya|Kuchli himoya|Bosh baza") { Conquest(it, 1) }
        g(44, E, "🛡️", "Minora himoyasi", "Yo‘l bo‘ylab minoralar quring.", TAP, "Dushman qal’aga yetmasin. To‘rt xil minora, har biri uch daraja.", "O‘rmon yo‘li|Qizil vodiy|Qumlar|Tungi hujum|Olovli qo‘rg‘on") { Towers(it) }
        g(45, E, "📚", "Sivilizatsiya", "Bilim yig‘ib, davrdan davrga o‘ting.", BUILD, "Kutubxona bilim beradi, yangi davr hamma daromadni oshiradi.", "Orol qishlog‘i|Savdo|Uyg‘onish|Fan davri|Yangi dunyo") { Builder(it, 2) }
        g(46, E, "👑", "Imperiya quruvchi", "Saroy, bozor va qal’alar.", BUILD, "Bosqinlarni qaytarish uchun qal’a quring.", "Qishloq|Bozor shahri|Viloyat|Chegara|Imperiya") { Builder(it, 1) }
        g(47, E, "⚡", "Tanklar jangi", "Tezkor tank qo‘shinlari.", PUSH, "Havo hujumi raqib kuchini kesadi: u yig‘ilganda ishlating.", "Birinchi post|Sahro|Uch tomon|Zirh|Hal qiluvchi hujum") { Conquest(it, 2) }
        g(48, E, "🏠", "Shahar quruvchi", "Uylar, bog‘lar, zavodlar.", BUILD, "Kayfiyat yuqori bo‘lsa, odamlar tez ko‘chib keladi.", "Mahalla|Tuman|Sanoat|Katta shahar|Megapolis") { Builder(it, 0) }
        g(49, E, "🌙", "Koinot strategiyasi", "Sayyoralar orasida kemalar floti.", PUSH, "Uzoq sayyoraga yetguncha raqib kuchayadi: yaqinidan boshlang.", "Qo‘shni sayyora|Asteroidlar|Uch galaktika|Qalqonlar|Koinot markazi") { Conquest(it, 3) }
        g(50, E, "🎯", "Bosh qo‘mondon", "Dunyo xaritasida qo‘mondonlik.", PUSH, "Shaharlarni egallang, raketa zarbasini asrab ishlating.", "Birinchi hudud|Qit’a|Uch ittifoq|Mustahkam shaharlar|Dunyo") { Conquest(it, 4) }

        val F = Genre.CARD; val T = Net.TURN
        g(51, F, "♠", "Durak", "Eng ommabop karta o‘yini, 36 karta.", CARD, "Kattaroq karta yoki kozir bilan qaytaring. Oxirida kartasi qolgan yutqazadi. 3-bosqichdan uzatish bor.", "Ikki kishi|Aqlli raqib|Uch kishi|To‘rt kishi|Usta davrasi", T, 2..4) { CardTable(it, count = { s -> intArrayOf(2, 2, 3, 4, 4)[s] }) { s, n, r -> DurakRules(n, r, s >= 2) } }
        g(52, F, "♥", "Bura", "Uch kartali tez o‘yin.", CARD, "31 ochko yig‘ing: tuz 11, o‘nlik 10, K 4, Q 3, J 2. Bir mastdan bir nechta karta yurish mumkin.", "1 qo‘l|2 qo‘l|3 qo‘l|4 qo‘l|5 qo‘l", T, 2..2) { CardTable(it) { s, _, r -> BuraRules(r, s + 1) } }
        g(53, F, "♦", "Bir yuz sakkiz", "52 kartali, hazil kartali o‘yin.", CARD, "Mast yoki qiymat mos kelsin. J mast tanlaydi, 2 va 3 karta oldiradi, 6 yo‘nalishni buradi, A o‘tkazib yuboradi. 108 dan oshgan yutqazadi.", "Ikki kishi|Uch kishi|To‘rt kishi|Uzun o‘yin|Turnir", T, 2..4) { CardTable(it, count = { s -> intArrayOf(2, 3, 4, 4, 4)[s] }) { s, n, r -> ShedRules(1, n, r, 1 + s) } }
        g(54, F, "♣", "Bir yuz bir", "36 kartali klassik.", CARD, "Mast yoki qiymat mos kelsin. Q mast tanlaydi, 7 ikkita, 6 bitta, ♠K to‘rtta karta oldiradi, A o‘tkazadi. 101 dan oshmang.", "Ikki kishi|Uch kishi|To‘rt kishi|Uzun o‘yin|Turnir", T, 2..4) { CardTable(it, count = { s -> intArrayOf(2, 3, 4, 4, 4)[s] }) { s, n, r -> ShedRules(0, n, r, 1 + s) } }
        g(55, F, "♠", "Poker (bepul ochko)", "Xoldem, faqat virtual ochkoda.", CARD, "Ikki yopiq va besh umumiy kartadan eng yaxshi beshlik. Ochko pulga almashtirilmaydi.", "4 qo‘l|5 qo‘l|6 qo‘l|7 qo‘l|9 qo‘l", T, 2..6) { CardTable(it, count = { 4 }) { s, n, r -> PokerRules(n, r, intArrayOf(4, 5, 6, 7, 9)[s]) } }
        g(56, F, "♥", "Yigirma bir (bepul ochko)", "Dilerga qarshi, faqat virtual ochkoda.", CARD, "21 ga yaqinlashing, oshib ketmang. Ochko pulga almashtirilmaydi.", "4 qo‘l|5 qo‘l|6 qo‘l|8 qo‘l|10 qo‘l", T, 1..4) { CardTable(it, 500f, { s -> 1 + s / 2 }) { s, n, r -> BlackjackRules(n, r, intArrayOf(4, 5, 6, 8, 10)[s]) } }
        g(57, F, "♦", "Rammi", "Ketma-ket va bir xil kartalarni yig‘ing.", CARD, "Uchtadan birikma tuzing. Ortiqcha 10 va kam bo‘lsa, yopish mumkin.", "1 qo‘l|1 qo‘l, aqlli raqib|2 qo‘l|3 qo‘l|4 qo‘l", T, 2..2) { CardTable(it) { s, _, r -> RummyRules(r, intArrayOf(1, 1, 2, 3, 4)[s]) } }
        g(58, F, "♣", "Ming", "Uch kishilik savdo o‘yini, 24 karta.", CARD, "Savdoda va’da bering va bajaring. K va Q juftligi yurilganda kozir ochiladi: ♥100 ♦80 ♣60 ♠40.", "1 qo‘l|2 qo‘l|3 qo‘l|4 qo‘l|5 qo‘l", T, 3..3) { CardTable(it) { s, _, r -> ThousandRules(r, s + 1) } }
        g(59, F, "♠", "Brij", "To‘rt kishi, ikki juftlik.", CARD, "Savdoda shartnoma tuziladi, e’lonchi sherigining qo‘li ochiladi. Ikkilantirish (kontra) yo‘q.", "1 qo‘l|1 qo‘l, kuchli raqib|2 qo‘l|3 qo‘l|4 qo‘l", T, 4..4) { CardTable(it) { s, _, r -> BridgeRules(r, intArrayOf(1, 1, 2, 3, 4)[s]) } }
        g(60, F, "♥", "Preferans", "Uch kishilik, 32 karta, koloda bilan.", CARD, "6 dan 10 yurishgacha va’da bering. Ikki karta almashtiriladi. Hamma pas desa — raspasy. Hisob soddalashtirilgan.", "1 qo‘l|2 qo‘l|3 qo‘l|4 qo‘l|5 qo‘l", T, 3..3) { CardTable(it) { s, _, r -> PreferansRules(r, s + 1) } }
        g(61, F, "♦", "Belot", "Ikki juftlik, 32 karta.", CARD, "Kozir olgan jamoa yarmidan ko‘p ochko yig‘ishi shart. Kozirda J 20, 9 — 14.", "1 qo‘l|2 qo‘l|3 qo‘l|4 qo‘l|5 qo‘l", T, 4..4) { CardTable(it) { s, _, r -> BeloteRules(r, s + 1) } }
        g(62, F, "♠", "Qarg‘a", "♠ doim kozir, juftlik o‘yini.", CARD, "Nechta yurish olishingizni ayting va bajaring. Nol aytib bajarsangiz 100 ochko.", "1 qo‘l|1 qo‘l, kuchli raqib|2 qo‘l|3 qo‘l|4 qo‘l", T, 4..4) { CardTable(it) { s, _, r -> SpadesRules(r, intArrayOf(1, 1, 2, 3, 4)[s]) } }
        g(63, F, "♥", "Yuraklar", "Ochko olmaslik o‘yini.", CARD, "Har ♥ — 1, ♠Q — 13 jarima. Hammasini olsangiz, jarima raqiblarga o‘tadi.", "1 qo‘l|1 qo‘l, kuchli raqib|2 qo‘l|3 qo‘l|4 qo‘l", T, 4..4) { CardTable(it) { s, _, r -> HeartsRules(r, intArrayOf(1, 1, 2, 3, 4)[s]) } }
        g(64, F, "♣", "Dali sakkizlik", "Sakkizlik hamma narsaga tushadi.", CARD, "Mast yoki qiymat mos kelsin. 8 mast tanlaydi, 2 ikkita oldiradi, Q yo‘nalishni buradi, A o‘tkazadi.", "Ikki kishi|Uch kishi|To‘rt kishi|Uzun o‘yin|Turnir", T, 2..4) { CardTable(it, count = { s -> intArrayOf(2, 3, 4, 4, 4)[s] }) { s, n, r -> ShedRules(2, n, r, 1 + s) } }

        val G = Genre.LOGIC
        g(65, G, "♟", "Shaxmat bosqichlari", "Farzinsiz raqibdan usta darajagacha.", TAP, "Donani bosing, yashil katakni tanlang. Yoki ushlab tortib qo‘ying.", "Raqib farzinsiz|Raqib ruxsiz|O‘rta raqib|Kuchli raqib|10 daqiqalik final", T, 2..2) { GridTable(it, true) }
        g(66, G, "⚫", "Shashka bosqichlari", "Rus shashkasi.", TAP, "Urish majburiy, damka istalgan masofaga yuradi.", "Raqibda kam dona|Oson raqib|O‘rta raqib|Kuchli raqib|10 daqiqalik final", T, 2..2) { GridTable(it, false) }
        g(67, G, "🎲", "Ludo", "Soqqa tashlab, donalarni uyga olib boring.", TAP, "6 tushsa dona chiqadi va yana tashlanadi. Raqib donasiga tushsangiz, u uyiga qaytadi.", "Ikki kishi, 1 dona|Uch kishi, 2 dona|To‘rt kishi|3 dona|4 dona", T, 2..4) { LudoTable(it) }
        g(68, G, "🁫", "Domino", "Klassik 28 tosh.", TAP, "Uchlari mos tosh qo‘ying, bo‘lmasa bozordan oling.", "Ikki kishi|2 qo‘l|Uch kishi|To‘rt kishi|Turnir", T, 2..4) { DominoTable(it) }
        g(69, G, "🌈", "Ikki ming qirq sakkiz", "Bir xil sonlarni qo‘shing.", "Qo‘lni kerakli tomonga siltang yoki pastdagi strelkalarni bosing.", "Belgilangan songa yeting.", "128|256|512|1024|2048") { Merge2048(it) }
        g(70, G, "🔢", "Sudoku", "Har jumboq yagona yechimli.", TAP, "Har qator, ustun va 3×3 katakda 1–9 takrorlanmaydi. Beshta xatoga ruxsat.", "Yengil|Oson|O‘rta|Qiyin|Usta") { Sudoku(it) }
        g(71, G, "🖼️", "Rasm mozaikasi", "Aralashgan bo‘laklardan rasm yig‘ing.", "Bo‘lakni bosib, joyiga torting: ikkitasi almashadi.", "Joyiga tushgan bo‘lak qotib qoladi.", "9 bo‘lak|16 bo‘lak|36 bo‘lak|36 bo‘lak, tez|64 bo‘lak") { Mosaic(it) }
        g(72, G, "💎", "Uchta tosh", "Uchta bir xil toshni qatorga tering.", "Toshni chimchilab, qo‘shnisi tomon torting.", "To‘rttasi birga tushsa, qator-ustunni portlatadigan tosh chiqadi.", "Boshlanish|Zanjir|Oz yurish|Olti rang|Xazina") { Match3(it) }
        g(73, G, "🧩", "Shakl terish", "Bo‘laklar bilan shaklni to‘ldiring.", "Bo‘lakni chimchilab ko‘taring va joyiga qo‘yib yuboring: eng yaqin katakka o‘zi tushadi.", "Bo‘sh joy qolmasin.", "3 bo‘lak|5 bo‘lak|6 bo‘lak|8 bo‘lak|9 bo‘lak") { Blocks(it) }
        g(74, G, "🔤", "So‘z topish", "Ta’rif bo‘yicha o‘zbekcha so‘zlar.", TAP, "Harflarni tartib bilan bosing. Uchta yordam bor.", "3–4 harf|5 harfgacha|6 harfgacha|7 harfgacha|Uzun so‘zlar") { Words(it) }

        val H = Genre.ARCADE
        g(75, H, "🍉", "Meva kesar", "Havodagi mevalarni qo‘l bilan kesing.", "Qo‘lni tez harakatlantiring: chimchilash kerak emas, ikki qo‘l ham ishlaydi.", "Uchta meva tushib ketsa yoki bombaga tegsangiz, jon kamayadi.", "Bog‘|Bozor|Tez qo‘l|Bombalar|Usta tig‘") { Slice(it) }
        g(76, H, "🧱", "G‘isht sindirish", "To‘p bilan devorni buzing.", "Taxtacha qo‘l ortidan o‘zi yuradi.", "To‘pni tushirib yubormang, sovg‘alarni ushlang.", "Devor|Teshikli devor|Piramida|Temir g‘isht|Qo‘rg‘on") { Bricks(it) }
        g(77, H, "🔨", "Yer qazar ovi", "Uyasidan chiqqanini uring.", TAP, "Oltini uch ochko. Qora bombaga tegmang.", "Sekin|Tezroq|O‘n ikki uya|Bombalar|Chaqqon qo‘l") { Whack(it) }
        g(78, H, "👾", "Osmon bosqini", "Qator bo‘lib tushayotgan begonalar.", FLY, "Ular pastga tushmasdan yo‘q qiling.", "Birinchi qator|Ikki qator|Tez qator|Otishma|Ona kema") { Flight(it, 3) }
        g(79, H, "🟡", "Nuqta labirinti", "Labirintdagi hamma nuqtani yig‘ing.", "Qo‘l qaysi tomonga surilsa, o‘sha yoqqa yuradi.", "Katta nuqtadan keyin ruhlarni o‘zingiz quvasiz.", "Bir ruh|Ikki ruh|Tez yo‘lak|Uch ruh|To‘rt ruh") { Maze(it) }
        g(80, H, "🟦", "Bloklar minorasi", "Tushayotgan bloklardan to‘liq qator tering.", "Blok qo‘l ortidan yuradi. Chimchilash — burish, pastga siltash — tushirish.", "Belgilangan qatorni yig‘ing.", "4 qator|8 qator|12 qator|Teshikli poydevor|20 qator") { Stack(it) }
        g(81, H, "🐸", "Yo‘ldan o‘tish", "Mashinalar va daryodan o‘tib uyga yeting.", "Siltash yoki chimchilash — sakrash. Yonga siltash — yonga.", "Suvda faqat yog‘och ustida turish mumkin.", "Qishloq yo‘li|Daryo|Katta yo‘l|Tez oqim|Shahar") { Crossing(it) }
        g(82, H, "🎈", "Shar otish", "Bir xil rangdagi uchta sharni birlashtiring.", "Qo‘l bilan mo‘ljallang, chimchilasangiz otiladi.", "Uzilib qolgan sharlar ham tushadi. Chiziqqa yetkazmang.", "3 rang|4 rang|Tushuvchi shift|5 rang|Zich devor") { Bubbles(it) }

        val I = Genre.RPG
        g(83, I, "🐉", "Ajdar ritsari", "Zirhli ritsar uch kalitni izlaydi.", WALK, "Uchta kalit topilsa, ajdar qo‘riqchisi chiqadi.", "O‘rmon|Qizil vodiy|Oltin dala|Tungi yo‘l|Ajdar uyasi") { Quest(it, QuestRules(1, biome = 0)) }
        g(84, I, "🧙", "Sehrgar izlanishi", "Uzoqdan sehr otadigan qahramon.", WALK, "Raqibga yaqin borish shart emas: sehr uzoqdan yetadi.", "Shogird|Cho‘l|Sehrli bog‘|Tungi minora|Qora sehrgar") { Quest(it, QuestRules(2, magic = true, biome = 1, boss = 5)) }
        g(85, I, "🌵", "Yo‘qolgan orol", "Kimsasiz orolda zaxira yig‘ing.", WALK, "Yog‘och, tosh va ovqat yig‘ing. Keyin orol qo‘riqchisi chiqadi.", "Qirg‘oq|Ichki o‘rmon|Tungi orol|G‘or|Vulqon") { Quest(it, QuestRules(3, gather = true, biome = 2)) }
        g(86, I, "🔑", "Zindon", "Mash’alali zindon va uning sirlari.", WALK, "Kalitlarni toping, sandiqlarni oching.", "Yuqori qavat|Ikkinchi qavat|Suyaklar zali|Chuqurlik|Zindon egasi") { Quest(it, QuestRules(1, biome = 4, boss = 2)) }
        g(87, I, "🗺️", "Topshiriqlar dunyosi", "Har bosqichda yangi yurt.", WALK, "Kalitlarni toping va boshliqni yenging.", "Yashil yurt|Qizil yurt|Oltin yurt|Tungi yurt|Yer osti") { Quest(it, QuestRules(0, biome = 0, boss = 5)) }
        g(88, I, "❄️", "Sehrli yurt", "Asir olingan yurtdoshlarni qutqaring.", WALK, "Yashil halqadagilarga yetib boring.", "Bog‘|Oy nuri|G‘or|O‘rmon|Sehrli qasr") { Quest(it, QuestRules(2, magic = true, rescue = true, biome = 2, boss = 5)) }
        g(89, I, "🔥", "Omon qolish", "To‘xtovsiz hujum, cheklangan vaqt.", WALK, "Vaqt tugaguncha tirik qoling, daraja oshgan sari kuchayasiz.", "60 soniya|75 soniya|90 soniya|105 soniya|Ikki daqiqa") { Quest(it, QuestRules(3, survive = true, biome = 3)) }
        g(90, I, "🏰", "O‘rta asr qirolligi", "Qirollikni qaroqchilardan tozalang.", WALK, "Belgilangan sonli raqibni yenging, keyin ularning sardori chiqadi.", "Qishloq|Yo‘l|Bug‘doyzor|Tungi qo‘riq|Qaroqchi sardor") { Quest(it, QuestRules(1, hunt = true, biome = 0, boss = 5)) }

        val J = Genre.FIGHT; val L = Net.LIVE
        g(91, J, "🏆", "Temir musht turniri", "Uch o‘lchamli arenada jang san’ati.", HIT, "Ikki raund yutgan g‘olib.", "Saralash|Chorak final|Yarim final|Usta|Final", L, 2..2) { Fight(it, FightRules(0, arena = 0)) }
        g(92, J, "🔥", "Ko‘cha jangchilari", "Neon ko‘chalarda bellashuv.", HIT, "Ketma-ket zarba kuchni oshiradi.", "Hovli|Bozor|Tungi ko‘cha|Port|Ko‘cha qiroli", L, 2..2) { Fight(it, FightRules(0, arena = 1)) }
        g(93, J, "👾", "Maxluqlar jangi", "Shoxli maxluqlar olovli arenada.", HIT, "Og‘ir zarbalar: ogohlantirishni kuzating.", "Olov yo‘li|Tog‘|Yulduz|Qum|Maxluqlar shohi", L, 2..2) { Fight(it, FightRules(2, arena = 2)) }
        g(94, J, "🌸", "Kung-fu dueli", "Tog‘ ibodatxonasidagi ustalar.", HIT, "Chap berib, qarshi zarba bering: u kuchliroq.", "Shogird|Yosh usta|Ustoz|Tog‘ ustasi|Buyuk ustoz", L, 2..2) { Fight(it, FightRules(5, arena = 3)) }
        g(95, J, "⚔️", "Tig‘lar jangi", "Og‘ir zirh va uzun qilich.", HIT, "Zirhli raqibga qarshi himoya muhim.", "Mashq maydoni|Yulduzli maydon|Qum|Neon|Tig‘ chempioni", L, 2..2) { Fight(it, FightRules(1, Kit.SWORD, arena = 3)) }
        g(96, J, "🥷", "Nindzya jangi", "Tez va jim zarbalar.", HIT, "Raqib tez, ogohlantirish qisqa.", "Tun|G‘or|Bambukzor|Koinot|Yashirin usta", L, 2..2) { Fight(it, FightRules(4, arena = 1)) }
        g(97, J, "☀️", "Samuray dueli", "Sokin maydonda qilich dueli.", HIT, "Shoshmang: aniq qarshi zarba hal qiladi.", "Tong|Neon|Olov|Tog‘|So‘nggi samuray", L, 2..2) { Fight(it, FightRules(5, Kit.SWORD, arena = 0)) }
        g(98, J, "🤖", "Robotlar jangi", "Po‘lat robotlar arenasi.", HIT, "Kuchli zarba zirhni yoradi.", "Sinov|Sahna|Neon|Magma|Titan", L, 2..2) { Fight(it, FightRules(3, arena = 4)) }
        g(99, J, "🐉", "Ajdarlar bellashuvi", "Qanotli ajdarlar jangi.", HIT, "Qanot qoqishini kuzating — zarba yaqin.", "Qoyalar|Tog‘|Yulduz|Qizil osmon|Ajdar taxti", L, 2..2) { Fight(it, FightRules(2, dragon = true, arena = 2)) }
        g(100, J, "🏟️", "So‘nggi arena", "Ketma-ket raqiblar, bitta jon.", HIT, "Hamma raqibni ketma-ket yenging. Orada jon qisman tiklanadi.", "Uch raqib|Uch kuchli raqib|Tungi arena|Olovli arena|Afsonalar", L, 2..2) { Fight(it, FightRules(0, crowd = 2, arena = 4)) }
    }
    private val byId = all.associateBy { it.id }
    fun of(id: Int) = byId[id]
    fun ofKey(key: String) = key.removePrefix("g").toIntOrNull()?.let { byId[it] }
    /** Nom yoki tavsif bo'yicha qidiruv; tutuq belgilari farqi hisobga olinmaydi. */
    fun find(q: String, genre: Genre? = null, net: Net? = null): List<GameDef> { fun n(s: String) = s.lowercase().replace(Regex("[‘’ʻ'`]"), "")
        val k = n(q.trim()); return all.filter { (genre == null || it.genre == genre) && (net == null || it.net == net) && (k.isEmpty() || k in n(it.name) || k in n(it.about) || k in n(it.genre.title)) } }
}

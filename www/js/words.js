/* Ovozli buyruqlar lugʻati. Har bir qatorda: buyruq = aytilishi mumkin boʻlgan soʻzlar.
   Modelda yoʻq soʻzlar (valet, dama, pika) eng yaqin eshitiladigan soʻzlar bilan almashtirilgan. */
(function () {
'use strict';
const P = s => Object.fromEntries(s.trim().split('\n').map(l => { const i = l.indexOf('='); return [l.slice(0, i).trim(), l.slice(i + 1).split('|').map(x => x.trim()).filter(Boolean)]; }));
self.VWORDS = {
  uz: {
    r: [['olti', 'oltilik'], ['yetti', 'yettilik'], ['sakkiz', 'sakkizlik'], ["to'qqiz", "to'qqizlik"], ["o'n", "o'nlik"], ['valet', 'balet', 'vale', 'valent', 'salla', 'halat'], ['dama', 'gama', 'lama', 'tama', 'rama', 'xonim'], ['karol', 'qirol', 'korol'], ['tuz', 'tus']],
    s: [['pika', 'qora', "qarg'a", 'pik', 'tika', 'nika', 'mika', 'pi ka', 'ka'], ['olma', "to'pon", 'yurak', 'cherva', 'toppon'], ['chir', 'chillak', 'krest', 'xoch', 'chirva', 'chillik'], ["g'isht", "g'ishtin", "g'ishtli", 'gisht']],
    n: P(`0=nol\n1=bir|bitta\n2=ikki|ikkita\n3=uch|uchta\n4=to'rt|to'rtta\n5=besh|beshta\n6=olti|oltita\n7=yetti|yettita\n8=sakkiz|sakkizta\n9=to'qqiz|to'qqizta\n10=o'n|o'nta\n20=yigirma\n30=o'ttiz\n40=qirq\n50=ellik\n60=oltmish\n70=yetmish\n80=sakson\n90=to'qson\n100=yuz\n1000=ming\n1000000=million`),
    o: ['birinchi', 'ikkinchi', 'uchinchi', "to'rtinchi", 'beshinchi', 'oltinchi', 'yettinchi', 'sakkizinchi', "to'qqizinchi", "o'ninchi"],
    c: P(`draw=olaman|karta olaman|olay|olamiz|karta ol
pass=pas|o'tkazaman|o'tkazib yubor|men o'tdim
one=bitta qoldi|bir ta qoldi|bir dona qoldi|bitta karta qoldi|menda bitta qoldi
quick=tezkor o'yin|tez o'yin|darrov o'ynash
create=yangi o'yin|o'yin yaratish|stol ochish|xona ochish
start=boshlash|boshla|o'yinni boshla|start
cont=davom etish|davom ettir|o'yinni davom ettirish
home=bosh sahifa|bosh menyu|uyga
back=orqaga|qaytish|qayt
friends=do'stlar|do'stlarim
find=odam topish|do'st topish|qidirish
chats=chat|xabarlar|suhbatlar
groups=guruhlar|kanallar
tours=turnirlar|turnir
mktour=turnir ochish|turnir yaratish
champs=chempionat|chempionatlar
leader=reyting|statistika|natijalar
ach=yutuqlar|yutuq
mis=missiyalar|missiya|vazifalar
nextmis=keyingi missiya|missiyani boshla
items=do'kon|buyumlar
sponsors=homiylar|yulduzlar|yulduz olish
news=yangiliklar
gifts=sovg'alar|sovg'a
settings=sozlamalar|sozlama
rules=qoidalar|o'yin qoidalari
open=ochiq xonalar|ochiq stollar
priv=yopiq xona|kod bilan kirish|kod kiritish
sup=admin bilan bog'lanish|taklif yozish|shikoyat yozish
invite=do'stni chaqirish|taklif qilish|odam chaqirish|do'st chaqirish
surrender=taslim bo'laman|taslim|taslim bo'lish|o'yindan chiqish
tip=maslahat|maslahat ber
dotip=shunday qil|maslahatni bajar
mic=mikrofon|mikrofonni yoq|mikrofonni o'chir
cam=kamera|kamerani yoq|kamerani o'chir
hang=suhbatni tugatish|qo'ng'iroqni tugatish|suhbatni yakunla|trubkani qo'y
chat=yozishma|xabar yozish
music=musiqa|musiqani och|musiqani o'chir
stickers=stiker|stikerlar
sort=saralash|kartalarni saralash
again=yana o'ynash|qayta o'ynash|yana bitta
next=keyingisi|keyingi davra
ready=tayyorman|tayyor
yes=ha|xo'p|mayli|tasdiqlayman|roziman
no=yo'q|kerak emas|bekor qilish|bekor qil|yopish|yop
off=ovozni o'chir|jim bo'l|ovozli boshqaruvni o'chir
up=yuqoriga|tepaga
down=pastga|pastroq
players=kishi|kishilik|o'yinchi
cards=karta|kartadan
packs=dasta|taxlam
stake=so'm|so'mga
star=yulduz
team=jamoa|jamoaviy|juftlik|sheriklik
solo=yakka|har kim o'ziga
online=onlayn|internetda
practice=mashq|kompyuter bilan|oflayn
one1=bitta o'yin|bir davra
to108=yuz sakkiz ball|yuz sakkizga
free=tekin|bepul
clear=tozala|o'chirib tashla
enter=kirish|kir`),
    call: { y: ['alo', "ko'tar", "ko'k", 'eshitaman', "ko'taraman", 'yashil', 'javob ber', "ko'taring"], n: ['olma', "o'chir", "ko'tarma", 'qizil', 'rad et', 'keyin', "yo'q", 'kerak emas'] },
    l: P(`A=a\nB=be\nC=se|si\nD=de\nE=e|ye\nF=ef\nG=ge\nH=ha|ash\nI=i\nJ=je|jey\nK=ka\nL=el\nM=em\nN=en\nO=o\nP=pe\nQ=qu|ku\nR=er\nS=es\nT=te\nU=u\nV=ve\nW=dubl ve\nX=iks\nY=yo\nZ=ze|zed`)
  },
  ru: {
    r: [['шестёрка', 'шесть', 'шестёрку'], ['семёрка', 'семь', 'семёрку'], ['восьмёрка', 'восемь', 'восьмёрку'], ['девятка', 'девять', 'девятку'], ['десятка', 'десять', 'десятку'], ['валет', 'валета'], ['дама', 'даму', 'королева'], ['король', 'короля'], ['туз', 'туза']],
    s: [['пики', 'пика', 'пик', 'пиковая', 'пиковый', 'вини'], ['черви', 'червы', 'червей', 'сердце', 'червь', 'черва'], ['кресты', 'трефы', 'треф', 'крест', 'креста', 'крестик'], ['бубны', 'буби', 'бубен', 'бубна', 'бубновый']],
    n: P(`0=ноль\n1=один|одна\n2=два|две|двое\n3=три|трое\n4=четыре|четверо\n5=пять|пятеро\n6=шесть\n7=семь\n8=восемь\n9=девять\n10=десять\n11=одиннадцать\n12=двенадцать\n13=тринадцать\n14=четырнадцать\n15=пятнадцать\n16=шестнадцать\n17=семнадцать\n18=восемнадцать\n19=девятнадцать\n20=двадцать\n30=тридцать\n40=сорок\n50=пятьдесят\n60=шестьдесят\n70=семьдесят\n80=восемьдесят\n90=девяносто\n100=сто\n200=двести\n500=пятьсот\n1000=тысяча|тысячи|тысяч\n1000000=миллион`),
    o: ['первый', 'второй', 'третий', 'четвёртый', 'пятый', 'шестой', 'седьмой', 'восьмой', 'девятый', 'десятый'],
    c: P(`draw=беру|взять|беру карту|возьму|взять карту
pass=пас|пропускаю|пропуск
one=одна карта|последняя карта|одна осталась|осталась одна
quick=быстрая игра|играть
create=новая игра|создать стол|создать игру|создать
start=начать|старт|начать игру|поехали
cont=продолжить|продолжить игру
home=главная|домой|главное меню
back=назад|вернуться
friends=друзья|мои друзья
find=найти|поиск|найти друга
chats=чат|чаты|сообщения
groups=группы|каналы
tours=турниры|турнир
mktour=создать турнир|новый турнир
champs=чемпионат|чемпионаты
leader=рейтинг|статистика|таблица лидеров
ach=достижения
mis=миссии|задания
nextmis=следующая миссия|начать миссию
items=магазин|предметы
sponsors=звёзды|спонсоры
news=новости
gifts=подарки|подарок
settings=настройки
rules=правила
open=открытые столы|открытые комнаты
priv=закрытая комната|ввести код|вход по коду
sup=написать администратору|поддержка|жалоба
invite=пригласить|пригласить друга|позвать друга
surrender=сдаюсь|сдаться|выйти из игры
tip=подсказка|совет
dotip=сделай так|выполни совет
mic=микрофон|включи микрофон|выключи микрофон
cam=камера|включи камеру|выключи камеру
hang=закончить звонок|положить трубку|завершить звонок
chat=открой чат|переписка
music=музыка|включи музыку|выключи музыку
stickers=стикеры|стикер
sort=сортировка|отсортировать
again=ещё раз|играть ещё|заново
next=дальше|следующий раунд
ready=готов|готова|я готов
yes=да|хорошо|подтверждаю|согласен
no=нет|отмена|закрыть|не надо
off=выключи голос|не слушай|отключи голос
up=вверх|выше
down=вниз|ниже
players=игроков|игрока|человек|человека
cards=карт|карты
packs=колод|колоды|колода
stake=сум|ставка|бит
star=звёзд|звезды
team=команда|командой|пара на пару
solo=каждый сам за себя|одиночная
online=онлайн
practice=тренировка|с компьютером
one1=одна игра|один раунд
to108=до ста восьми
free=бесплатно
clear=очистить|стереть
enter=войти|вход`),
    call: { y: ['алло', 'ответить', 'ответь', 'слушаю', 'зелёный', 'возьми', 'подними', 'да'], n: ['отклонить', 'красный', 'сбросить', 'не бери', 'отмена', 'нет', 'потом'] },
    l: P(`A=а|эй\nB=бэ|би\nC=цэ|си\nD=дэ|ди\nE=е|и\nF=эф\nG=гэ|джи\nH=аш|эйч\nI=ай\nJ=джей\nK=ка|кей\nL=эль\nM=эм\nN=эн\nO=о\nP=пэ|пи\nQ=кью\nR=эр\nS=эс\nT=тэ|ти\nU=у|ю\nV=вэ|ви\nW=дабл ю\nX=икс\nY=игрек\nZ=зет`)
  },
  en: {
    r: [['six', 'sixes'], ['seven'], ['eight'], ['nine'], ['ten'], ['jack', 'jacks'], ['queen', 'lady'], ['king'], ['ace', 'eighth ace']],
    s: [['spades', 'spade'], ['hearts', 'heart'], ['clubs', 'club'], ['diamonds', 'diamond']],
    n: P(`0=zero\n1=one\n2=two\n3=three\n4=four\n5=five\n6=six\n7=seven\n8=eight\n9=nine\n10=ten\n11=eleven\n12=twelve\n13=thirteen\n14=fourteen\n15=fifteen\n16=sixteen\n17=seventeen\n18=eighteen\n19=nineteen\n20=twenty\n30=thirty\n40=forty\n50=fifty\n60=sixty\n70=seventy\n80=eighty\n90=ninety\n100=hundred\n1000=thousand\n1000000=million`),
    o: ['first', 'second', 'third', 'fourth', 'fifth', 'sixth', 'seventh', 'eighth', 'ninth', 'tenth'],
    c: P(`draw=draw|take|draw a card|take a card|pick up
pass=pass|skip my turn
one=last card|one card|one left|one card left
quick=quick game|quick play|play now
create=new game|create table|create game|create a game
start=start|start game|start the game|let's go
cont=continue|continue game|resume game
home=home|main menu|home page
back=back|go back
friends=friends|my friends
find=find people|find friends|search
chats=chat|chats|messages
groups=groups|channels
tours=tournaments|tournament
mktour=create tournament|new tournament
champs=championship|championships
leader=ranking|statistics|leader board
ach=achievements
mis=missions|mission
nextmis=next mission|start mission
items=shop|store
sponsors=stars|sponsors
news=news
gifts=gifts|gift
settings=settings
rules=rules|game rules
open=open rooms|open tables
priv=private room|enter code
sup=contact support|support
invite=invite|invite friend|invite friends|invite a friend
surrender=surrender|give up|leave game|i give up
tip=hint|advice
dotip=do it|do that
mic=microphone|turn on microphone|turn off microphone
cam=camera|turn on camera|turn off camera
hang=end call|hang up
chat=open chat|table chat
music=music|open music|stop music
stickers=stickers|sticker
sort=sort|sort cards
again=play again|once more|again
next=next|next round
ready=ready|i am ready
yes=yes|okay|confirm|i agree
no=no|cancel|close
off=stop listening|voice off|turn off voice
up=scroll up|up
down=scroll down|down
players=players|player|people
cards=cards|card
packs=packs|pack|decks|deck
stake=stake|bet|bit
star=star|stars
team=team|teams|pairs
solo=solo|every man for himself
online=online
practice=practice|with computer
one1=one game|single game|one round
to108=to one hundred eight
free=free
clear=clear|erase
enter=enter|join`),
    call: { y: ['hello', 'answer', 'green', 'accept', 'pick up', 'yes'], n: ['decline', 'red', 'reject', "don't answer", 'later', 'no'] },
    l: Object.fromEntries([...'ABCDEFGHIJKLMNOPQRSTUVWXYZ'].map(x => [x, [x.toLowerCase()]]))
  }
};
if (typeof module !== 'undefined') module.exports = self.VWORDS;
})();

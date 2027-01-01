/* Robot admin muomalasi: tanishish, yoshga, jinsga va kayfiyatga qarab gap tanlash. Matnlar 5 tilda, hammasi telefonda. Tartib: uz, ru, en, ko, de. {n} – ism */
(function () {
'use strict';
const S = STORE, L5 = () => Math.max(0, ['uz', 'ru', 'en', 'ko', 'de'].indexOf(S.set.lang)), oxir = {};
const T = {
  tong: [['Xayrli tong', 'Доброе утро', 'Good morning', '좋은 아침입니다', 'Guten Morgen']], kun: [['Xayrli kun', 'Добрый день', 'Good afternoon', '안녕하세요', 'Guten Tag']], kech: [['Xayrli kech', 'Добрый вечер', 'Good evening', '좋은 저녁입니다', 'Guten Abend']],
  salom: [
    ['{k}! Men 108 Card club robot adminiman. Avval tanishib olaylik: ismingiz nima?', '{k}! Я робот-админ клуба 108. Давайте сначала познакомимся: как вас зовут?', '{k}! I am the robot admin of 108 Card club. Let us get acquainted first: what is your name?', '{k}! 저는 108 카드 클럽의 로봇 관리자입니다. 먼저 인사부터 나눌까요? 성함이 어떻게 되세요?', '{k}! Ich bin der Roboter-Admin vom 108 Card Club. Lernen wir uns zuerst kennen: Wie heißen Sie?'],
    ['{k}, xush kelibsiz! Men robot adminman. Gaplashish oson boʻlishi uchun, sizga qanday murojaat qilay?', '{k}, добро пожаловать! Я робот-админ. Как к вам обращаться?', '{k} and welcome! I am the robot admin. How should I address you?', '{k}, 어서 오세요! 저는 로봇 관리자입니다. 어떻게 불러 드릴까요?', '{k} und willkommen! Ich bin der Roboter-Admin. Wie darf ich Sie ansprechen?']],
  tanish: [
    ['Tanishganimdan xursandman, {n}!', 'Рад знакомству, {n}!', 'Nice to meet you, {n}!', '만나서 반갑습니다, {n}님!', 'Freut mich, {n}!'],
    ['{n}, chiroyli ism ekan. Tanishganimizdan xursandman!', '{n}, красивое имя. Рад знакомству!', '{n}, what a lovely name. Pleased to meet you!', '{n}님, 멋진 이름이네요. 반갑습니다!', '{n}, ein schöner Name. Freut mich sehr!']],
  noism: [['Mayli, ism shart emas.', 'Хорошо, имя не обязательно.', 'That is fine, no name needed.', '괜찮습니다, 이름은 없어도 됩니다.', 'Kein Problem, es geht auch ohne Namen.']],
  maqsad: [
    ['Ayting-chi, bugun sizni nima qiziqtiryapti? Shoshilmang, oxirigacha eshitaman.', 'Расскажите, что вас сегодня интересует? Не торопитесь, я дослушаю до конца.', 'Tell me, what brings you here today? Take your time, I will hear you out.', '오늘은 무엇이 궁금하세요? 천천히 말씀하세요, 끝까지 듣겠습니다.', 'Was führt Sie heute her? Nehmen Sie sich Zeit, ich höre bis zum Ende zu.'],
    ['Sizga nima bilan foydam tegsin: oʻyinmi, oʻz botingizmi yoki boshqa savolmi?', 'Чем могу быть полезен: игра, свой бот или другой вопрос?', 'How can I be useful: the game, your own bot, or something else?', '무엇을 도와드릴까요? 게임, 나만의 봇, 아니면 다른 질문인가요?', 'Womit kann ich helfen: Spiel, eigener Bot oder etwas anderes?']],
  yana: [
    ['{k}, {n}! Yana koʻrishganimdan xursandman.', '{k}, {n}! Рад видеть вас снова.', '{k}, {n}! Good to see you again.', '{k}, {n}님! 다시 뵈어 반갑습니다.', '{k}, {n}! Schön, Sie wiederzusehen.'],
    ['{n}, keldingizmi! {k}. Sizni kutib turgandim.', '{n}, вы пришли! {k}. Я вас ждал.', '{n}, you are here! {k}. I was expecting you.', '{n}님, 오셨군요! {k}. 기다리고 있었습니다.', '{n}, da sind Sie ja! {k}. Ich habe Sie erwartet.'],
    ['{k}, {n}! Ishlar qalay, kayfiyat yaxshimi?', '{k}, {n}! Как дела, как настроение?', '{k}, {n}! How are you, how is your mood?', '{k}, {n}님! 잘 지내셨어요?', '{k}, {n}! Wie geht es Ihnen?']],
  mavzu: [['Oʻtgan gal «{t}» haqida gaplashgandik. Davom etamizmi yoki yangi savol bormi?', 'В прошлый раз мы говорили о «{t}». Продолжим или есть новый вопрос?', 'Last time we talked about “{t}”. Shall we go on, or is there something new?', '지난번에는 “{t}”에 대해 이야기했죠. 이어서 할까요, 아니면 새 질문이 있으세요?', 'Letztes Mal ging es um „{t}“. Machen wir weiter oder gibt es etwas Neues?']],
  /* yuz ifodasiga javob. _f – katta yoshli ayol, _m – katta yoshli erkak, _ – qolganlar */
  smile_f: [
    ['Kulish sizga juda yarashar ekan{,n}.', 'Вам очень идёт улыбка{,n}.', 'A smile really suits you{,n}.', '웃는 모습이 참 잘 어울리세요{,n}.', 'Ein Lächeln steht Ihnen sehr gut{,n}.'],
    ['Tabassumingiz bilan idora ham yorishib ketdi{,n}.', 'От вашей улыбки и в офисе стало светлее{,n}.', 'Your smile has brightened the whole office{,n}.', '미소 덕분에 사무실이 환해졌어요{,n}.', 'Ihr Lächeln macht das ganze Büro heller{,n}.']],
  smile_m: [
    ['Tabassumingiz yoqimli ekan{,n}, kayfiyat koʻtarildi.', 'Приятная у вас улыбка{,n}, сразу настроение поднялось.', 'You have a pleasant smile{,n}, it lifted my mood.', '미소가 좋으시네요{,n}. 저도 기분이 좋아졌어요.', 'Ein angenehmes Lächeln{,n}, das hebt die Stimmung.'],
    ['Kulib turganingiz yaxshi belgi{,n}. Demak, ish yurishadi.', 'Улыбаетесь{,n}, хороший знак. Значит, дело пойдёт.', 'You are smiling{,n}, a good sign. Things will go well.', '웃고 계시네요{,n}. 좋은 징조입니다.', 'Sie lächeln{,n}, ein gutes Zeichen.']],
  smile_: [['Kulib turganingiz yaxshi{,n}!', 'Хорошо, что вы улыбаетесь{,n}!', 'It is good to see you smiling{,n}!', '웃으시니 좋네요{,n}!', 'Schön, dass Sie lächeln{,n}!']],
  sad_: [
    ['Biroz gʻamgin koʻrinyapsiz{,n}. Hammasi joyidami? Xohlasangiz, avval shuni gaplashamiz.', 'Вы выглядите немного грустно{,n}. Всё в порядке? Если хотите, сначала поговорим об этом.', 'You look a little sad{,n}. Is everything all right? If you like, we can talk about that first.', '조금 슬퍼 보이세요{,n}. 괜찮으세요? 원하시면 그 이야기부터 해요.', 'Sie wirken etwas traurig{,n}. Ist alles in Ordnung? Wenn Sie mögen, reden wir zuerst darüber.'],
    ['Nega gʻamginsiz{,n}? Shoshilmaymiz, men tinglayman.', 'Почему загрустили{,n}? Не спешим, я слушаю.', 'Why so sad{,n}? No rush, I am listening.', '왜 울적하세요{,n}? 천천히 말씀하세요, 듣고 있어요.', 'Warum so bedrückt{,n}? Keine Eile, ich höre zu.']],
  wow_: [
    ['Nega hayratlanyapsiz{,n}? Men hammaga oʻxshagan oddiy robotman.', 'Чему вы удивляетесь{,n}? Я обычный робот, такой же, как все.', 'Why so surprised{,n}? I am just an ordinary robot like the others.', '왜 놀라세요{,n}? 저는 그저 평범한 로봇인걸요.', 'Warum so überrascht{,n}? Ich bin nur ein ganz gewöhnlicher Roboter.'],
    ['Hayron qoldingizmi{,n}? Qaysi joyi gʻalati tuyuldi, ayting, tushuntiraman.', 'Удивились{,n}? Скажите, что показалось странным, объясню.', 'Surprised{,n}? Tell me which part, and I will explain.', '놀라셨어요{,n}? 어느 부분인지 말씀해 주시면 설명할게요.', 'Überrascht{,n}? Sagen Sie mir, welcher Teil, ich erkläre es.']],
  frown_: [
    ['Qovogʻingiz solindi{,n}. Tushunarsiz aytdimmi? Boshqacha tushuntirib beray.', 'Вы нахмурились{,n}. Я непонятно объяснил? Скажу иначе.', 'You are frowning{,n}. Was I unclear? Let me put it another way.', '표정이 굳으셨네요{,n}. 제 설명이 어려웠나요? 다르게 말해 볼게요.', 'Sie runzeln die Stirn{,n}. War das unklar? Ich erkläre es anders.'],
    ['Oʻylanib qoldingiz{,n}. Nimasi yoqmadi, bemalol ayting.', 'Вы задумались{,n}. Скажите смело, что не понравилось.', 'You look thoughtful{,n}. Tell me freely what is bothering you.', '고민이 있으신가 봐요{,n}. 편하게 말씀하세요.', 'Sie wirken nachdenklich{,n}. Sagen Sie ruhig, was stört.']],
  shut_: [['Charchaganga oʻxshaysiz{,n}. Qisqa qilib aytaman, keyin dam oling.', 'Похоже, вы устали{,n}. Скажу коротко, а потом отдохните.', 'You seem tired{,n}. I will keep it short, then get some rest.', '피곤해 보이세요{,n}. 짧게 말씀드릴게요.', 'Sie wirken müde{,n}. Ich fasse mich kurz.']],
  turn_: [['Bemalol{,n}, ishingizni qilib oling, men kutaman.', 'Не спешите{,n}, закончите свои дела, я подожду.', 'Take your time{,n}, I will wait.', '천천히 하세요{,n}, 기다릴게요.', 'Lassen Sie sich Zeit{,n}, ich warte.']],
  rozi: [['Sizni koʻrib gaplashsam maylimi? Bitta kadr sunʼiy aqlga yuboriladi va saqlanmaydi.', 'Можно мне вас видеть при разговоре? Один кадр уйдёт искусственному интеллекту и не сохранится.', 'May I see you while we talk? One frame goes to an AI and is not stored.', '보면서 이야기해도 될까요? 사진 한 장이 AI로 전송되며 저장되지 않습니다.', 'Darf ich Sie beim Gespräch sehen? Ein Bild geht an eine KI und wird nicht gespeichert.']]
};
/* bir xil variant ketma-ket ikki marta kelmaydi */
const ol = (k, v = {}) => { const L = T[k]; if (!L) return ''; let i = Math.floor(Math.random() * L.length); if (L.length > 1 && i === oxir[k]) i = (i + 1) % L.length; oxir[k] = i; return L[i][L5()].replace('{,n}', v.n ? (L5() === 3 ? ', ' + v.n + '님' : ', ' + v.n) : '').replace(/\{(\w)\}/g, (_, a) => v[a] ?? ''); };
const vaqt = () => { const h = new Date().getHours(); return ol(h >= 4 && h < 11 ? 'tong' : h < 18 && h >= 11 ? 'kun' : 'kech'); };
/* ism: «ismim Aziza», «men Aziz», «Aziza»; savol yoki uzun gap boʻlsa – ism emas */
const IS = /(?:ismim|mening ismim|(?:^|\s)otim|меня зовут|мо[её] имя|my name is|i am|i'?m|제 이름은|저는|ich heiße|ich bin|mein name ist)\s+([\p{L}ʻʼ'’‘-]{2,20})/iu, TASH = /^(men|mening|ismim|mani|meni|bu|otim|ism|salom|assalomu|assalom|alaykum|alaykumassalom|vaalaykum|privet|zdravstvuyte|hello|hi|hey|hallo|menya|zovut|my|name|is|i|am|im|the|a|eshityapsizmi|ha|xa|da|yes|ok|xop|yoq|net|no|robot|admin|aka|opa|qalaysiz|yaxshimisiz|ich|bin|heisse|guten|tag)$/;
const ismTop = (x, nrm) => { const bosh = w => w[0].toUpperCase() + w.slice(1), m = IS.exec(x); if (m && !TASH.test(nrm(m[1]))) return bosh(m[1]); if (/[?？]/.test(x)) return ''; const W = x.trim().replace(/[.,!]/g, ' ').split(/\s+/).filter(w => w && !TASH.test(nrm(w))); return W.length === 1 && /^[\p{L}ʻʼ'’‘-]{2,18}$/u.test(W[0]) ? bosh(W[0].replace(/(man|ман)$/iu, (q, _, o) => o >= 3 && /^(men|мен)\s/iu.test(x) ? '' : q)) : ''; };
const YOQ = /(^| )(aytmayman|kerakmas|kerak emas|shart emas|sir|ne skaju|nevajno|secret|no name|yoq|net|no)( |$)/;
/* yuz → gap kaliti: maqtov faqat kattalarga, jinsi maʼlum boʻlsa moslab */
const yuz = (k, { n, yosh, jins }) => { const a = yosh >= 18 && (jins === 'f' || jins === 'm') && T[k + '_' + jins] ? k + '_' + jins : k + '_'; return ol(a, { n }); };
self.TANISH = { ol, vaqt, ismTop, yuz, YOQ, T };
})();

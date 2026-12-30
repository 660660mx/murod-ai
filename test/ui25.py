import os,sys,time
from playwright.sync_api import sync_playwright
U='http://localhost:8787/'; O='/home/claude/go108/test/shots/'; os.makedirs(O,exist_ok=True); er=[]
LEG="(()=>{const v=TABLE.V.v;if(v.turn!==v.i||v.phase!=='play')return null;const top=v.pile.at(-1),su=v.wild??E108.suitOf(top);const c=v.hand.find(c=>v.pend?(v.pend.k===7?E108.rankOf(c)===1:E108.isKS(c)):E108.rankOf(c)===6||(E108.rankOf(c)===E108.rankOf(top)&&v.wild===null)||E108.suitOf(c)===su);return c===undefined?-1:c})()"
def mk(b,nick,av,sex):
    cx=b.new_context(viewport={'width':412,'height':869},device_scale_factor=1.5,has_touch=True,is_mobile=True,permissions=['camera','microphone']); pg=cx.new_page()
    pg.on('pageerror',lambda e:er.append(nick+': '+str(e))); pg.on('console',lambda m:er.append(nick+': '+m.text[:200]) if m.type=='error' and 'accounts.google' not in m.text else None)
    pg.goto(U); pg.wait_for_selector('#nick0'); pg.evaluate("STORE.put('gd20',1);STORE.put('shr1',1);STORE.set.lang='uz';STORE.set.speed=2;STORE.save();APP.go('hello')"); pg.fill('#nick0',nick); (av<42 and pg.click('[data-g=avt] [data-v="3"]')); pg.click(f'[data-av="{av}"]'); pg.click(f'[data-g=gender] [data-v="{sex}"]'); pg.click('#adult'); 
    if nick=='Murodjon': pg.wait_for_timeout(500); pg.screenshot(path=O+'0hello.png')
    pg.click('#enter'); pg.wait_for_function('NET.ok',timeout=15000); pg.evaluate("STORE.put('eyeok',1);STORE.put('gd20',1);new MutationObserver(()=>{const b=document.querySelector('.rqd');if(b)APP.dlg()}).observe(document.querySelector('#dlg'),{childList:true})") if not __file__.endswith("14.py") else None; return pg
def bot(pg):
    if pg.evaluate("!!document.querySelector('#dlg [data-s]')"): pg.click('#dlg [data-s="1"]'); return
    if pg.evaluate("TABLE.V?.v?.hand.length===1&&!window.sd"): pg.evaluate("window.sd=1;document.querySelector('#o1').click()")
    if pg.evaluate("TABLE.V?.v?.hand.length>1"): pg.evaluate("window.sd=0")
    c=pg.evaluate("TABLE.V?.v&&TABLE.V.st==='play'?"+LEG+":null")
    if c is None: return
    if c>=0: pg.evaluate(f"document.querySelector('[data-c=\"{c}\"]')?.click();document.querySelector('[data-c=\"{c}\"]')?.click()")
    elif pg.evaluate("document.querySelector('#ps').disabled"): pg.evaluate("document.querySelector('#ac').click()")
    else: pg.evaluate("document.querySelector('#ps').click()")

# 2.2: yangi bosh sahifa, 1 bosish, avatar, oʻyinchi chempionati, telefon, robot admin qoʻngʻirogʻi, karta orqasi (360×721)
import urllib.request,json
def adm(m,**o):
    global K
    r=urllib.request.Request(U+'api/admin',data=json.dumps({'m':m,**o}).encode(),headers={'content-type':'application/json','authorization':'Bearer '+globals().get('K','')}); return json.load(urllib.request.urlopen(r))
K=adm('login',login='egasi',**{'pass':'sinov-parol-108'})['token']
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader','--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream'])
    A=mk(b,'Murodjon Admin',105,'m'); A.set_viewport_size({'width':360,'height':721}); sh=lambda n:A.screenshot(path=O+n+'.png'); W=A.wait_for_timeout; ev=A.evaluate; uid=ev('NET.me.id')
    adm('money',id=uid,bit=2345000000000,star=1234567); adm('vip',id=uid,days=30); W(500); ev("APP.go('home')"); W(1500); sh('25home')
    T=ev("[...document.querySelectorAll('.tiles.t3 button')].map(e=>e.dataset.go)"); assert T==['live','tours','friends','champs','leader','ach','items','sponsors','news','settings','life','robo'],T
    assert ev("getComputedStyle(document.querySelector('.tiles.t3')).gridTemplateColumns.split(' ').length")==3
    assert ev("[...document.querySelectorAll('img.i3')].every(i=>i.naturalWidth===144)"),'belgi yuklanmadi'
    st=ev("[...document.querySelectorAll('.tgr6 button')].map(e=>e.dataset.go||e.getAttribute('data-act')||e.outerHTML.slice(0,60))"); assert 'robo' in st and st.index('robo')==st.index('sup')+1,st
    r=ev("(()=>{const h=document.querySelector('.me h1').getBoundingClientRect(),K=[...document.querySelectorAll('.me h1>*')].map(e=>e.getBoundingClientRect());return [K.every(k=>k.right<=h.right+1),K.every((k,i)=>!i||k.left>=K[i-1].right-1)]})()"); assert all(r),('sarlavha ustma-ust',r); print('✓ bosh sahifa: 3 ustun, 3D belgilar, bot admin tepada, ism va VIP ustma-ust emas')
    ev("document.querySelector('#view').scrollTop=430"); W(400); sh('25home2'); ev("document.querySelector('#view').scrollTop=9999"); W(400); sh('25home3')
    # 1 bosish
    A.click('#nav [data-go=tez]'); A.wait_for_selector('#tzp'); A.click('[data-k=p] [data-v="4"]'); A.click('[data-k=deal] [data-v="6"]'); sh('25tez'); A.click('#dlg [data-ok]'); A.wait_for_function("TABLE.open&&TABLE.V?.v?.phase==='play'",timeout=9000); W(900); sh('25stol4'); ev("TABLE.D.send({a:'leave'})"); W(600); ev("TABLE.exit?.()"); W(1500)
    if ev('TABLE.open'): ev("document.querySelector('#gx,.gx,[data-a=home]')?.click()"); W(500)
    A.reload(); A.wait_for_function('NET.ok',timeout=15000); W(1500); t0=time.time(); A.click('#nav [data-go=tez]'); A.wait_for_function("TABLE.open&&TABLE.V?.v?.phase==='play'",timeout=9000,polling=20); d=time.time()-t0; print('✓ 1 bosish: %.2f s'%d); assert d<2.5; W(700)
    q=ev("['.ctr','#dk','#pi'].map(s=>document.querySelector(s)).filter(Boolean).map(e=>{const r=e.getBoundingClientRect();return [r.y|0,r.height|0]})"); P=ev("[...document.querySelectorAll('#ops [data-p]')].map(e=>{const r=e.getBoundingClientRect();return (r.y+r.height)|0})"); dk=ev("(()=>{const r=document.querySelector('#dk')?.getBoundingClientRect();return r&&[r.x|0,r.y|0,r.width|0,r.height|0]})()"); print('  stol',q,P,dk); assert dk[1]>=min(P)-4,'dasta raqib ustida'
    ev("TABLE.D.send({a:'leave'})"); W(1200); A.reload(); A.wait_for_function('NET.ok',timeout=15000); W(1200)
    # avatar
    ev("APP.go('avatars')"); A.wait_for_selector('[data-h24=tab]'); A.click('[data-h24=tab][data-v=my]'); W(700); sh('25av1'); A.click('[data-h24=mk]'); A.wait_for_selector('#avn'); A.fill('#avn','Doʻl oʻyinchi'); A.click('#dlg [data-pid="52"]'); A.click('#dlg [data-fel="4"]'); W(500); sh('25av2'); A.click('#dlg [data-ok]'); A.wait_for_selector('.avc'); A.click('[data-h24=purse]'); A.fill('#pwb','100000'); A.click('#dlg [data-s="1"]'); W(700); A.click('[data-h24=purse]'); A.fill('#pmb','20000'); A.click('#dlg [data-m]'); W(700); sh('25av3'); A.click('[data-h24=voice]'); A.click('#dlg [data-r=hi]'); W(1800); A.click('#dlg [data-r=hi]'); A.wait_for_selector('#dlg [data-p=hi]',timeout=9000); sh('25av4'); A.click('#dlg [data-x]'); print('✓ avatar yaratildi, hamyon, ovoz')
    B=mk(b,'Lola',3,'f'); B.set_viewport_size({'width':360,'height':721}); adm('money',id=B.evaluate('NET.me.id'),bit=100000,star=50); W(400); B.evaluate("APP.go('avatars')"); B.wait_for_selector('.avr'); B.screenshot(path=O+'25av5.png'); B.click('.avr'); B.click('#dlg [data-k=stake] [data-v="10000"]'); B.screenshot(path=O+'25av6.png'); B.click('#dlg [data-go1]'); B.wait_for_function("TABLE.V?.v?.phase==='play'",timeout=9000); W(1200); B.screenshot(path=O+'25av7.png'); assert B.evaluate("TABLE.V.seats.some(s=>s.avt&&s.vx.hi)&&TABLE.V.cfg.stake===10000"); B.evaluate("H16.bot(TABLE.V.seats.find(s=>s.avt))"); W(500); B.screenshot(path=O+'25av8.png'); print('✓ boshqa oʻyinchi avatar bilan tikib oʻynaydi')
    # chempionat
    ev("APP.go('champs')"); A.wait_for_selector('.pap.chc'); W(400); sh('25ch1'); r=ev("(()=>{const e=document.querySelector('.pap.chc'),r=e.getBoundingClientRect();return [r.width|0,getComputedStyle(e).position]})()"); assert r[0]>300 and r[1]!='absolute',r
    A.click('[data-h24=cmk]'); A.fill('#ucn','Navoiy kubogi'); A.fill('#ucs','80000'); W(300); sh('25ch2'); assert '40 000' in ev("document.querySelector('#ucz').textContent").replace('\u00a0',' '); A.click('#dlg [data-ok]'); A.wait_for_selector('[data-g=ck] [data-v=x][aria-pressed=true]'); W(800); sh('25ch3'); B.evaluate("TABLE.D.send({a:'leave'})"); W(900); print('✓ chempionat sahifasi va oʻyinchi chempionati')
    # telefon
    ev("navigator.contacts={select:async()=>[{name:['Ali aka'],tel:['+998901112233']},{name:['Notanish'],tel:['901234567']}]}"); B.evaluate("NET.do('phlink',{p:'901112233'})"); ev("APP.go('phone')"); A.wait_for_selector('.phg'); W(300); sh('25tel'); assert ev("document.querySelector('.pg').firstElementChild.classList.contains('phg')"); A.click('.phg'); ev("window.sm=[];HTMLAnchorElement.prototype.click=function(){sm.push(this.href)};0"); A.click('#dlg [data-y]'); A.wait_for_selector('.fnd .phr'); W(300); sh('25tel2'); A.click('#dlg [data-i="0"]'); W(300); s=ev('sm[0]'); assert s.startswith('sms:901234567?body='),s; A.click('#dlg [data-x]'); print('✓ kontakt topildi, SMS oynasi ochiladi')
    # 100 bot
    ev("APP.go('botlar')"); A.wait_for_selector('.odg'); W(900); assert ev("document.querySelectorAll('.odg button').length")==100; sh('25bot')
    # robot admin
    ev("APP.go('robocall')"); A.wait_for_selector('#bc.ok',timeout=90000); W(3000); sh('25rob1'); A.click('#bc .bcs button:nth-child(2)'); W(2500); sh('25rob2'); assert 'Daromadim' in ev("document.querySelector('.bct').textContent"); ev("H23.hear('hamkorlik qilmoqchiman')"); A.wait_for_selector('#bc .bcq a',timeout=40000); assert 'BotAdminigaMurojat' in ev("document.querySelector('#bc .bcq a').href"); W(300); sh('25rob3'); print('✓ robot admin video suhbat, haqiqiy admin havolasi')
    print('xatolar:',er[:6]); assert not [e for e in er if '403' not in e and '404' not in e]

import random
from lib2 import *; import mock2
from playwright.sync_api import sync_playwright
l=sys.argv[1]; only=sys.argv[2].split(',') if len(sys.argv)>2 else [s[0] for s in SC]; K=LI[l]; D=json.load(open(l+'.json')); GAP=.34
TT={s[0]:s for s in SC}
def plan(id,gaps={}):
    t=.32; r=[]
    for i in range(len(TT[id][3])): r.append(t); t+=D[f'{id}_{i}']+gaps.get(i,GAP)
    return r,t+.12
NM={'uz':['Jasur','Malika','Sardor','Dilnoza'],'ru':['Тимур','Алина','Марк','Вера'],'en':['Alex','Emma','Leo','Anna']}[l]; AV=[100,143,114,120]
TX={'uz':dict(g='Doʻstlar klubi',m=['Bugun turnir bormi?','Ha, soat 21:00 da!','Men tayyorman 🔥'],hi='Omad hammaga!',song=['Tungi yoʻl','Bahor nafasi','Choyxona'],about='Har kuni 21:00 da oʻyin'),'ru':dict(g='Клуб друзей',m=['Сегодня турнир?','Да, в 21:00!','Я готов 🔥'],hi='Всем удачи!',song=['Ночная дорога','Дыхание весны','Чайхана'],about='Игра каждый день в 21:00'),'en':dict(g='Friends club',m=['Tournament tonight?','Yes, at 21:00!','I am ready 🔥'],hi='Good luck everyone!',song=['Night road','Breath of spring','Tea house'],about='A game every day at 21:00')}[l]
SDK=open('/home/claude/go108/test/tgui14.py').read().split('SDK="""')[1].split('"""')[0].replace('top:30','top:0').replace('top:46','top:0').replace('bottom:20','bottom:0')
FX=open('/home/claude/go108/test/voice.py').read().split('FX="""')[1].split('"""')[0]
FILM="""<!doctype html><meta charset=utf8><style>html,body{margin:0;height:100%;background:#000}video{width:100%;height:100%;object-fit:contain}</style><video src="/bbb.mp4" autoplay muted loop playsinline></video><script>const v=document.querySelector('video');v.play()</script>"""
er=[]; want=lambda n:n in only; MO="new MutationObserver(()=>{if(document.querySelector('.rqd'))APP.dlg()}).observe(document.querySelector('#dlg'),{childList:true})"
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--force-device-scale-factor='+('1.5' if {'call','fun','movie','music','watch'}&set(only) else '2'),'--autoplay-policy=no-user-gesture-required','--disable-features=WebRtcHideLocalIpsWithMdns','--disable-background-timer-throttling','--disable-renderer-backgrounding','--disable-backgrounding-occluded-windows'])
    def page(dsf=2,av=0,sdk=False,url=None):
        cx=b.new_context(viewport={'width':412,'height':869},**({'device_scale_factor':dsf} if dsf==1 else {}),is_mobile=True,has_touch=True,permissions=['camera','microphone'],service_workers='block',locale={'uz':'uz-UZ','ru':'ru-RU','en':'en-US'}[l])
        if sdk: cx.route('https://telegram.org/js/*',lambda r:r.fulfill(body=SDK,content_type='text/javascript'))
        cx.route('https://accounts.google.com/*',lambda r:r.abort()); cx.route('https://www.youtube.com/**',lambda r:r.fulfill(path='../f/bird.mp4',content_type='video/mp4') if 'bbb.mp4' in r.request.url else r.fulfill(body=FILM,content_type='text/html'))
        cx.add_init_script(f'window.AVK={av};'+INIT+';'+EXT); q=cx.new_page(); q.on('pageerror',lambda e:er.append(str(e)[:200])); q.on('console',lambda m:print('  !',m.text) if m.text.startswith('tap') else None); q.goto(url or U); return q
    tap=lambda q,s:q.evaluate('s=>{TAPS(s)}',s); hi=lambda q,s='',p=8:q.evaluate('([s,p])=>HI(s,p)',[s,p])
    # ---- bot (telegram koʻrinishi) ----
    if want('bot'):
        q=page(url=U+'privacy'); q.set_content(mock2.page(l)); q.wait_for_timeout(500); R=Rec2(q); T,E=plan('bot'); R.start(); R.at(T[0]+1.7); tap(q,'#st'); q.wait_for_timeout(280); q.evaluate('S0()'); R.at(T[1]+.6); tap(q,f'#l{K}'); q.wait_for_timeout(300); q.evaluate('S1()'); R.at(T[2]+.5); hi(q,'#pl',4); R.at(T[2]+1.9); tap(q,'#pl'); R.at(T[3]); hi(q,'#kb',-2); R.done(f'{l}_bot',E); q.context.close()
    if want('inst'):
        q=page(url=U+'privacy'); q.set_content(mock2.page(l,1)); q.wait_for_timeout(500); R=Rec2(q); T,E=plan('inst'); R.start(); R.at(T[0]+1.4); hi(q,'#k_apk',4); R.at(T[1]-1.0); hi(q); tap(q,'#k_apk'); q.wait_for_timeout(280); q.evaluate("S2('k_apk')"); q.wait_for_timeout(350); q.evaluate('S3()'); R.at(T[1]+.5); tap(q,'#fi'); q.evaluate('FI()'); R.at(T[1]+2.0); q.evaluate("show('c1')"); R.at(T[1]+2.9); tap(q,'#u'); R.at(max(T[2]-.5,T[1]+4.3)); tap(q,'#in'); R.done(f'{l}_inst',max(E,T[2]+2.1)); q.context.close()
    if want('bot2'):
        q=page(url=U+'privacy'); q.set_content(mock2.page(l,1)); q.wait_for_timeout(500); R=Rec2(q); T,E=plan('bot2'); R.start(); R.at(.3); tap(q,'#k_add'); R.at(.8); q.evaluate("show('c4')"); R.at(1.5); tap(q,'#gp'); R.at(2.0); q.evaluate("show()"); q.evaluate("S4()"); R.at(T[0]+D['bot2_0']*.62); tap(q,'#k_own'); q.wait_for_timeout(300); q.evaluate("S5()"); R.at(T[1]); tap(q,'#k_shr'); q.wait_for_timeout(300); q.evaluate("S6()"); R.done(f'{l}_bot2',E); q.context.close()
    if want('enter'):
        q=page(sdk=True,url=U+'?x#tgWebAppData='+urllib.parse.quote(init(random.randrange(10**6,10**9),NM[0],l))+'&tgWebAppVersion=9.0&tgWebAppPlatform=android'); q.wait_for_selector('#adult'); q.add_style_tag(content='.net,.offl,#net{display:none!important}'); q.wait_for_timeout(700); R=Rec2(q); T,E=plan('enter'); R.start(); R.at(T[0]+1.5); tap(q,'#adult'); R.at(T[1]+.5); tap(q,'#enter'); R.done(f'{l}_enter',E+.3); q.context.close()
    ALLS={'base','spec','last','one','two','create','call','fun','movie','music','watch','teach','voice','other','friends','dm','group','gset','mktour','tour','champ','set','home'}
    if not ALLS&set(only): b.close(); print('XATO',er); raise SystemExit
    def mk(i,dsf):
        q=page(dsf,AV[i]); q.wait_for_selector('#nick0'); q.evaluate(f"STORE.set.lang='{l}';STORE.set.speed=1;STORE.set.idle=false;STORE.save();APP.go('hello')"); q.fill('#nick0',NM[i]); q.evaluate("document.querySelector('[data-g=avt] [data-v=\"3\"]')?.click()"); q.evaluate(f"(()=>{{const e=document.querySelector('[data-av=\"{AV[i]}\"]');if(e)e.click();STORE.me.av={AV[i]}}})()"); q.evaluate(f"document.querySelector('[data-g=gender] [data-v={'f' if i%2 else 'm'}]')?.click()"); q.click('#adult'); q.click('#enter'); q.wait_for_function('NET.ok',timeout=20000); q.evaluate("STORE.put('eyeok',1);STORE.put('vcAsk',1);"+MO); return q
    PEER="a=>{const o=RTC.prototype.sync;RTC.prototype.sync=function(L){return o.call(this,L.filter(x=>x===a))};const g=RTC.prototype.got;RTC.prototype.got=function(f,d){return f===a||f==='adm'?g.call(this,f,d):undefined};document.head.insertAdjacentHTML('beforeend','<style>#vbg{display:none!important}#game *{opacity:0!important;animation:none!important;background:none!important}#game img,#game video{display:none!important}</style>')}"
    need3=bool({'call','fun','watch','dm','group','gset','friends'}&set(only)); A=mk(0,2); PP=[A]+([mk(i,1) for i in (1,2,3)] if need3 else [mk(1,1)] if {'one','tour'}&set(only) else []); R=Rec2(A); ids=[q.evaluate('NET.me.id') for q in PP]; [q.evaluate(PEER,ids[0]) for q in PP[1:]]
    adT=json.loads(A.evaluate("fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({m:'login',login:'egasi',pass:'sinov-parol-108'})}).then(r=>r.text())"))['token']
    adm=lambda m,**o:A.evaluate("([t,o])=>fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json',authorization:'Bearer '+t},body:JSON.stringify(o)}).then(r=>r.json())",[adT,{'m':m,**o}])
    for i in ids: adm('money',id=i,bit=random.randrange(60,190)*1000,star=60)
    for q in PP[1:]: q.evaluate(f"NET.do('add',{{id:'{ids[0]}'}})"); A.wait_for_timeout(350); A.evaluate(f"NET.do('add',{{id:'{q.evaluate('NET.me.id')}'}})"); A.wait_for_timeout(250)
    A.wait_for_timeout(600); A.evaluate("APP.dlg()"); [q.evaluate("document.querySelector('#nts')?.replaceChildren()") for q in PP]
    names=A.evaluate("[...Array(36).keys()].map(c=>CARDS.RN[E108.rankOf(c)]+'♠♥♣♦'[E108.suitOf(c)])"); I=lambda n:names.index(n)
    def fresh():
        if A.evaluate("TABLE.open"): A.evaluate("TABLE.D.stop?.();STORE.put('save',null)")
        A.reload(); A.wait_for_function('NET.ok',timeout=20000); A.evaluate(MO); A.wait_for_timeout(500); A.evaluate("APP.dlg()")
    def go(pg,ms=900): A.evaluate("p=>{HI();APP.dlg();APP.go(p)}",pg); A.wait_for_timeout(ms)
    def solo(n=2,ex=''):
        fresh(); A.evaluate(f"STORE.set.speed=1;Object.assign(STORE.last,{{on:0}});TABLE.start({{n:{n},deal:5,packs:1,stake:0,mode:'single',level:'pct',pct:50{ex}}})"); A.wait_for_function("TABLE.D?.g?.phase==='play'",timeout=9000); A.wait_for_timeout(900)
    def setH(h,top,opp,pend=None): A.evaluate(f"(()=>{{const g=TABLE.D.g;g.p.forEach((p,i)=>{{if(i)p.hand={json.dumps([I(x) for x in opp])}}});g.p[0].hand={json.dumps([I(x) for x in h])};g.turn=0;g.pile=[{I(top)}];g.wild=null;g.pend=null;g.cover=false;g.drew=false;g.pre=null;g.said=null;g.unsaid=null;TABLE.D.go()}})()")
    def card(n): tap(A,f'[data-c="{I(n)}"]'); A.wait_for_timeout(330); A.evaluate(f"document.querySelector('[data-c=\"{I(n)}\"]')?.click()")
    if want('home'):
        go('home'); T,E=plan('home'); R.start(); R.at(T[0]+.6); hi(A,'.me',-2); R.at(T[1]); hi(A); A.evaluate("SCR('#view',330,1500)"); R.at(T[1]+2.6); A.evaluate("SCR('#view',0,900)"); R.at(T[2]); hi(A,'.gb',4); R.at(T[2]+1.0); hi(A); tap(A,'.gb'); R.done(f'{l}_home',E+.5)
    if want('base'):
        solo(); setH(['9♥','10♣','K♣','8♦','J♠'],'9♠',['J♥','Q♥','10♥','9♦']); A.wait_for_timeout(700); T,E=plan('base'); R.start(); R.at(T[0]+.4); hi(A,'#hd',0); R.at(T[1]-.1); hi(A,f'#pi',10); R.at(T[1]+1.5); hi(A); card('9♥'); R.at(T[2]-.9); setH(['10♣','K♣','8♦','J♠'],'A♥',['Q♥','10♥','9♦','7♥']); R.at(T[2]+.2); hi(A,'#ac',5); R.at(T[2]+1.6); hi(A); tap(A,'#ac'); R.at(T[2]+D['base_2']*.62); hi(A,'#ps',5); R.at(T[2]+D['base_2']*.88); hi(A); tap(A,'#ps'); R.done(f'{l}_base',E+.4)
    if want('last'):
        solo(); setH(['10♣','K♣'],'9♣',['Q♥','10♥','9♦']); A.wait_for_timeout(700); T,E=plan('last'); R.start(); R.at(T[0]+1.0); hi(A,'#o1',5); R.at(T[0]+2.6); hi(A); tap(A,'#o1'); R.at(T[0]+3.4); card('10♣'); R.at(T[1]-1.0); A.evaluate(f"(()=>{{const g=TABLE.D.g;g.p[0].hand=[{I('K♣')}];g.turn=0;g.pile=[{I('9♣')}];g.wild=g.pend=null;g.unsaid=null;TABLE.D.go()}})()"); R.at(T[1]-.6); card('K♣'); R.done(f'{l}_last',E+.3)
    if want('one'):
        B=PP[1]; go('home'); T,E=plan('one'); R.start(); R.at(1.2); hi(A,'#qk',2); A.evaluate("HI(document.querySelector('.hm .q')||null)") if 0 else None; R.at(T[0]+D['one_0']*.42); hi(A); A.evaluate("RING(206,265)"); A.wait_for_timeout(260); A.evaluate("APP.go('quick')"); R.at(T[0]+D['one_0']*.75); tap(A,'[data-do=one]'); R.at(T[1]+.5); B.evaluate("NET.do('quick').then(r=>TABLE.enter(r.id))"); R.skip("TABLE.V?.st==='play'&&document.querySelector('#hd')",12000); R.done(f'{l}_one',E+1.6); [q.evaluate("TABLE.D?.quit?.()") for q in PP[:2]]; [q.reload() for q in PP[:2]]; [(q.wait_for_function('NET.ok',timeout=20000),q.evaluate(MO)) for q in PP[:2]]
    if want('two'):
        A.evaluate("Object.assign(STORE.last,{on:0})"); go('quick'); T,E=plan('two'); R.start(); R.at(T[0]+1.0); hi(A,'[data-do=qpr]',5); R.at(T[1]-1.6); hi(A); A.evaluate("TABLE.start({team:1,ts:2,n:4,deal:5,packs:1,stake:0,mode:'108',level:'pct',pct:40})"); R.at(T[1]+.2); A.evaluate("(()=>{const g=TABLE.D.g;g.score[0]=24;g.score[1]=57;TABLE.D.go()})()"); hi(A,'.tsc',8); R.at(T[1]+2.4); hi(A); R.done(f'{l}_two',E+.5)
    if want('create'):
        fresh(); A.evaluate("Object.assign(STORE.last,{on:1,team:0,n:4,deal:5,packs:1,stake:0,mode:'single',pct:50})"); go('create'); T,E=plan('create'); R.start(); R.at(T[1]+.1); hi(A,'#n,[data-g=n],input[type=range]',14); R.at(T[1]+1.2); hi(A); tap(A,'[data-g=deal] [data-v="6"]'); R.at(T[1]+2.4); A.evaluate("SCR('#view',500,900)"); R.at(T[2]-.9); tap(A,'#start'); R.at(T[2]+.1); R.skip("document.querySelector('.lb1')",8000,300); R.at(T[2]+.5); hi(A,'[data-l=inv]',5); R.at(T[2]+1.8); hi(A); tap(A,'[data-l=fill]'); R.at(T[2]+D['create_2']*.85); tap(A,'[data-l=go]'); R.skip("TABLE.V?.st==='play'",8000,700); R.done(f'{l}_create',E+1.6); A.evaluate("TABLE.D?.quit?.()")
    # ---- 4 kishilik haqiqiy stol ----
    if {'call','fun','movie','music'}&set(only) and need3:
        fresh(); rid=A.evaluate("NET.do('mk',{n:4,deal:6,open:1}).then(r=>{TABLE.enter(r.id);return r.id})"); A.wait_for_function('TABLE.V?.id')
        for q in PP[1:]: q.evaluate(f"TABLE.enter('{rid}')"); q.wait_for_timeout(300)
        A.wait_for_function('TABLE.V.seats.length===4'); A.wait_for_timeout(400); A.evaluate("document.querySelector('[data-l=go]').click()"); A.wait_for_function('TABLE.V.rd'); [q.evaluate("TABLE.D.send({a:'ready'})") for q in PP]
        A.wait_for_selector('#hd'); A.wait_for_timeout(1500); A.evaluate("APP.dlg()"); A.set_default_timeout(20000); LEG="(()=>{const v=TABLE.V.v,top=v.pile.at(-1),su=v.wild??E108.suitOf(top);return v.hand.find(c=>v.pend?(v.pend.k===7?E108.rankOf(c)===1:false):![6,2,0,7].includes(E108.rankOf(c))&&(E108.suitOf(c)===su||E108.rankOf(c)===E108.rankOf(top)))})()"
        [q.evaluate("f=>{window._k=setInterval(()=>{if(!TABLE.V?.v||!TABLE.mine())return;if(Date.now()-(window._pl||0)<3300)return;window._pl=Date.now();const c=eval(f);c!==undefined?TABLE.act('play',{c,m:1}):TABLE.act(TABLE.V.v.drew?'pass':'draw',{m:1})},400)}",LEG) for q in PP]
    if want('call'):
        T,E=plan('call'); R.start(); R.at(T[0]+.5); hi(A,'[data-t=cam]',4); R.at(T[0]+1.5); hi(A); tap(A,'[data-t=cam]')
        for q in PP[1:]:
            try: q.wait_for_selector('#askc [data-k=v]',timeout=4000); q.evaluate("document.querySelector('#askc [data-k=v]').click()")
            except Exception: print('  askc yoʻq')
        R.skip("[...document.querySelectorAll('#vbg video')].filter(v=>v.videoWidth>0&&!v.paused).length>=3",25000); R.done(f'{l}_call',E+.6); A.screenshot(path='c/call.png')
    if want('fun'):
        T,E=plan('fun'); R.start(); R.at(.4); PP[1].evaluate(f"TABLE.D.send({{a:'chat',x:{json.dumps(TX['hi'])}}})"); R.at(1.4); tap(A,'#rfs'); R.at(2.3); tap(A,'[data-st="s1-0"]'); R.at(3.4); tap(A,'#rfs'); R.at(3.9); A.evaluate("document.querySelector('[data-tb=rx]')?.click()"); R.at(4.4); tap(A,'[data-rx=r6]'); R.at(6.2); PP[2].evaluate("TABLE.D.send({a:'chat',k:'s',x:'s1-3'})"); R.done(f'{l}_fun',max(E,8.2))
    if want('movie'):
        T,E=plan('movie'); R.start(); R.at(T[1]+.2); tap(A,'[data-t=mus]'); R.at(T[1]+1.1); tap(A,'[data-mt=yt]'); R.at(T[1]+1.9); A.evaluate("TYPE('#yl','https://youtu.be/aqz-KE-bpKQ',28)"); R.at(T[1]+3.1); tap(A,'[data-m=y]'); R.at(T[2]-.2); R.skip("document.querySelector('#ytb iframe')",6000,250); R.at(T[2]); A.evaluate("""(async()=>{const b=document.querySelector('#ytb'),h=b.querySelector('.yh span'),P=(t,x,y,e)=>e.dispatchEvent(new PointerEvent(t,{clientX:x,clientY:y,pointerId:1,bubbles:true}));h.parentNode.setPointerCapture=()=>{};const r=h.getBoundingClientRect(),x0=r.left+20,y0=r.top+14;const d=document.createElement('div');d.style.cssText='position:fixed;z-index:2147483647;width:46px;height:46px;margin:-23px;border-radius:50%;background:#fff7;border:3px solid #fff';document.documentElement.append(d);P('pointerdown',x0,y0,h);for(let i=0;i<=40;i++){const k=i/40,e=k<.5?2*k*k:1-(2-2*k)**2/2,x=x0-186*e,y=y0+22*Math.sin(k*3.14);P('pointermove',x,y,h.parentNode);d.style.left=x+'px';d.style.top=y+'px';await new Promise(r=>setTimeout(r,24))}P('pointerup',0,0,h.parentNode);d.remove()})()"""); R.at(T[2]+1.9); tap(A,'[data-y=z]'); R.at(T[2]+3.6); A.evaluate("document.querySelector('[data-y=z]').click();document.querySelector('[data-y=z]').click()") ; R.done(f'{l}_movie',E+5.5); A.evaluate("document.querySelector('#ytb')?.remove()")
    if want('music'):
        A.evaluate("MUSIC.open()"); A.wait_for_timeout(400); fs=[{'name':n+'.mp3','mimeType':'audio/mpeg','buffer':open('song.mp3','rb').read()} for n in TX['song']]; A.evaluate("document.querySelector('[data-mt=my]').click()"); A.wait_for_timeout(200); A.set_input_files('#mf',fs); A.wait_for_timeout(700); A.evaluate("APP.dlg();document.querySelector('#mu')"); A.wait_for_timeout(300); T,E=plan('music'); R.start(); R.at(.7); tap(A,'[data-t=mus]'); R.at(1.3); A.evaluate("document.querySelector('[data-mt=my]')?.click()"); R.at(2.4); tap(A,'[data-m=n]'); R.at(4.0); A.evaluate("APP.dlg()"); R.done(f'{l}_music',max(E,5.2)); A.evaluate("MUSIC.on&&0")
    if want('watch'):
        [q.evaluate("clearInterval(window._k);TABLE.D?.quit?.()") for q in PP]; [q.reload() for q in PP]; [(q.wait_for_function('NET.ok',timeout=20000),q.evaluate(MO)) for q in PP]; [q.evaluate(PEER,ids[0]) for q in PP[1:]]; A.wait_for_timeout(500)
        rid=A.evaluate("NET.do('mk',{n:3,deal:5,packs:1,mode:'108',open:1}).then(r=>{TABLE.enter(r.id);return r.id})"); A.wait_for_function('TABLE.V?.id')
        for q in PP[1:3]: q.evaluate(f"TABLE.enter('{rid}')"); q.wait_for_timeout(300)
        A.wait_for_function('TABLE.V.seats.length===3'); A.evaluate("document.querySelector('[data-l=go]').click()"); A.wait_for_function('TABLE.V.rd'); [q.evaluate("TABLE.D.send({a:'ready'})") for q in PP[:3]]; A.wait_for_selector('#hd'); A.wait_for_timeout(800); A.evaluate("TABLE.media('video')")
        for q in PP[1:3]: q.wait_for_selector('#askc [data-k=v]',timeout=6000); q.evaluate("document.querySelector('#askc [data-k=v]').click()")
        A.wait_for_function("[...document.querySelectorAll('#vbg video')].filter(v=>v.videoWidth>0).length>=2",timeout=25000)
        # Jasur 108 dan oshguncha tez oʻynaladi (haqiqiy server oʻyini)
        [q.evaluate("(me)=>{window._k=setInterval(()=>{if(!TABLE.V?.v||!TABLE.mine())return;const v=TABLE.V.v,top=v.pile.at(-1),su=v.wild??E108.suitOf(top),c=v.hand.find(c=>v.pend?(v.pend.k===7?E108.rankOf(c)===1:E108.isKS(c)):E108.rankOf(c)===6||E108.suitOf(c)===su||(E108.rankOf(c)===E108.rankOf(top)&&v.wild===null));if(me){TABLE.D.quiet({a:v.hand.length<24&&!v.drew?'draw':'pass',m:1});return}if(v.hand.length===2)TABLE.D.quiet({a:'say'});c!==undefined?TABLE.D.quiet({a:'play',c,s:1,m:1}):TABLE.D.quiet({a:v.drew&&!v.cover?'pass':'draw',m:1})},260)}",i==0) for i,q in enumerate(PP[:3])]
        t9=time.time()
        while time.time()-t9<200 and not A.evaluate("!!TABLE.V?.v?.p[TABLE.V.me].out||TABLE.V?.st==='done'"): A.wait_for_timeout(150)
        print('  chiqdi',A.evaluate("[TABLE.V.st,TABLE.V.v.phase,TABLE.V.v.score]"),round(time.time()-t9)); T,E=plan('watch'); R.start(); [q.evaluate("clearInterval(window._k)") for q in PP[1:3]]; R.at(T[0]+2.4); 
        [q.evaluate("window._k=setInterval(()=>{if(!TABLE.V?.v||!TABLE.mine())return;if(Date.now()-(window._pl||0)<1500)return;window._pl=Date.now();const v=TABLE.V.v,top=v.pile.at(-1),su=v.wild??E108.suitOf(top),c=v.hand.find(c=>v.pend?(v.pend.k===7?E108.rankOf(c)===1:E108.isKS(c)):E108.rankOf(c)===6||E108.suitOf(c)===su||(E108.rankOf(c)===E108.rankOf(top)&&v.wild===null));if(v.hand.length===2)TABLE.D.quiet({a:'say'});c!==undefined?TABLE.D.quiet({a:'play',c,s:1,m:1}):TABLE.D.quiet({a:v.drew&&!v.cover?'pass':'draw',m:1})},260)") for q in PP[1:3]]
        A.evaluate("APP.dlg()"); R.skip("TABLE.V.st==='done'||TABLE.V.v.phase==='play'",9000,700); R.at(T[1]+.8); hi(A,'#lk',4) if A.evaluate("!document.querySelector('#lk').hidden") else None; R.at(T[2]-.9); hi(A)
        PP[2].evaluate("TABLE.D.quit()"); R.skip("document.querySelector('[data-a=more]')",9000,300); R.at(T[2]+1.4); tap(A,'[data-a=more]'); PP[1].evaluate("clearInterval(window._k);setTimeout(()=>TABLE.D.send({a:'more'}),1100)"); R.at(T[2]+2.8); R.skip("TABLE.V.st==='play'&&document.querySelector('#dlg').hidden",9000,900); R.done(f'{l}_watch',E+1.4); [q.evaluate("clearInterval(window._k);TABLE.D?.quit?.()") for q in PP]
    # ---- ovoz ----
    if {'teach','voice','other'}&set(only):
        b64=lambda f:base64.b64encode(open(f'v/{l}_{f}.wav','rb').read()).decode(); fresh(); A.evaluate(FX); go('settings'); A.evaluate(f"VOICE.fetchLang('{l}').then(()=>VOICE.start())"); A.wait_for_function("VOICE.st==='on'",timeout=120000); A.wait_for_timeout(4000); A.evaluate("APP.dlg()"); A.evaluate("document.querySelector('#vcs').scrollIntoView({block:'center'})"); A.wait_for_timeout(500)
        if want('teach') or not A.evaluate('!!VOICE.me'):
            T,E=plan('teach'); R.start(); R.at(T[1]); hi(A,'#vcs [data-vc=tg]',6); R.at(T[1]+D['teach_1']*.55); hi(A,'#vcs [data-vc=en]',5); R.at(T[1]+D['teach_1']*.85); hi(A); tap(A,'#vcs [data-vc=en]'); R.at(T[2]+D['teach_2']+.25); n=0
            for k in range(6):
                if k in(0,1): R.say(f't{k}')
                m0=time.time(); A.evaluate("s=>{SAY(s)}",b64(f't{k}')); A.wait_for_timeout(int(D[f't{k}']*1000)+120)
                if k<5:
                    js=f"document.querySelector('.tch')?.textContent.includes({json.dumps(TEACH[l][k+1])})"
                    if k==0: R.skip(js,9000,500)
                    else: A.wait_for_function(js,timeout=9000); A.wait_for_timeout(350)
                if k==1: tcut=time.time()
            A.wait_for_function('!!VOICE.me',timeout=9000); A.wait_for_timeout(700); g=time.time()-tcut-.7; a=tcut; L=[x for x in R.f if x[0]<a]; Z=[(t,d) for t,d in R.f if t>=a+g]; R.f=[(t+g,d) for t,d in L]+Z; R.t0+=g; R.sh0.append((a,g)); R.done(f'{l}_teach',time.time()-R.t0+.9); print('  oʻrgandi',A.evaluate('[VOICE.me.thr,VOICE.me.n]'))
        A.evaluate("TABLE.start({n:2,deal:5,packs:1,stake:0,mode:'single',level:'pct',pct:30})"); A.wait_for_function("TABLE.D?.g?.phase==='play'"); A.wait_for_timeout(1500)
        if want('voice'):
            for z in range(4):
                setH(['7♣','K♥','10♦','Q♠','9♦'],'9♣',['J♥','8♥','10♥','9♦']); A.wait_for_timeout(1000); R.start(); R.say('voice_0',.3); R.at(.3+D['voice_0']+.25); R.say('s1'); A.evaluate("s=>{window.VR=null;SAY(s).then(r=>window.VR=r)}",b64('s1')); A.wait_for_timeout(int(D['s1']*1000)+1500); ok1=A.evaluate(f"!TABLE.D.g.p[0].hand.includes({I('7♣')})"); r1=A.evaluate('VR')
                x=time.time()-R.t0; R.say('voice_1',x); A.wait_for_timeout(1500); setH(['8♠','8♣','Q♥','7♥','K♥'],'9♠',['J♥','8♥','10♥','9♦']); R.at(x+D['voice_1']+.3); R.say('s2'); A.evaluate("s=>{window.VR=null;SAY(s).then(r=>window.VR=r)}",b64('s2')); A.wait_for_timeout(int(D['s2']*1000)+3300); ok2=A.evaluate("TABLE.D.g.p[0].hand.length<=2"); r2=A.evaluate('VR'); x=time.time()-R.t0; R.say('voice_2',x); print('  ovoz',ok1,r1,ok2,r2); R.done(f'{l}_voice',x+D['voice_2']+.4)
                if ok1 and ok2: break
        if want('other'):
            for z in range(3):
                setH(['7♣','K♥','10♦','Q♠','9♦'],'9♣',['J♥','8♥','10♥','9♦']); A.wait_for_timeout(1000); R.start(); R.say('other_0',.3); R.at(.3+D['other_0']+.3); R.say('o1'); A.evaluate("s=>{window.VR=null;SAY(s).then(r=>window.VR=r)}",b64('o1')); A.wait_for_timeout(int(D['o1']*1000)+1500); ok=A.evaluate(f"TABLE.D.g.p[0].hand.includes({I('7♣')})"); x=time.time()-R.t0; R.say('other_1',x); print('  begona',ok,A.evaluate('VR')); R.done(f'{l}_other',x+D['other_1']+.4)
                if ok: break
        A.evaluate('VOICE.stop()')
    # ---- suhbat ----
    if want('friends'):
        fresh(); go('friends'); T,E=plan('friends'); R.start(); R.at(.6); tap(A,'[data-g=fr] [data-v=find]'); R.at(1.5); A.evaluate(f"TYPE('#fq',{json.dumps(NM[1])},110)"); R.at(T[0]+D['friends_0']*.66); tap(A,'[data-g=fr] [data-v=list]'); R.at(T[1]+.3); hi(A,'[data-do=inv]',4); R.done(f'{l}_friends',E)
    if want('dm'):
        B=PP[1]; fresh(); dm=A.evaluate(f"NET.do('dm',{{id:'{ids[1]}'}}).then(r=>r.id)"); lid=dm; A.evaluate(f"SOC.openChat('{dm}',{json.dumps(NM[1])})"); A.wait_for_selector('#cx'); B.evaluate("APP.dlg();APP.go('home')"); B.evaluate(f"NET.do('say',{{id:'{dm}',x:{json.dumps(TX['m'][0])}}})"); A.wait_for_timeout(900); T,E=plan('dm'); R.start(); R.at(.5); A.evaluate(f"TYPE('#cx',{json.dumps(TX['m'][1])},60)"); R.at(2.0); tap(A,'[data-act=csend]'); R.at(T[0]+D['dm_0']*.72); hi(A,'[data-hd=call],[data-hd=cam]',4); R.at(T[1]-.2); hi(A); tap(A,'[data-act=att]'); R.at(T[1]+1.0); tap(A,'[data-sec="10"]'); R.at(T[1]+1.9); A.evaluate("APP.dlg()"); A.set_input_files('#cf','../../go108/www/img/av/143.webp' if 0 else 'photo.jpg'); R.done(f'{l}_dm',max(E,T[1]+3.4))
    if want('group') or want('gset'):
        fresh(); [q.evaluate("APP.dlg()") for q in PP]; go('friends')
        if want('group'):
            T,E=plan('group'); R.start(); R.at(.4); tap(A,'[data-g=fr] [data-v=group]'); R.at(1.4); tap(A,'[data-act=mkc][data-k=group]'); R.at(2.0); A.evaluate(f"TYPE('#cn0',{json.dumps(TX['g'])},75)"); R.at(T[0]+3.6); tap(A,'[data-o="1"]'); R.skip("document.querySelector('#cx')",8000,300)
            gid=A.evaluate("SOC.cur.id")
            for q in PP[1:]: q.evaluate(f"NET.do('joinchat',{{id:'{gid}'}})")
            A.evaluate(f"document.querySelector('#cx').value={json.dumps(TX['m'][1])}"); tap(A,'[data-act=csend]'); A.wait_for_timeout(750); PP[2].evaluate(f"NET.do('say',{{id:'{gid}',x:{json.dumps(TX['m'][2])}}})"); A.wait_for_timeout(400); mid=A.evaluate("SOC.cur.list.filter(x=>x.uid===NET.me.id).at(-1).id"); [q.evaluate(f"NET.do('react',{{id:{mid},x:'{x}'}})") for q,x in zip(PP[1:],'🔥🔥👏')]; m2=A.evaluate("SOC.cur.list.at(-1).id")
            R.at(T[1]+.2); tap(A,f'.mg[data-m="{m2}"]'); A.wait_for_selector('[data-rx0]',timeout=5000); R.at(T[1]+1.3); tap(A,'[data-rx0="❤️"]'); R.at(T[1]+2.4); A.evaluate(f"document.querySelector('.mg[data-m=\"{mid}\"]').click()"); R.at(T[1]+3.2); tap(A,'[data-g=pin]'); R.done(f'{l}_group',max(E,T[1]+4.6))
        else: gid=A.evaluate(f"NET.do('mkchat',{{name:{json.dumps(TX['g'])},k:'group',open:1}}).then(r=>r.id)"); [q.evaluate(f"NET.do('joinchat',{{id:'{gid}'}})") for q in PP[1:]]; [q.evaluate(f"NET.do('say',{{id:'{gid}',x:{json.dumps(TX['m'][i])}}})") for i,q in enumerate(PP[1:])]; A.evaluate(f"SOC.openChat('{gid}',{json.dumps(TX['g'])})"); A.wait_for_timeout(900)
        if want('gset'):
            A.evaluate(f"NET.do('setchat',{{id:'{gid}',about:{json.dumps(TX['about'])}}})"); T,E=plan('gset'); A.wait_for_timeout(300); R.start(); R.at(.15); tap(A,'[data-hd=mem]'); R.at(1.0); tap(A,'[data-ed]'); R.at(2.0); A.evaluate("SCR('#dlg .bx',330,700)"); R.at(2.9); tap(A,'[data-k="-nolnk"]'); R.at(T[1]); A.evaluate("SCR('#dlg .bx',700,800)"); R.at(T[1]+1.1); tap(A,'[data-p=slow][data-v="30"]'); R.at(T[1]+2.2); tap(A,'[data-p=ttl][data-v="604800"]'); R.at(T[1]+3.3); tap(A,'[data-k=nofw]'); R.at(T[2]); A.evaluate("SCR('#dlg .bx',1100,700)"); R.at(T[2]+1.8); tap(A,'[data-a=stat]'); R.done(f'{l}_gset',max(E,T[2]+3.8)); A.evaluate("APP.dlg()")
    # ---- turnir ----
    if want('mktour') or want('tour'):
        fresh(); go('home'); A.evaluate("SCR('#view',250,1)"); T,E=plan('mktour'); R.start(); R.at(T[0]+D['mktour_0']*.45); tap(A,'[data-go=tours]'); R.at(T[0]+D['mktour_0']*.88); tap(A,'[data-go=mktour]'); R.at(T[1]+.1); hi(A,'[data-do=tkd]',6); R.at(T[1]+1.9); hi(A); tap(A,'[data-do=tm][data-v="4"]'); R.at(T[1]+3.0); A.evaluate("SCR('#view',240,700)"); R.at(T[1]+3.9); tap(A,'[data-do=tdl][data-v="6"]'); R.at(T[2]-.2); A.evaluate("SCR('#view',760,800)"); R.at(T[2]+1.0); tap(A,'[data-do=tfe][data-v="1000"]'); R.at(T[2]+2.0); tap(A,'[data-do=tgi][data-v="5000"]'); R.done(f'{l}_mktour',max(E,T[2]+3.3)); hi(A)
        T,E=plan('tour'); A.evaluate("document.querySelector('[data-do=tmk]').click()"); A.wait_for_function("APP.page.startsWith('tour-')",timeout=9000); A.wait_for_timeout(1200); tid=A.evaluate("APP.page.slice(5)")
        if len(PP)>1: PP[1].evaluate("APP.dlg()"); PP[1].evaluate(f"NET.do('jointour',{{id:'{tid}'}})"); A.wait_for_timeout(700)
        if want('tour'):
            R.start(); R.at(.6); hi(A,'[data-do=til],[data-do=tif]',5); R.at(T[1]); hi(A); R.at(T[1]+1.2); tap(A,'[data-do=tbt]'); R.at(T[1]+D['tour_1']*.8); tap(A,'[data-do=tbt]'); R.at(T[2]-.2); R.skip("document.querySelector('#rdb')",12000,500); R.at(T[2]+.9); tap(A,'#rdb'); PP[1].evaluate("TABLE.D?.send?.({a:'ready'})"); R.at(T[2]+1.5); R.skip("TABLE.V?.st==='play'",9000,900); R.done(f'{l}_tour',E+1.4); A.screenshot(path='c/tour.png'); [q.evaluate("TABLE.D?.quit?.()") for q in PP]
    if want('champ'):
        fresh(); go('champs'); T,E=plan('champ'); R.start(); R.at(1.2); A.evaluate("TAPS([...document.querySelectorAll('.seg button')][1])"); R.at(2.4); A.evaluate("TAPS([...document.querySelectorAll('.seg button')][2])"); R.at(T[1]-.2); A.evaluate("APP.go('mis')"); R.at(T[1]+1.8); A.evaluate("SCR('#view',420,1400)"); R.done(f'{l}_champ',E+.3)
    if want('set'):
        fresh(); go('settings'); T,E=plan('set'); R.start(); R.at(.8); A.evaluate("SCR('#view',420,1400)"); R.at(2.6); A.evaluate("SCR('#view',1100,1200)"); R.at(T[1]); A.evaluate("APP.go('items')"); R.at(T[1]+1.4); A.evaluate("TAPS([...document.querySelectorAll('.seg button')][3])"); R.at(T[2]-.2); A.evaluate("APP.go('settings')"); R.at(T[2]+.7); hi(A,'[data-go=sup]',5); R.done(f'{l}_set',E)
    b.close()
print('XATO',er)

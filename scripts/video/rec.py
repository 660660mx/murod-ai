import sys,random
sys.path.insert(0,'/home/claude/vid/g')
from lib2 import *
import lib
lib.W=W='/home/claude/vid/'; os.chdir(W); D=json.load(open(W+'dur.json')); import mock
from playwright.sync_api import sync_playwright
l=sys.argv[1]; only=sys.argv[2].split(',') if len(sys.argv)>2 else None; d=D[l]; P=.55; want=lambda n:not only or n in only
NM={'uz':['Jasur','Malika','Sardor'],'ru':['Тимур','Алина','Марк'],'en':['Alex','Emma','Leo']}[l]; AV=[100,int(os.environ.get('G','143')),114]
SAY={'uz':['Boshladikmi?','Tayyorman! 😄','Omad hammaga!'],'ru':['Начинаем?','Я готова! 😄','Всем удачи!'],'en':['Shall we start?','I am ready! 😄','Good luck!']}[l]
SDK=open('/home/claude/go108/test/tgui14.py').read().split('SDK="""')[1].split('"""')[0].replace('top:30','top:0').replace('top:46','top:0').replace('bottom:20','bottom:0')
FX=open('/home/claude/go108/test/voice.py').read().split('FX="""')[1].split('"""')[0]
er=[]
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--force-device-scale-factor='+('1.5' if only and 'call' in only else '2'),'--autoplay-policy=no-user-gesture-required','--disable-features=WebRtcHideLocalIpsWithMdns','--disable-background-timer-throttling','--disable-renderer-backgrounding','--disable-backgrounding-occluded-windows'])
    def page(dsf=2,av=0,sdk=False,url=None):
        cx=b.new_context(viewport={'width':412,'height':869},**({'device_scale_factor':dsf} if dsf==1 else {}),is_mobile=True,has_touch=True,permissions=['camera','microphone'],service_workers='block',locale={'uz':'uz-UZ','ru':'ru-RU','en':'en-US'}[l])
        if sdk: cx.route('https://telegram.org/js/*',lambda r:r.fulfill(body=SDK,content_type='text/javascript'))
        cx.route('https://accounts.google.com/*',lambda r:r.abort()); cx.add_init_script(f'window.AVK={av};'+INIT+';'+EXT); q=cx.new_page(); q.on('pageerror',lambda e:er.append(str(e)[:200])); q.on('console',lambda m:print('  tap?',m.text) if m.text.startswith('tap') else None); q.goto(url or U); return q
    tap=lambda q,s:q.evaluate('s=>{TAPS(s)}',s)
    if want('chat') or want('inst'):
        for n in ('chat','inst'):
            if not want(n): continue
            q=page(url=U+'privacy'); q.set_content(mock.chat(l,n=='inst')); q.wait_for_timeout(400); R=Rec(q)
            if n=='chat':
                q.evaluate("document.querySelectorAll('.m,.k').forEach(e=>{e.style.animationPlayState='paused'})"); R.start(); q.evaluate("document.querySelectorAll('.m,.k').forEach(e=>{e.style.animationPlayState=''})"); R.at(1.9); tap(q,'.k'); R.stop(f'c/{l}_chat',d['chat']+P)
            else:
                T=d['inst']; R.start(); R.at(T*.2); tap(q,'#fi'); R.at(T*.2+2.0); q.evaluate("show('c1')"); R.at(T*.56); tap(q,'#u'); R.at(T*.8); tap(q,'#in'); R.stop(f'c/{l}_inst',T+P+.5)
            q.context.close()
    if want('enter'):
        q=page(sdk=True,url=U+'?x#tgWebAppData='+urllib.parse.quote(init(random.randrange(10**6,10**9),NM[0],l))+'&tgWebAppVersion=9.0&tgWebAppPlatform=android'); q.wait_for_selector('#adult'); q.add_style_tag(content='.net,.offl,#net{display:none!important}'); q.wait_for_timeout(700); R=Rec(q); T=d['enter']; R.start(); R.at(T*.16); tap(q,'#adult'); R.at(T*.52); tap(q,'#enter'); R.stop(f'c/{l}_enter',T+P+.4); q.context.close()
    # oʻyinchilar
    def mk(i,dsf):
        q=page(dsf,AV[i]); q.wait_for_selector('#nick0'); q.evaluate(f"STORE.set.lang='{l}';STORE.set.speed=1;STORE.save();APP.go('hello')"); q.fill('#nick0',NM[i]); q.evaluate(f"document.querySelector('[data-g=avt] [data-v=\"{4 if AV[i]>150 and 0 else 3}\"]')?.click()"); q.evaluate(f"(()=>{{const e=document.querySelector('[data-av=\"{AV[i]}\"]');if(e)e.click();STORE.me.av={AV[i]}}})()"); q.evaluate(f"document.querySelector('[data-g=gender] [data-v={'f' if i==1 else 'm'}]')?.click()"); q.click('#adult'); q.click('#enter'); q.wait_for_function('NET.ok',timeout=15000); q.evaluate("STORE.put('eyeok',1);STORE.put('vcAsk',1);new MutationObserver(()=>{if(document.querySelector('.rqd'))APP.dlg()}).observe(document.querySelector('#dlg'),{childList:true})"); return q
    A=mk(0,2); B=mk(1,1); C=mk(2,1); PP=[A,B,C]; R=Rec(A); ids=[q.evaluate('NET.me.id') for q in PP]; print(ids,[q.evaluate('NET.me.av') for q in PP])
    adT=json.loads(A.evaluate("fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({m:'login',login:'egasi',pass:'sinov-parol-108'})}).then(r=>r.text())"))['token']
    adm=lambda m,**o:A.evaluate("([t,o])=>fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json',authorization:'Bearer '+t},body:JSON.stringify(o)}).then(r=>r.json())",[adT,{'m':m,**o}])
    for i in ids: adm('money',id=i,bit=random.randrange(40,190)*1000,star=60)
    for q in PP[1:]:
        q.evaluate(f"NET.do('add',{{id:'{ids[0]}'}})"); A.wait_for_timeout(400); A.evaluate(f"NET.do('add',{{id:'{q.evaluate('NET.me.id')}'}})"); A.wait_for_timeout(300)
    A.wait_for_timeout(500); print('doʻst',A.evaluate("NET.do('friends').then(r=>[r.list.length,r.req.length])")); A.evaluate("APP.dlg()")
    names=A.evaluate("[...Array(36).keys()].map(c=>CARDS.RN[E108.rankOf(c)]+'♠♥♣♦'[E108.suitOf(c)])"); I=lambda n:names.index(n)
    def solo():
        if A.evaluate("TABLE.open"): A.evaluate("TABLE.D.stop?.();STORE.put('save',null)"); A.reload(); A.wait_for_function('NET.ok'); A.evaluate("new MutationObserver(()=>{if(document.querySelector('.rqd'))APP.dlg()}).observe(document.querySelector('#dlg'),{childList:true})")
        A.evaluate("Object.assign(STORE.last,{on:0,n:2,team:0,deal:5,packs:1,stake:0,mode:'single',level:'pct',pct:30});STORE.save();APP.go('create',true)"); A.wait_for_timeout(400); A.evaluate("document.querySelector('#start').click()"); A.wait_for_timeout(600); A.evaluate("[...document.querySelectorAll('#dlg button')][1]?.click()"); A.wait_for_timeout(500)
        try: A.wait_for_function("TABLE.D?.g?.phase==='play'",timeout=9000)
        except Exception: A.screenshot(path='/tmp/dbg.png'); print(A.evaluate("[TABLE.open,TABLE.V?.st,TABLE.D?.g?.phase,APP.page,STORE.last]")); raise SystemExit; A.wait_for_timeout(1500)
    def setH(h,top,opp): A.evaluate(f"(()=>{{const g=TABLE.D.g;g.p.forEach((p,i)=>{{if(i)p.hand={json.dumps([I(x) for x in opp])}}});g.p[0].hand={json.dumps([I(x) for x in h])};g.turn=0;g.pile=[{I(top)}];g.wild=null;g.pend=null;g.cover=false;g.drew=false;TABLE.D.go()}})()")
    if want('play'):
        solo(); setH(['9♥','10♣','K♣'],'9♠',['J♥','Q♥','10♥','9♦']); A.wait_for_timeout(700); T=d['play']; TI={'uz':(.36,.62,.9),'ru':(.36,.62,.9),'en':(.36,.60,.92)}[l]; R.start(); R.at(T*TI[0]-.3); tap(A,f'[data-c="{I("9♥")}"]'); A.wait_for_timeout(330); A.evaluate(f"document.querySelector('[data-c=\"{I('9♥')}\"]')?.click()"); R.at(T*TI[1]-1.0); setH(['10♣','K♣'],'J♥',['Q♥','10♥','9♦']); R.at(T*TI[1]); tap(A,'#ac'); R.at(T*TI[2]-1.4); setH(['10♣','K♣'],'9♣',['Q♥','10♥','9♦']); R.at(T*TI[2]); tap(A,'#o1'); R.at(T*TI[2]+.9); tap(A,f'[data-c="{I("10♣")}"]'); A.wait_for_timeout(330); A.evaluate(f"document.querySelector('[data-c=\"{I('10♣')}\"]')?.click()"); R.stop(f'c/{l}_play',T+P+1.2)
    if want('voice'):
        solo(); A.evaluate(FX); A.evaluate(f"document.documentElement&&0"); A.evaluate("()=>{const L=JSON.parse(JSON.stringify(1))}"); A.evaluate(f"VOICE.fetchLang('{l}').then(()=>VOICE.start())"); A.wait_for_function("VOICE.st==='on'",timeout=120000); A.evaluate("APP.dlg()"); w=base64.b64encode(open(W+f'v/{l}_say.wav','rb').read()).decode()
        for k in range(4):
            setH(['7♣','K♥','10♦','Q♠'],'9♣',['J♥','8♥','10♥','9♦']); A.wait_for_timeout(900); t1=d['v1']+.25; T=t1+d['say']+d['v2']+1.1+P; R.start(); R.at(t1); A.evaluate("s=>{window.VR=null;SAY(s).then(r=>window.VR=r)}",w); R.at(t1+d['say']+2.2); ok=A.evaluate(f"!TABLE.D.g.p[0].hand.includes({I('7♣')})"); r=A.evaluate('VR'); print('ovoz',ok,r); R.stop(f'c/{l}_voice',T)
            if ok: break
    if want('friends') or want('call') or want('fun') or want('more'):
        if A.evaluate("TABLE.open"): A.reload(); A.wait_for_function('NET.ok'); A.evaluate("new MutationObserver(()=>{if(document.querySelector('.rqd'))APP.dlg()}).observe(document.querySelector('#dlg'),{childList:true})")
    A.evaluate('VOICE.stop()'); A.evaluate("document.querySelector('#toast')?.remove?.()") if 0 else None
    if want('friends'):
        A.evaluate("APP.go('friends')"); A.wait_for_timeout(1200); T=d['friends']; R.start(); R.at(T*.35); tap(A,'.gcd,.icd,[data-act=invite],[data-do=inv]'); R.at(T*.62); A.evaluate("APP.dlg();APP.go('quick')"); R.stop(f'c/{l}_friends',T+P)
    if want('call') or want('fun'):
        rid=A.evaluate("NET.do('mk',{n:3,deal:5,open:1}).then(r=>{TABLE.enter(r.id);return r.id})"); A.wait_for_function('TABLE.V?.id')
        for q in (B,C): q.evaluate(f"TABLE.enter('{rid}')"); q.wait_for_timeout(300)
        A.wait_for_function('TABLE.V.seats.length===3'); A.wait_for_timeout(400); A.evaluate("document.querySelector('[data-l=go]').click()"); A.wait_for_function('TABLE.V.rd')
        for q in PP: q.evaluate("TABLE.D.send({a:'ready'})")
        A.wait_for_selector('#hd'); A.wait_for_timeout(1500); A.evaluate("APP.dlg()")
        for q in PP: q.evaluate("window._k=setInterval(()=>{if(TABLE.mine&&TABLE.mine())TABLE.act('draw',{m:1})},27000)")
    PEER=open('/home/claude/vid/g/film.py').read().split('PEER="')[1].split('"\n')[0].replace('\\"','"')
    if want('call'):
        [q.evaluate(PEER,ids[0]) for q in PP[1:]]
        T=d['call']; R.start(); R.at(.7); tap(A,'[data-t=cam]')
        for q in (B,C):
            try: q.wait_for_selector('#askc [data-k=v]',timeout=2500); q.evaluate("document.querySelector('#askc [data-k=v]').click()")
            except Exception as e: print('askc yoʻq')
        R.skip("[...document.querySelectorAll('#vbg video')].filter(v=>v.videoWidth>0&&!v.paused).length>=2"); R.stop(f'c/{l}_call',T+P); A.screenshot(path=W+f'c/{l}_call.png')
    if want('fun'):
        A.wait_for_timeout(300); T=d['fun']+.4; R.start(); R.at(.25); B.evaluate(f"TABLE.D.send({{a:'chat',x:{json.dumps(SAY[1])}}})"); R.at(.9); tap(A,'#rfs'); R.at(1.8); tap(A,'[data-st="s1-0"]'); R.at(3.0); tap(A,'#rfs'); R.at(3.45); A.evaluate("document.querySelector('[data-tb=rx]')?.click()"); R.at(3.9); tap(A,'[data-rx=r6]'); R.stop(f'c/{l}_fun',max(T+P,6.2))
    if want('more'):
        if A.evaluate("TABLE.open"): 
            for q in PP: q.evaluate("clearInterval(window._k)")
            A.evaluate("TABLE.close?.()"); A.reload(); A.wait_for_function('NET.ok'); A.evaluate("new MutationObserver(()=>{if(document.querySelector('.rqd'))APP.dlg()}).observe(document.querySelector('#dlg'),{childList:true})"); A.evaluate("APP.dlg()")
        A.evaluate("APP.go('mis')"); A.wait_for_timeout(900); T=d['more']+P+.6; R.start(); R.at(T*.34); A.evaluate("APP.go('mktour')"); R.at(T*.67); A.evaluate("APP.go('champs')"); R.stop(f'c/{l}_more',T)
    b.close()
print('XATO',er)

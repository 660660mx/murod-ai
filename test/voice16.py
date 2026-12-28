# 1.6: erkin gaplar, 22 gapli oʻrgatish, begona ovozlar, qoʻngʻiroq vaqtida buyruq (8787)
import json,base64,sys,time
from playwright.sync_api import sync_playwright
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
src=open('/home/claude/go108/test/voice.py').read(); exec(src[src.index('FX='):src.index('\n',src.index('FX='))])
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
T,CMD=json.load(open('/tmp/sz/l.json')); say=lambda q,n:q.evaluate("s=>SAY(s)",base64.b64encode(open(f'/tmp/sz/{n}.wav','rb').read()).decode())
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--autoplay-policy=no-user-gesture-required','--use-fake-ui-for-media-stream','--use-fake-device-for-media-stream','--disable-features=WebRtcHideLocalIpsWithMdns'])
    A=mk(b,'Anvar',105,'m'); B=mk(b,'Lola',107,'f'); ids=[q.evaluate('NET.me.id') for q in (A,B)]; A.on('console',lambda m:print('   ',m.text[:200]) if m.type=='error' else None); A.on('pageerror',lambda m:print('  JS',str(m)[:300]))
    A.evaluate(f"NET.do('add',{{id:'{ids[1]}'}})"); B.wait_for_timeout(500); B.evaluate(f"NET.do('add',{{id:'{ids[0]}'}});APP.dlg()"); A.wait_for_timeout(500)
    for q in (A,B): q.evaluate("APP.dlg();STORE.put('eyeok',1);STORE.put('vcAsk',1)")
    A.evaluate(FX); A.evaluate("VOICE.fetchLang('uz').then(()=>VOICE.start())"); A.wait_for_function("VOICE.st==='on'",timeout=120000); A.evaluate("APP.go('home')"); A.wait_for_timeout(800)
    exp=['friends','tip','howmany','who','misb','misc','back','to','music','money','iqtop',None,None,'home']
    for i,(c,e) in enumerate(zip(CMD,exp)):
        if e is None: continue
        A.evaluate("TABLE.open||(APP.dlg(),APP.go('home'))"); A.wait_for_timeout(350); r=say(A,f'S{i}'); z=A.evaluate("VOICE.last?.c?.a==='ask'?VOICE.last.c.c.a:VOICE.last?.c?.a"); ok(z==e or z=='tap',f'«{c}» → {e}',[z,r,A.evaluate("VOICE.score")]); print('    ',r.get('txt'),r.get('ms'),'ms')
    A.evaluate("APP.dlg();SOC.cur;APP.go('home')")
    # oʻrgatish
    A.evaluate("VOICE.teach()"); A.wait_for_timeout(1500)
    for i in range(len(T)): say(A,f't{i}') if False else A.evaluate("s=>SAY(s)",base64.b64encode(open(f'/tmp/sz/t{i}.wav','rb').read()).decode()); A.wait_for_timeout(500)
    A.wait_for_function("document.querySelector('#dlg').hidden",timeout=20000); m=A.evaluate("({n:VOICE.me?.n,thr:VOICE.me?.thr})"); ok(m['n']==22,'22 gap bilan oʻrgandi',m); print(m)
    A.evaluate("APP.go('home')"); res={}
    for v in 'SMABD':
        L=[]
        for i in (0,1,4,5,10,13):
            A.evaluate("APP.dlg();APP.go('home')"); A.wait_for_timeout(250); r=say(A,f'{v}{i}'); L.append(None if r.get('k') is None else round(r['k'],2))
        res[v]=L; print(v,L,flush=True)
    thr=m['thr']; own=[x for x in res['S'] if x]; oth=[x for k in 'MABD' for x in res[k] if x]; ok(min(own)>thr-.05,'egasi taniladi',min(own)); print('begona oʻtgani:',sum(x>=thr for x in oth),'/',len(oth)); ok(sum(x>=thr for x in oth)<=3,'begona ovoz rad etiladi')
    # video qoʻngʻiroq vaqtida
    A.evaluate("VOICE.cfg.own=0"); rid=A.evaluate("NET.do('mk',{n:2,deal:7,packs:1,mode:'single',stake:0,open:1}).then(r=>{TABLE.enter(r.id);return r.id})"); A.wait_for_function("TABLE.V?.id"); B.evaluate(f"TABLE.enter('{rid}')"); A.wait_for_function('TABLE.V.seats.length===2'); A.evaluate("TABLE.D.send({a:'start'})"); B.wait_for_timeout(500); B.evaluate("TABLE.D.send({a:'ready'})"); A.wait_for_selector('#hd'); B.wait_for_selector('#hd')
    A.evaluate("VOICE.fake=null;VOICE.stop(false);VOICE.start()"); A.wait_for_function("VOICE.st==='on'",timeout=60000)
    A.evaluate("()=>{window.G0=navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);window.GN=0;navigator.mediaDevices.getUserMedia=c=>{if(c.audio)GN++;return G0(c)}}")
    B.click('[data-t=cam]'); A.wait_for_selector('#askc'); A.click('#askc [data-k=v]'); A.wait_for_function("TABLE.rtc?.tr.audio&&TABLE.rtc?.tr.video",timeout=20000); A.wait_for_timeout(1500)
    ok(A.evaluate("GN")==0,'suhbat mikrofonni qayta ochmadi',A.evaluate("GN")); ok(A.evaluate("VOICE.mic&&VOICE.mic.s.getAudioTracks()[0].readyState")=='live','ovozli boshqaruv tinglashda davom etyapti'); ok(A.evaluate("VOICE.mic.s.getAudioTracks()[0].id!==TABLE.rtc.tr.audio.id"),'alohida nusxa')
    A.evaluate("VOICE.stop(false)"); ok(A.evaluate("TABLE.rtc.tr.audio.readyState")=='live','ovozli boshqaruv oʻchsa suhbat uzilmaydi'); A.evaluate("VOICE.start()"); A.wait_for_function("VOICE.st==='on'&&VOICE.mic",timeout=60000); ok(A.evaluate("GN")==0,'qoʻngʻiroq ichida yoqilsa ham nusxa olinadi')
    A.evaluate(FX); A.evaluate("VOICE.stop(false);VOICE.start()"); A.wait_for_function("VOICE.st==='on'",timeout=60000); A.wait_for_timeout(500)
    for i,e in ((3,'who'),(2,'howmany'),(1,'tip')): r=say(A,f'S{i}'); ok(r.get('a') in (e,'tap'),f'qoʻngʻiroqda «{CMD[i]}»',r); A.evaluate("APP.dlg()")
    A.screenshot(path=O+'vv_call.png'); print('XATO:',er)

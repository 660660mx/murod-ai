# 1.4: ovozli boshqaruv brauzerda, haqiqiy model va sintez qilingan ovozlar bilan
import sys,json,base64,time
from playwright.sync_api import sync_playwright
O='/home/claude/go108/test/shots/'; er=[]; A0='/home/claude/vt/a/'
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s+' '+str(x))
FX="""()=>{const c=window.FA=new AudioContext(),d=c.createMediaStreamDestination(),g=c.createGain();const n=c.createBufferSource(),b=c.createBuffer(1,c.sampleRate*2,c.sampleRate),x=b.getChannelData(0);for(let i=0;i<x.length;i++)x[i]=(Math.random()-.5)*.002;n.buffer=b;n.loop=true;n.connect(d);n.start();VOICE.fake=d.stream;window.SAY=async(s)=>{const a=await c.decodeAudioData(Uint8Array.from(atob(s),z=>z.charCodeAt(0)).buffer),q=c.createBufferSource();q.buffer=a;q.connect(d);VOICE.last=null;let t=0;q.start();await new Promise(r=>q.onended=r);t=performance.now();for(let i=0;i<80&&!VOICE.last;i++)await new Promise(r=>setTimeout(r,50));const w=performance.now()-t;await new Promise(r=>setTimeout(r,350));const l=VOICE.last;return l?{txt:l.r?.text,a:l.c?.a,k:l.k,w:Math.round(w),ms:l.ms}:{w}}}"""
L=json.load(open(A0+'list.json'))
def say(q,l,v,t): return q.evaluate("s=>SAY(s)",base64.b64encode(open(f'{A0}{l}{v}_{L[l].index(t)}.wav','rb').read()).decode())
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--autoplay-policy=no-user-gesture-required','--use-fake-ui-for-media-stream','--use-fake-device-for-media-stream'])
    A=mk(b,'Murodjon',105,'m'); A.on('console',lambda m:print('   ',m.text[:200]) if m.type in('error','warning') and 'Ignoring word' not in m.text else None); A.evaluate(FX); sh=lambda n:A.screenshot(path=O+n+'.png')
    A.evaluate("APP.go('settings')"); A.wait_for_timeout(300); A.evaluate("document.querySelector('#vcs').scrollIntoView()"); sh('v_set')
    A.evaluate("VOICE.toggle()"); A.wait_for_timeout(200); sh('v_dl'); t=time.time(); A.click('#dlg [data-y]'); A.wait_for_timeout(400); sh('v_dl2'); A.wait_for_function("VOICE.st==='on'",timeout=90000); print('yuklash va ochilish',round(time.time()-t,1),'s'); A.wait_for_timeout(500); ok(A.evaluate("!!document.querySelector('.tch')"),'ovoz oʻrgatish oynasi'); sh('v_teach'); A.click('#dlg [data-x]')
    A.evaluate("APP.go('home')"); A.wait_for_timeout(500)
    for t,pg in (('doʻstlar','friends'),('missiyalar','mis'),('orqaga','home'),('sozlamalar','settings'),('turnir ochish','mktour'),('toʻrt kishilik','create'),('yetti karta','create')):
        r=say(A,'uz',0,t); ok(A.evaluate('APP.page')==pg,f'«{t}» → {pg}',r); print('    ',r)
    ok(A.evaluate('S0=STORE.last,S0.n===4&&S0.deal===7'),'4 kishi, 7 karta',A.evaluate('JSON.stringify(STORE.last)'))
    r=say(A,'uz',1,'yetti karta'); print('    ',r); A.evaluate("STORE.last.on=0;STORE.last.stake=0;STORE.save();APP.go('create',true)"); A.wait_for_timeout(300); r=say(A,'uz',1,'boshlash'); A.wait_for_timeout(500); ok(A.evaluate('TABLE.open'),'«boshlash» oʻyinni ochdi',r)
    setH=lambda h,top:A.evaluate(f"(()=>{{const g=TABLE.D.g;document.querySelector('#dlg:not([hidden]) [data-x]')?.click();if(g.phase!=='play'){{g.deal();}}g.p.forEach((p,i)=>{{if(i)p.hand=[1,2,3,10,11,12,20,21,22]}});g.p[0].hand={h};g.turn=0;g.pile=[{top}];g.wild=null;g.pend=null;g.cover=false;g.drew=false;TABLE.D.go()}})()")
    # karta: shox*9+daraja; ♠0 ♥1 ♦2? engine tartibi C.SUIT
    names=A.evaluate("[...Array(36).keys()].map(c=>CARDS.RN[E108.rankOf(c)]+'♠♥♣♦'[E108.suitOf(c)])"); I=lambda n:names.index(n); hand=lambda *a:json.dumps([I(x) for x in a]); print(names[:4],names[18:20])
    for t,c,top in (('yetti chir','7♣','9♣'),('olti olma','6♥','8♥'),('sakkiz gʻisht','8♦','9♦'),('oʻn qora','10♠','J♠'),('valet chir','J♣','K♣'),('toʻqqiz pika','9♠','Q♠'),('karol pika','K♠','7♠'),('tuz gʻisht','A♦','10♦')):
        for v in (0,1):
            setH(hand(c,'7♥' if c!='7♥' else '8♥','10♣','Q♦','K♥'),I(top)); A.wait_for_timeout(500); r=say(A,'uz',v,t); s=A.evaluate(f"!TABLE.D.g.p[0].hand.includes({I(c)})"); ok(s,f'«{t}» {v}',r); 
            if v==0: print('    ',r)
    for v in (0,1):
        setH(hand('Q♠','7♥','10♣'),I('9♠')); A.wait_for_timeout(500); r=say(A,'uz',v,'dama pika chir'); ok(A.evaluate(f"!TABLE.D.g.p[0].hand.includes({I('Q♠')})"),f'dama pika → chir {v}',r); w=A.evaluate('TABLE.D.g.wild'); print('    rang',w)
    setH(hand('K♥','7♥','10♣'),I('9♠')); A.wait_for_timeout(500); r=say(A,'uz',0,'yetti chir'); ok(A.evaluate("TABLE.D.g.p[0].hand.length===3"),'qoʻlda yoʻq karta tashlanmadi',r); sh('v_no')
    setH(hand('K♥','7♥','10♣'),I('9♠')); A.wait_for_timeout(1200); r=say(A,'uz',0,'olaman'); ok(A.evaluate("TABLE.D.g.p[0].hand.length>=4"),'«olaman»',r); A.wait_for_timeout(600)
    setH(hand('K♥','7♥'),I('9♠')); r=say(A,'uz',1,'bitta qoldi'); ok(r['a']=='one','«bitta qoldi»',r)
    n0=A.evaluate("TABLE.D.g.p[0].hand.length")
    for t in ('bugun havo juda yaxshi ekan','kel ertaga choyxonaga boramiz','nima gap tinchlikmi'):
        for v in (0,1): r=say(A,'uz',v,t); ok(not r.get('a') or r['a']=='low','oddiy gap bajarilmadi: '+t,r)
    # egasini tanish: Sardor oʻrgatiladi, Madina rad etiladi
    A.evaluate("VOICE.teach()"); A.wait_for_timeout(800)
    for t in ('sakkiz gʻisht','kel ertaga choyxonaga boramiz','bugun havo juda yaxshi ekan','turnir ochish','taslim boʻlish','nima gap tinchlikmi','toʻrt kishilik','dama pika chir'):
        if not A.evaluate("!!document.querySelector('.tch')"): break
        A.evaluate("s=>SAY(s)",base64.b64encode(open(f"{A0}uz0_{L['uz'].index(t)}.wav",'rb').read()).decode())
    ok(A.evaluate("!!VOICE.me"),'ovoz oʻrganildi',A.evaluate("document.querySelector('.tch')?.innerText")); print('chegara',A.evaluate("VOICE.me?.thr"))
    for v in (0,1):
        G=0
        for t,c,top in (('yetti chir','7♣','9♣'),('oʻn qora','10♠','J♠'),('sakkiz gʻisht','8♦','9♦'),('karol pika','K♠','7♠')):
            setH(hand(c,'7♥','10♣','Q♦','K♥'),I(top)); A.wait_for_timeout(500); r=say(A,'uz',v,t); G+=A.evaluate(f"!TABLE.D.g.p[0].hand.includes({I(c)})"); print('    ',v,t,r)
        ok(G==4 if v==0 else G==0,('egasi 4/4' if v==0 else 'begona 0/4 oʻtdi'),G)
    A.evaluate("VOICE.cfg.own=0"); A.evaluate("VOICE.toggle();TABLE.D.stop();")
    # oflayn va rus, ingliz
    for l,T in (('ru',[('шесть черви','6♥'),('туз крести','A♣'),('валет бубны','J♦'),('семь крести','7♣'),('дама пики','Q♠')]),('en',[('seven clubs','7♣'),('ace of clubs','A♣'),('jack of diamonds','J♦'),('six hearts','6♥'),('queen of spades','Q♠')])):
        A.evaluate(f"VOICE.fetchLang('{l}')"); A.context.set_offline(True); A.evaluate(f"(()=>{{VOICE.cfg.l='{l}';VOICE.cfg.sel=1;VOICE.start()}})()"); A.wait_for_function("VOICE.st==='on'",timeout=60000); A.wait_for_timeout(400)
        for t,c in T:
            for v in (0,1):
                import os
                if not os.path.exists(f"{A0}{l}{v}_{L[l].index(t)}.wav"): continue
                setH(hand(c,'7♥' if c!='7♥' else '8♥','10♦','K♥'),I('9'+c[-1])); A.wait_for_timeout(400); r=say(A,l,v,t); top=A.evaluate(f"!TABLE.D.g.p[0].hand.includes({I(c)})"); ok(top or (c=='Q♠' and A.evaluate("!!document.querySelector('.su4')")),f'{l}{v} «{t}»',r); A.evaluate("document.querySelector('#dlg:not([hidden]) [data-x]')?.click()")
        A.evaluate("VOICE.stop()"); A.context.set_offline(False)
    print('xotira MB',A.evaluate("performance.memory.usedJSHeapSize/1e6"))
    b.close()
print('XATO:',len(er),er)

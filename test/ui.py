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
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-features=WebRtcHideLocalIpsWithMdns'])
    A=mk(b,'Murodjon',14,'m'); B=mk(b,'Lola',3,'f'); sh=lambda pg,n:pg.screenshot(path=O+n+'.png'); A.wait_for_timeout(600); sh(A,'1home')
    A.click('[data-go=friends]'); A.wait_for_selector('.pg .seg'); A.click('[data-v=find]'); A.wait_for_selector('#fq'); A.click('[data-g=fg] [data-v=f]'); A.wait_for_timeout(500); sh(A,'2find'); A.click('[data-act=add]'); B.wait_for_timeout(500); B.evaluate("APP.go('friends')"); B.click('[data-act=add]'); A.wait_for_timeout(400)
    A.click('[data-v=list]'); A.wait_for_timeout(500); A.click('[data-act=dm]'); A.wait_for_selector('#cx'); A.fill('#cx','Salom! Oʻynaymizmi?'); A.click('[data-act=csend]'); A.click('[data-act=stk]'); A.click('[data-stk="s7-1"]'); A.set_input_files('#cf',O+'1home.png'); A.wait_for_timeout(1500)
    lid=B.evaluate("NET.do('chats').then(r=>r.list[0].id)"); B.evaluate(f"SOC.openChat('{lid}','Murodjon')"); B.wait_for_selector('#cx'); B.fill('#cx','Ha, boshla'); B.press('#cx','Enter'); A.wait_for_timeout(700); sh(A,'3chat')
    # video qoʻngʻiroq
    A.click('[data-hd=cam]'); B.wait_for_selector('.rng'); B.click('[data-a=y]'); t=time.time()
    try:
        for q in (A,B): q.wait_for_function("[...document.querySelectorAll('#call video')].filter(v=>v.videoWidth>0&&v.style.display!=='none').length>=2",timeout=20000)
        print('✓ video qoʻngʻiroq ulandi, %.1f s'%(time.time()-t))
    except Exception as e: print('✗ video',A.evaluate("document.querySelector('#call')?.innerText"),str(e)[:80])
    A.wait_for_timeout(500); sh(A,'4call'); A.click('[data-k=end]'); B.evaluate("document.querySelector('[data-k=end]')?.click()"); 
    # birga oʻyin
    A.evaluate("APP.go('create')"); A.wait_for_timeout(200); A.evaluate("Object.assign(STORE.last,{on:1,team:1,ts:2,deal:5,packs:1,stake:500,mode:'single',pct:70});APP.go('create')"); sh(A,'5create'); A.click('#start'); A.wait_for_selector('.lb1'); A.wait_for_timeout(500); rid=A.evaluate("TABLE.V.id"); A.click('[data-l=inv]'); A.click('#dlg [data-i]'); B.wait_for_selector('#dlg [data-a=y]'); B.click('#dlg [data-a=y]'); B.wait_for_selector('.lb1'); A.click('#dlg [data-x]'); A.click('[data-l=fill]'); A.wait_for_timeout(500); sh(A,'6lobby'); A.click('[data-l=go]'); A.wait_for_function('TABLE.V.rd'); [q.evaluate("TABLE.D.send({a:'ready'})") for q in (A,B)]; A.wait_for_selector('#hd'); A.wait_for_timeout(900)
    A.click('[data-t=cam]'); B.wait_for_selector('#askc'); B.click('#askc [data-k=v]'); 
    try: B.wait_for_function("[...document.querySelectorAll('#vbg video')].some(v=>v.videoWidth>0)",timeout=20000); print('✓ oʻyin ichida video keldi')
    except Exception: print('✗ oʻyin ichida video kelmadi')
    B.evaluate("TABLE.D.send({a:'chat',x:'Omad!'})"); A.wait_for_timeout(400); sh(A,'7table'); sh(B,'7tableB'); t=time.time()
    while time.time()-t<150 and A.evaluate("TABLE.V?.st")!='done': bot(A); bot(B); A.wait_for_timeout(150)
    print('oʻyin tugadi',A.evaluate("[TABLE.V?.st,TABLE.V?.v?.score,TABLE.V?.pay]")); A.wait_for_timeout(1300); sh(A,'8end'); A.click('#dlg [data-a=home]'); B.evaluate("document.querySelector('#dlg [data-a=home]')?.click()"); A.wait_for_timeout(500)
    for q in ['open','priv','tours','mktour','leader','items','sponsors','gifts','news','settings','ach','rules','dev','led','stats']:
        A.evaluate(f"APP.go('{q}')"); A.wait_for_timeout(500); sh(A,'p_'+q); ov=A.evaluate("Math.max(...[...document.querySelectorAll('#view *')].filter(e=>e.offsetParent&&!e.closest('.card,svg,.seg')).map(e=>e.getBoundingClientRect().right))"); 
        if ov>413: er.append(f'{q} keng {ov}')
    A.evaluate("Object.assign(STORE.set,{hue:285,sat:70,lite:34,acc:1});STORE.save();APP.go('home')"); A.wait_for_timeout(300); sh(A,'9theme')
    # musiqa oynasi va mashq
    A.evaluate("Object.assign(STORE.last,{on:0,team:0,n:4,packs:1,deal:5,stake:0,level:'mix'});APP.go('create')"); A.click('#start'); A.wait_for_selector('#hd'); A.wait_for_timeout(1500); A.click('[data-t=mus]'); A.wait_for_timeout(300); sh(A,'music'); 
    import wave,struct; w=wave.open('/tmp/q.wav','w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(8000); w.writeframes(b'\0\1'*80000); w.close(); A.set_input_files('#mf','/tmp/q.wav'); A.wait_for_timeout(500); print('musiqa chalinyapti',A.evaluate("MUSIC.on")); A.click('[data-mt=yt]'); A.fill('#yl','https://youtu.be/dQw4w9WgXcQ'); A.click('[data-m=y]'); A.wait_for_timeout(300); print('youtube oynasi',A.evaluate("[...document.querySelectorAll('#ytb')].map(e=>[e.offsetWidth,e.querySelector('iframe').offsetHeight])")); A.click('#ytb [data-y=x]'); t=time.time()
    while time.time()-t<120 and A.evaluate("TABLE.V?.st")!='done': bot(A); A.wait_for_timeout(120)
    A.wait_for_timeout(1200); sh(A,'local'); print('mashq',A.evaluate("[TABLE.V?.st,STORE.log.length]"))
    print('XATOLAR',[e for e in er if 'youtube' not in e.lower() and 'ERR_' not in e]); b.close()

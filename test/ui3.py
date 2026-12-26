import os,sys,time
from playwright.sync_api import sync_playwright
U='http://localhost:8788/'; O='/home/claude/go108/test/shots/'; er=[]
def mk(b,nick,av,sex):
    cx=b.new_context(viewport={'width':412,'height':869},device_scale_factor=1.5,has_touch=True,is_mobile=True,permissions=['camera','microphone']); pg=cx.new_page()
    pg.on('pageerror',lambda e:er.append(nick+': '+str(e))); pg.on('console',lambda m:er.append(nick+': '+m.text[:200]) if m.type in('error','warning') and 'youtube' not in m.text.lower() and 'ERR_' not in m.text else None)
    pg.goto(U); pg.wait_for_selector('#nick0'); pg.evaluate("STORE.set.lang='uz';STORE.save();APP.go('hello')"); pg.fill('#nick0',nick); (av<42 and pg.click('[data-g=avt] [data-v="3"]')); pg.click(f'[data-av="{av}"]'); pg.click(f'[data-g=gender] [data-v="{sex}"]'); pg.click('#adult'); pg.click('#enter'); pg.wait_for_function('NET.ok',timeout=15000); return pg
sh=lambda p,n:p.screenshot(path=O+n+'.png')
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-features=WebRtcHideLocalIpsWithMdns'])
    s=b.new_context().new_page(); s.goto('http://localhost:9099/sfu'); A=mk(b,'Murodjon',14,'m'); B=mk(b,'Lola',3,'f'); C=mk(b,'Vali',12,'m')
    adm="""async([id,s,m])=>{const p=(b,t)=>fetch('/api/admin',{method:'POST',headers:{authorization:'Bearer '+t},body:JSON.stringify(b)}).then(r=>r.json());const k=(await p({m:'login',login:'egasi',pass:'sinov-parol-108'})).token;return p({m:'money',id,star:s,bit:m},k)}"""
    A.evaluate(adm,[A.evaluate('NET.me.id'),90000,9000000]); A.evaluate("NET.do('me')"); A.wait_for_timeout(300)
    A.evaluate("APP.go('items')"); A.wait_for_selector('.shop.a3'); A.wait_for_timeout(700); sh(A,'n_ava1'); A.evaluate("document.querySelector('#view').scrollTop=99999"); A.wait_for_timeout(700); sh(A,'n_ava2')
    A.click('[data-act=buy][data-id=a41]'); A.wait_for_timeout(300); sh(A,'n_buyq'); A.click('#dlg [data-y]'); A.wait_for_function("NET.me.av==='41'"); A.click('[data-g=it] [data-v=prem]'); A.wait_for_selector('.pm'); A.wait_for_timeout(300); sh(A,'n_prem0'); A.click('[data-act=buy]'); A.click('#dlg [data-y]'); A.wait_for_selector('.chips.e'); A.click('[data-e="👑"]'); A.wait_for_function("NET.me.emo==='👑'"); A.wait_for_timeout(300); sh(A,'n_prem1'); A.evaluate("APP.go('home')"); A.wait_for_timeout(300); sh(A,'n_home')
    ids=[q.evaluate('NET.me.id') for q in (A,B,C)]
    for q in (B,C): q.evaluate(f"NET.do('add',{{id:'{ids[0]}'}})"); A.evaluate(f"NET.do('add',{{id:'{q.evaluate('NET.me.id')}'}})"); A.wait_for_timeout(200)
    # yulduz sovgʻasi
    A.evaluate(f"SOC.prof('{ids[1]}')"); A.wait_for_selector('.pf'); A.wait_for_timeout(300); sh(A,'n_prof'); A.click('[data-a=s]'); A.click('[data-n="500"]'); sh(A,'n_give'); A.click('#dlg [data-ok]'); A.wait_for_timeout(150); sh(A,'n_give2'); A.click('#dlg [data-y]'); B.wait_for_selector('.gfb'); B.wait_for_timeout(300); sh(B,'n_got'); B.click('#dlg button'); print('yulduz',B.evaluate('NET.me.star'))
    A.evaluate("APP.go('leader')"); A.wait_for_selector('[data-g=tb]'); A.click('[data-g=tb] [data-v=star]'); A.wait_for_timeout(600); sh(A,'n_leader')
    # guruh taklifi
    gid=A.evaluate("NET.do('mkchat',{name:'108 ustalari',k:'group',open:0}).then(r=>r.id)"); A.evaluate(f"SOC.openChat('{gid}','108 ustalari')"); A.wait_for_selector('#cx'); A.click('[data-hd=mem]'); A.wait_for_selector('[data-iv]'); A.wait_for_timeout(200); sh(A,'n_mem'); A.click('[data-iv]'); A.wait_for_selector('.ub'); A.click('.ub >> nth=0'); A.click('.ub >> nth=1'); sh(A,'n_inv'); A.click('#dlg [data-ok]')
    for q in (B,C):
        q.wait_for_timeout(400); dm=q.evaluate("NET.do('chats').then(r=>r.list[0].id)"); q.evaluate(f"SOC.openChat('{dm}','Murodjon')"); q.wait_for_selector('.iv'); q.wait_for_timeout(200); sh(q,'n_iv'); q.click('[data-act=jcode]'); q.wait_for_function(f"APP.page==='chat-{gid}'")
    B.fill('#cx','Salom hammaga'); B.press('#cx','Enter'); A.fill('#cx','Boshladik!'); A.press('#cx','Enter'); B.wait_for_timeout(500); sh(B,'n_group')
    # guruh qoʻngʻirogʻi media server orqali
    A.click('[data-hd=cam]')
    for q in (B,C): q.wait_for_selector('.rng'); q.click('[data-a=y]')
    t=time.time()
    for q,nm in ((A,'A'),(B,'B'),(C,'C')):
        try: q.wait_for_function("[...document.querySelectorAll('#call video')].filter(v=>v.videoWidth>0&&v.style.display!=='none').length>=3",timeout=25000); print('✓',nm,'3 ta video, %.1f s'%(time.time()-t))
        except Exception: print('✗',nm,q.evaluate("[...document.querySelectorAll('#call video')].map(v=>v.videoWidth)"))
    sh(A,'n_call'); 
    for q in (A,B,C): q.evaluate("document.querySelector('[data-k=end]')?.click()")
    # 12 kishilik stol, media server, yulduz stoli shakli
    A.evaluate("Object.assign(STORE.last,{on:1,cur:'s',team:0,n:4,stake:50});APP.go('create')"); A.wait_for_timeout(300); A.evaluate("document.querySelector('#view').scrollTop=9999"); sh(A,'n_create')
    A.evaluate("Object.assign(STORE.last,{on:1,cur:'b',team:0,n:12,deal:5,packs:3,stake:0,mode:'single',pct:70});APP.go('create')"); A.click('#start'); A.wait_for_selector('.lb1'); A.click('[data-l=inv]'); A.wait_for_selector('#dlg [data-i]'); A.wait_for_timeout(200); sh(A,'n_tinv'); A.click(f'#dlg [data-i="{ids[1]}"]'); B.wait_for_selector('#dlg [data-a=y]'); B.click('#dlg [data-a=y]'); B.wait_for_selector('.lb1'); A.click('#dlg [data-x]'); A.click('[data-l=fill]'); A.wait_for_timeout(500); sh(A,'n_lobby'); A.click('[data-l=go]'); A.wait_for_function('TABLE.V.rd'); [q.evaluate("TABLE.D.send({a:'ready'})") for q in (A,B)]; A.wait_for_selector('#hd'); A.wait_for_timeout(700)
    A.click('[data-t=cam]'); B.wait_for_selector('#askc'); B.click('#askc [data-k=v]')
    try: B.wait_for_function("[...document.querySelectorAll('#vbg video')].some(v=>v.videoWidth>0)",timeout=20000); print('✓ 12 kishilik stolda video (SFU)')
    except Exception: print('✗ katta stolda video kelmadi')
    B.wait_for_timeout(300); sh(B,'n_big'); 
    # 15 soniya: kim yurmasa navbat oʻtadi
    B.wait_for_function("TABLE.V.v.turn===TABLE.V.me",timeout=120000); B.wait_for_timeout(1500); sh(B,'n_sec'); t=time.time(); B.wait_for_function("document.querySelector('#ms.hot')"); sh(B,'n_hot'); B.wait_for_function("TABLE.V.v.turn!==TABLE.V.me",timeout=20000); print('navbat oʻtdi, %.1f s'%(time.time()-t+1.5))
    A.evaluate("TABLE.D.quit()"); B.evaluate("TABLE.D.quit()"); A.reload(); A.wait_for_function('NET.ok'); 
    # mashq: 15 soniya va kuchli bot
    A.evaluate("Object.assign(STORE.last,{on:0,team:0,n:2,packs:1,deal:5,stake:0,level:'pct',pct:100});APP.go('create')"); A.click('#start'); A.wait_for_selector('#hd'); A.wait_for_function("TABLE.V.v.turn===0"); A.wait_for_timeout(400); sh(A,'n_local'); t=time.time(); A.wait_for_function("TABLE.V.v.turn!==0||TABLE.V.v.phase!=='play'",timeout=35000); print('mashqda oʻtdi %.1f s'%(time.time()-t+.4)); A.wait_for_function("TABLE.V.v.turn===0||TABLE.V.v.phase!=='play'",timeout=10000); print('bot yurdi')
    A.click('[data-t=mus]'); A.wait_for_timeout(300)
    import wave
    fs=[]
    for i in (1,2,3): f=f'/tmp/Qoshiq {i}.wav'; w=wave.open(f,'w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(8000); w.writeframes(b'\0\1'*160000); w.close(); fs.append(f)
    A.set_input_files('#mf',fs); A.wait_for_timeout(700); sh(A,'n_mus'); A.click('[data-m=n]'); A.wait_for_timeout(300); print('musiqa',A.evaluate("[MUSIC.on,document.querySelector('.ml .on').innerText]")); A.click('[data-mt=yt]'); A.fill('#yl','Ozodbek'); A.click('[data-m=y]'); A.wait_for_selector('.ml [data-yt]'); sh(A,'n_yt'); A.click('.ml [data-yt="0"]'); A.wait_for_timeout(400); sh(A,'n_ytb'); A.click('#ytb [data-y="1"]'); A.wait_for_timeout(300); print('yt',A.evaluate("document.querySelector('#ytb iframe').src.slice(0,60)")); A.evaluate("MUSIC.yt('Zoʻr qoʻshiq https://youtu.be/dQw4w9WgXcQ?si=1')"); A.reload(); A.wait_for_function('NET.ok'); A.evaluate("MUSIC.open()"); A.wait_for_timeout(500); print('roʻyxat saqlandi',A.evaluate("document.querySelectorAll('.ml>div').length"))
    print('XATOLAR',er); b.close()

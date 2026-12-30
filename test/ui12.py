# 1.2 yangiliklari: ikki telefon, haqiqiy server
import os,time
from playwright.sync_api import sync_playwright
import importlib.util
O='/home/claude/go108/test/shots/'; er=[]
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
wait2=lambda q:q.wait_for_function('TABLE.V.rd')
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-features=WebRtcHideLocalIpsWithMdns'])
    A=mk(b,'Murodjon',105,'m'); 
    B=b.new_context(viewport={'width':412,'height':869},device_scale_factor=1.5,has_touch=True,is_mobile=True,permissions=['camera','microphone']).new_page(); B.on('pageerror',lambda e:er.append('B '+str(e)))
    B.goto(U); B.wait_for_selector('#nick0'); B.evaluate("STORE.put('gd20',1);STORE.put('shr1',1);STORE.set.lang='uz';STORE.save();APP.go('hello')"); B.click('[data-g=gender] [data-v=f]'); B.fill('#nick0','Lola'); B.click('[data-g=avt] [data-v=f]'); B.wait_for_timeout(300); B.screenshot(path=O+'a_hello.png'); B.click('[data-av="154"]'); B.click('#adult'); B.click('#enter'); B.wait_for_function('NET.ok'); B.evaluate("STORE.put('eyeok',1)")
    sh=lambda pg,n:pg.screenshot(path=O+n+'.png'); A.wait_for_timeout(700); sh(A,'a_home'); A.click('#qk'); A.wait_for_timeout(300); sh(A,'a_quick'); A.click('[data-do=qb]'); A.wait_for_selector('#hd'); A.wait_for_timeout(1500); sh(A,'a_soft')
    print('raqib',A.evaluate("TABLE.V.seats.map(x=>[x.name,x.pct,x.soft])")); A.click('.pl'); A.wait_for_timeout(200); sh(A,'a_softprof'); A.click('#dlg .btn.go')
    A.click('#rfs'); A.wait_for_timeout(700); sh(A,'a_stk'); A.click('[data-st="s7-0"]'); A.wait_for_timeout(700); sh(A,'a_stkshow'); A.click('#rfs'); A.click('[data-pk=s5]'); A.wait_for_timeout(300); sh(A,'a_stk5'); A.click('[data-tb=rx]'); A.wait_for_timeout(500); sh(A,'a_rx'); A.click('[data-rx=r6]'); A.wait_for_timeout(420); sh(A,'a_rx1'); A.wait_for_timeout(700); sh(A,'a_rx2')
    t=time.time()
    while time.time()-t<150 and A.evaluate("TABLE.V?.st")!='done': bot(A); A.wait_for_timeout(120)
    print('oddiy raqib oʻyini',A.evaluate("TABLE.V?.st")); A.wait_for_timeout(3000); sh(A,'a_softend'); A.evaluate("(document.querySelector('#dlg [data-a=home]')||document.querySelector('#dlg [data-x]'))?.click()")
    # stol: rozilik bilan video
    A.evaluate("NET.do('mk',{n:2,deal:7,open:0}).then(r=>{window.rid=r.id;TABLE.enter(r.id)})"); A.wait_for_function("window.rid&&TABLE.V?.id"); rid=A.evaluate("rid"); B.evaluate(f"TABLE.enter('{rid}')"); A.wait_for_function("TABLE.V.seats.length===2"); A.wait_for_timeout(300); sh(A,'a_lobby'); A.click('[data-l=go]'); wait2(A); [q.evaluate("TABLE.D.send({a:'ready'})") for q in (A,B)]; B.wait_for_selector('#hd'); A.wait_for_selector('#hd'); A.wait_for_timeout(500)
    A.click('[data-t=cam]'); B.wait_for_selector('#askc'); B.wait_for_timeout(300); sh(B,'a_ask'); print('rozilikkacha B ga video',B.evaluate("document.querySelectorAll('#vbg video').length")); B.click('#askc [data-k=v]')
    for q,n in((A,'A'),(B,'B')):
        try: q.wait_for_function("[...document.querySelectorAll('#vbg video')].some(v=>v.videoWidth>0)",timeout=20000); print('✓ fon video',n)
        except Exception: print('✗ fon video',n,q.evaluate("[TABLE.V.seats.map(x=>[x.cl,x.cam,x.mic])]"))
    A.wait_for_timeout(600); sh(A,'a_video'); sh(B,'a_videoB'); print('ovoz',A.evaluate("[...document.querySelectorAll('.gt [data-t]')].map(x=>x.dataset.t+x.classList.contains('ac'))"))
    B.evaluate("TABLE.D.send({a:'chat',x:'salom'})"); A.click('#rfl'); A.wait_for_selector('#rpx'); sh(A,'a_rep'); A.click('#dlg [data-ok]'); A.wait_for_timeout(1500); print('shikoyat',A.inner_text('#tst'))
    A.click('#rfs'); A.click('[data-tb=gf]'); A.wait_for_timeout(700); sh(A,'a_gift'); A.click('[data-gf=g2]'); B.wait_for_selector('#gfx'); B.wait_for_timeout(1200); sh(B,'a_gift2'); B.wait_for_timeout(2600)
    A.evaluate("document.querySelector('[data-t=hang]').click()"); A.wait_for_timeout(600); print('uzildi',A.evaluate("!!document.querySelector('#vbg')"),B.evaluate("!!document.querySelector('#vbg')"))
    # youtube oʻlchami
    A.evaluate("MUSIC.yt('https://youtu.be/dQw4w9WgXcQ')"); Z="[document.querySelector('#ytb').offsetWidth,document.querySelector('#ytb iframe').offsetHeight]"; z=[A.evaluate(Z)]; A.wait_for_timeout(200); sh(A,'a_yt'); 
    for _ in range(3): A.click('[data-y=z]'); z.append(A.evaluate(Z))
    print('youtube',z); A.click('[data-y=x]'); A.evaluate("TABLE.back()"); A.click('#dlg [data-a=g]'); A.wait_for_timeout(1800)
    for q in (A,B): q.evaluate("document.querySelector('#dlg [data-a=home]')?.click()")
    # chat
    A.evaluate("NET.do('find',{q:'Lola'}).then(r=>NET.do('dm',{id:r.list[0].id})).then(r=>{window.cid=r.id;SOC.openChat(r.id,'Lola')})"); A.wait_for_selector('#cx'); cid=A.evaluate("cid"); B.evaluate(f"SOC.openChat('{cid}','Murodjon')"); B.wait_for_selector('#cx'); A.fill('#cx','Qalaysiz?'); A.press('#cx','Enter'); B.wait_for_selector('.mg'); B.type('#cx','Yax'); A.wait_for_function("document.querySelector('#typ').textContent",timeout=4000); print('yozmoqda:',A.inner_text('#typ')); B.click('.mg'); B.click('[data-a=re]'); B.fill('#cx','Yaxshi, rahmat'); B.press('#cx','Enter'); A.wait_for_selector('.rq'); A.click('[data-act=stk]'); A.click('[data-stk="s7-5"]'); A.click('[data-act=att]'); A.wait_for_timeout(200); sh(A,'a_att'); A.click('[data-a=vn]'); A.wait_for_selector('#rnd video'); A.wait_for_timeout(2600); sh(A,'a_round'); A.click('#rnd [data-k=s]'); B.wait_for_selector('.vn',timeout=15000); A.click('[data-hd=ttl]'); A.wait_for_timeout(200); sh(A,'a_ttl'); A.click('[data-n="3600"]'); A.fill('#cx','Bu oʻchadi'); A.press('#cx','Enter'); A.wait_for_timeout(900); sh(A,'a_chat'); sh(B,'a_chatB')
    # missiya, reyting, taklif, ogohlantirish
    A.evaluate("APP.go('mis')"); A.wait_for_selector('.ms1'); A.wait_for_timeout(300); sh(A,'a_mis'); A.click('[data-mis="1"]'); A.wait_for_selector('#hd'); A.wait_for_timeout(900); sh(A,'a_mis1'); t=time.time()
    while time.time()-t<150 and A.evaluate("TABLE.V?.st")!='done': bot(A); A.wait_for_timeout(120)
    A.wait_for_timeout(1500); sh(A,'a_misend'); print('missiya',A.evaluate("document.querySelector('#msr')?.innerText")); A.evaluate("(document.querySelector('#dlg [data-a=home]')||document.querySelector('#dlg [data-x]'))?.click()")
    for q in ['ball','games','time','money','wp','mis']: A.evaluate(f"APP.go('leader')"); A.wait_for_selector('[data-g=tb]'); A.click(f'[data-g=tb] [data-v={q}]'); A.wait_for_timeout(350); sh(A,'a_top_'+q)
    tk=A.evaluate("fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({m:'login',login:'egasi',pass:'sinov-parol-108'})}).then(r=>r.json()).then(r=>r.token)"); bid=B.evaluate("NET.me.id"); A.evaluate(f"fetch('/api/admin',{{method:'POST',headers:{{'content-type':'application/json',authorization:'Bearer {tk}'}},body:JSON.stringify({{m:'warn',id:'{bid}',x:'Behayo harakat taqiqlanadi'}})}})"); B.wait_for_selector('#dlg .wn'); sh(B,'a_warn'); B.click('[data-y]')
    A.evaluate("APP.go('settings')"); A.wait_for_timeout(400); sh(A,'a_set'); A.evaluate("APP.go('items')"); A.wait_for_selector('[data-g=it]')
    for k in ('stick','gift'): A.click(f'[data-g=it] [data-v={k}]'); A.wait_for_timeout(800); sh(A,'a_shop_'+k)
    for q in ['mis','leader','items','settings','home']:
        A.evaluate(f"APP.go('{q}')"); A.wait_for_timeout(500); ov=A.evaluate("Math.max(...[...document.querySelectorAll('#view *')].filter(e=>e.offsetParent&&!e.closest('.card,svg,.seg')).map(e=>e.getBoundingClientRect().right))")
        if ov>413: er.append(f'{q} keng {ov}')
    print('XATO',[e for e in er if 'youtube' not in e.lower() and 'ERR_' not in e]); b.close()

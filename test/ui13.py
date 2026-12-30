# 1.3 yangiliklari: toʻrtta telefon, haqiqiy server
import sys
from playwright.sync_api import sync_playwright
O='/home/claude/go108/test/shots/'; er=[]
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
TAP="(()=>{const R=self.RTC;self.RTC=class extends R{constructor(...a){super(...a);self.R0=this}}})()"
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '');
    if not c: er.append(s+' '+str(x))
def wait(q,js,ms=15000):
    try: q.wait_for_function(js,timeout=ms); return True
    except Exception: return False
AU="(async()=>{const o={};for(const[i,x]of R0.p){let b=0;(await x.pc.getStats()).forEach(r=>{if(r.type==='inbound-rtp'&&r.kind==='audio')b=r.bytesReceived});o[i]=b}return o})()"
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-features=WebRtcHideLocalIpsWithMdns','--autoplay-policy=no-user-gesture-required'])
    P=[mk(b,n,a,s) for n,a,s in (('Murodjon',105,'m'),('Lola',107,'f'),('Vali',106,'m'),('Aziza',109,'f'))]; A,B,C_,D_=P; sh=lambda q,n:q.screenshot(path=O+n+'.png')
    for q in P: q.evaluate(TAP)
    ids=[q.evaluate('NET.me.id') for q in P]
    # doʻstlar: onlayn tepada
    for q in P[1:]: q.evaluate(f"NET.do('add',{{id:'{ids[0]}'}})"); A.evaluate(f"NET.do('add',{{id:'{q.evaluate('NET.me.id')}'}})")
    D_.evaluate("NET.do('me')"); A.wait_for_timeout(500); A.evaluate("APP.go('friends')"); A.wait_for_timeout(700); sh(A,'d_friends')
    # tezkor
    B.evaluate("NET.do('mk',{n:2,deal:7,open:1,name:'Lola'}).then(r=>TABLE.enter(r.id))"); B.wait_for_function("TABLE.V?.st==='lobby'"); B.wait_for_timeout(300); A.evaluate("APP.home()"); A.wait_for_timeout(300); sh(A,'d_home'); A.click('#qk'); A.wait_for_timeout(800); sh(A,'d_quick'); ok(A.evaluate("!!document.querySelector('#qof button')"),'ochiq taklif koʻrindi'); A.click('#qof button'); ok(wait(B,'TABLE.V?.seats.length===2'),'taklifga bosib kirildi'); [q.evaluate("TABLE.D.send({a:'leave'});TABLE.D.stop();document.querySelector('#game').hidden=true;APP.home()") for q in (A,B)]
    # turnir
    A.evaluate("APP.go('tours')"); A.wait_for_timeout(600); sh(A,'d_tours'); A.evaluate("APP.go('mktour')"); A.wait_for_timeout(500); sh(A,'d_mktour'); A.evaluate("document.querySelector('.scr,#view').scrollTo?.(0,900);scrollTo(0,900)"); A.wait_for_timeout(300); sh(A,'d_mktour2')
    A.evaluate("NET.do('mktour',{v:2,max:4,fee:0,gift:500,deal:5,packs:1,form:'one',vis:'all',name:'Oqshom'}).then(r=>window.tid=r.id)"); A.wait_for_function('window.tid'); A.evaluate("APP.go('tour-'+tid)"); A.wait_for_timeout(700); sh(A,'d_tour')
    code=A.evaluate("NET.do('tour',{id:tid}).then(r=>r.t.code)"); A.evaluate(f"NET.do('invtour',{{id:tid,ids:['{ids[1]}']}})"); ok(wait(B,"document.querySelector('.nte,#dlg .pf')"),'turnirga taklif doʻstga koʻrindi'); B.wait_for_timeout(300); sh(B,'d_tinv')
    C_.goto(U+'?t='+code); C_.wait_for_function('NET.ok'); C_.evaluate(TAP); C_.wait_for_timeout(1200); sh(C_,'d_tlink'); ok(C_.evaluate("!!document.querySelector('[data-do=tjn]')"),'havola turnirni ochdi'); C_.click('[data-do=tjn]')
    for q in (B,D_): q.evaluate(f"NET.do('jointour',{{id:'{A.evaluate('tid')}',code:'{code}'}})")
    ok(all(wait(q,"TABLE.V?.rd",12000) for q in P),'toʻrttalasi oʻzi stolga kirdi, «Tayyor» ekrani'); A.wait_for_timeout(400); sh(A,'d_ready')
    for q in P: q.evaluate("[...document.querySelectorAll('#game .btn.go')].at(-1)?.click()")
    ok(all(wait(q,"TABLE.V?.st==='play'",6000) for q in P),'hamma tayyor – oʻyin boshlandi'); A.wait_for_timeout(800); sh(A,'d_play4')
    # reaksiya, stiker, sovgʻa: hammaga koʻrinadi
    for q in P: q.evaluate("self.SEEN=[];for(const k of ['rx','gift']){const f=FUN[k];FUN[k]=d=>{SEEN.push(k);return f(d)}};new MutationObserver(l=>l.forEach(m=>m.addedNodes.forEach(n=>{const h=n.outerHTML||'';if(/class=\"sfl\"/.test(h))SEEN.push('st')}))).observe(document.querySelector('#game'),{childList:true,subtree:true})")
    A.click('#rfs'); A.wait_for_timeout(400); A.click('[data-st="s7-0"]'); A.wait_for_timeout(500); [sh(q,'d_st'+str(i)) for i,q in enumerate(P)]; A.wait_for_timeout(500)
    A.click('#rfs'); A.click('[data-tb=rx]'); A.wait_for_timeout(300); A.click('[data-rx=r6]'); A.wait_for_timeout(700); [sh(q,'d_rx'+str(i)) for i,q in enumerate(P)]
    for i,q in enumerate(P): s=q.evaluate('SEEN'); ok('st' in s and 'rx' in s,'stiker va reaksiya koʻrindi: '+'ABCD'[i],s)
    # ovoz-video oʻyin ichida
    A.click('[data-t=mic]')
    for q in P[1:]: q.wait_for_selector('#askc'); q.click('#askc [data-k=v]')
    A.wait_for_timeout(500); A.click('[data-t=cam]')
    ok(all(wait(q,"self.R0&&R0.p.size===3&&[...R0.p.values()].every(x=>x.pc.connectionState==='connected')",25000) for q in P),'4 kishi oʻzaro ulandi',[q.evaluate("self.R0?[...R0.p.values()].map(x=>x.pc.connectionState):0") for q in P])
    a0=[q.evaluate(AU) for q in P]; t=time.time(); mv=0
    while time.time()-t<14:
        for q in P: bot(q)
        A.wait_for_timeout(250); mv+=1
    a1=[q.evaluate(AU) if q.evaluate("R0.p.size") else {} for q in P]; ok(all(len(y)==3 and all(y[k]>x.get(k,0)+2000 for k in y) for x,y in zip(a0,a1)),'oʻyin yurayotganda ovoz uzluksiz keldi',(a0,a1)); ok(all(q.evaluate("!!R0.tr.audio") for q in P),'mikrofon oʻchib qolmadi'); ok(wait(A,"[...document.querySelectorAll('#game video')].filter(v=>v.videoWidth>0).length>=4",9000),'oʻyinda 4 video'); A.wait_for_timeout(300); sh(A,'d_vid')
    ov=A.evaluate("(()=>{const v=[...document.querySelectorAll('#vbg video')];const h=document.querySelector('[data-c]')?.getBoundingClientRect();const e=h&&document.elementFromPoint(h.left+12,h.top+30);return !!v.length&&!e?.closest('[data-c]')})()"); ok(not ov,'video kartalarni yopmaydi')
    # navbatsiz
    r=None
    for _ in range(40):
        q=next((q for q in P if q.evaluate("TABLE.V?.st==='play'&&TABLE.V.v.phase==='play'&&TABLE.V.v.turn!==TABLE.V.v.i&&TABLE.V.v.hand.length>1")),None)
        if not q: A.wait_for_timeout(300); continue
        q.wait_for_timeout(900)
        if q.evaluate("TABLE.V.v.turn===TABLE.V.v.i"): continue
        n=q.evaluate("TABLE.V.v.hand.length"); q.evaluate("document.querySelector('#ac').click()"); q.wait_for_timeout(500); r=(n,q.evaluate("TABLE.V.v.hand.length")); sh(q,'d_early'); break
    ok(r and r[1]==r[0]+1,'navbatsiz karta olish: +1',r)
    # tarmoq uzilib ulanishi
    B.evaluate("TABLE.D&&0"); 
    # oxiri
    t=time.time()
    while time.time()-t<330 and A.evaluate("TABLE.V?.st")=='play':
        for q in P: bot(q)
        A.wait_for_timeout(100)
    ok(A.evaluate("TABLE.V?.st")!='play','oʻyin tugadi'); A.wait_for_timeout(1500); sh(A,'d_end')
    for q in P: q.evaluate("document.querySelector('#dlg [data-a=home]')?.click()"); 
    A.wait_for_timeout(600); A.evaluate("APP.go('tour-'+tid)"); A.wait_for_timeout(700); sh(A,'d_tourend')
    # zaxira yoʻl: toʻgʻridan-toʻgʻri ulanish yoʻq deb
    for q in P[:2]: q.evaluate("self.RELAY_ONLY=true")
    A.evaluate("NET.do('mk',{n:2,deal:7,open:0}).then(r=>{window.rid=r.id;TABLE.enter(r.id)})"); A.wait_for_function("window.rid&&TABLE.V?.id"); B.evaluate(f"TABLE.enter('{A.evaluate('rid')}')"); A.wait_for_function("TABLE.V.seats.length===2"); A.wait_for_timeout(300); A.evaluate("TABLE.D.send({a:'start'})"); wait(A,'TABLE.V.rd'); [q.evaluate("TABLE.D.send({a:'ready'})") for q in (A,B)]; A.wait_for_selector('#hd'); B.wait_for_selector('#hd'); A.click('[data-t=cam]'); B.wait_for_selector('#askc'); B.click('#askc [data-k=v]')
    LV="(()=>{const x=[...R0.p.values()][0];return x?.ear&&x.ear.t>0&&(R0.lv?.get([...R0.p.keys()][0])||0)>Date.now()-1500})()"
    ok(all(wait(q,LV,15000) for q in (A,B)),'zaxira yoʻl: ovoz server orqali keldi'); ok(all(wait(q,"[...document.querySelectorAll('#vbg video')].some(v=>v.videoWidth>0)",15000) for q in (A,B)),'zaxira yoʻl: video server orqali keldi'); A.wait_for_timeout(800); sh(A,'d_relay')
    for q in (A,B): q.evaluate("self.RELAY_ONLY=false;R0.route()")
    ok(all(wait(q,"[...R0.p.values()].every(x=>!x.ear&&x.pc.connectionState==='connected')&&!R0.mk&&[...document.querySelectorAll('#vbg video')].some(v=>v.videoWidth>0)",12000) for q in (A,B)),'keyin toʻgʻridan-toʻgʻri yoʻlga qaytdi')
    for q in (A,B): q.evaluate("TABLE.D.send({a:'leave'});TABLE.D.stop();document.querySelector('#game').hidden=true;APP.home()")
    # guruh ovozli suhbat
    A.evaluate("NET.do('mkchat',{k:'group',name:'Mahalla',open:1}).then(r=>window.gid=r.id)"); A.wait_for_function('window.gid'); gid=A.evaluate('gid')
    for q in P[1:]: q.evaluate(f"NET.do('joinchat',{{id:'{gid}'}})")
    A.wait_for_timeout(300)
    for q in P: q.evaluate(f"SOC.openChat('{gid}','Mahalla')"); q.wait_for_selector('#cx')
    A.wait_for_timeout(500); sh(A,'d_group'); A.click('#vcb button, #vcb'); ok(wait(B,"/1/.test(document.querySelector('#vcb')?.innerText||'')",6000),'guruhda «suhbat bormoqda» koʻrindi',B.evaluate("document.querySelector('#vcb')?.innerText")); sh(B,'d_groupB')
    for q in P[1:]: q.evaluate("(document.querySelector('#vcb button')||document.querySelector('#vcb')).click()"); q.wait_for_timeout(300)
    ok(all(wait(q,"self.R0&&R0.p.size===3&&[...R0.p.values()].every(x=>x.pc.connectionState==='connected')",25000) for q in P),'guruh ovozli suhbati: 4 kishi'); A.wait_for_timeout(700); sh(A,'d_gcall')
    for i,q in enumerate(P):
        ov=q.evaluate("document.documentElement.scrollWidth"); ok(ov<=413,'keng emas',ov)
    e2=[e for e in er if 'ERR_' not in e]; print('XATO',e2); b.close(); sys.exit(1 if e2 else 0)

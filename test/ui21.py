# 2.1: bosh sahifa, 1x1, qaytarish, orqaga aylantirish, oʻtkazma, referal, tezkor turnir, stiker, yangilanish (8787)
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else ''); c or er.append(s)
ADM="([t,i,b,s])=>fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json',authorization:'Bearer '+t},body:JSON.stringify({m:'money',id:i,bit:b,star:s,why:'sinov'})}).then(r=>r.json())"
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A=mk(b,'Murodjon',105,'m'); B=mk(b,'Bobur',107,'m')
    for q in (A,B): q.on('pageerror',lambda e:er.append('JS '+str(e)[:300]))
    tk=A.evaluate("fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({m:'login',login:'egasi',pass:'sinov-parol-108'})}).then(r=>r.json()).then(r=>r.token)"); i1=A.evaluate('NET.me.id'); i2=B.evaluate('NET.me.id'); A.evaluate(ADM,[tk,i1,5000000,500]); B.evaluate(ADM,[tk,i2,100000,300]); A.wait_for_timeout(500)
    A.evaluate("APP.go('home')"); A.wait_for_timeout(1500); A.evaluate("document.querySelector('#view').scrollTop=0"); A.screenshot(path=O+'h21.png')
    ok(A.evaluate("document.querySelector('.me').offsetHeight")<=112,'profil qismi ixcham',A.evaluate("document.querySelector('.me').offsetHeight")); ok(A.evaluate("(()=>{const r=[...document.querySelectorAll('.r5 button')].map(x=>x.getBoundingClientRect().top);return r.length>=4&&new Set(r).size===1})()"),'beshta boʻlim bir qatorda'); ok(A.evaluate("document.querySelector('#view').scrollWidth<=document.querySelector('#view').clientWidth"),'yonga chiqib ketmaydi')
    A.wait_for_function("document.querySelector('[data-cn=ach]')?.textContent.includes('%')",timeout=15000); ok(True,'yutuq foizi koʻrinadi'); ok(A.inner_text('[data-cn=settings]')=='3','sozlamada yangilik soni'); A.evaluate("APP.go('settings')"); A.wait_for_timeout(300); A.evaluate("APP.go('home')"); A.wait_for_timeout(300); ok(A.evaluate("document.querySelector('[data-cn=settings]').hidden"),'koʻrilgach yoʻqoladi')
    A.evaluate("document.querySelector('.tiles').scrollIntoView()"); A.screenshot(path=O+'h21b.png'); A.evaluate("APP.go('ach')"); A.wait_for_timeout(700); ok('/1000' in A.inner_text('.big'),'1000 ta yutuq')
    # 1x1
    A.evaluate("APP.go('home')"); A.wait_for_timeout(200); A.click('[data-h20=one]'); A.wait_for_selector('#o1r'); A.screenshot(path=O+'o1.png'); A.evaluate("(()=>{const r=document.querySelector('#o1r');r.value=70;r.dispatchEvent(new Event('input'))})()"); ok('70%' in A.inner_text('#o1n'),'surish bilan kuch tanlanadi'); A.click('[data-b]'); A.wait_for_function("TABLE.V?.st==='play'",timeout=9000); ok(A.evaluate("TABLE.V.seats.find(x=>x.bot).lv")==140,'bot kuchi 70% (IQ 140)')
    # qaytarish: server
    def play1():
        for k in range(40):
            if A.evaluate("TABLE.mine()&&TABLE.V.v.phase==='play'"): break
            A.wait_for_timeout(300)
        A.evaluate("(()=>{const g=TABLE.pg(),c=TABLE.V.v.hand.find(x=>g.legal(x));c!==undefined?TABLE.act('play',{c,s:TABLE.w(c)?1:undefined,m:1}):TABLE.act(TABLE.V.v.drew?'pass':'draw',{m:1})})()"); A.wait_for_timeout(500)
    A.wait_for_function("TABLE.mine()",timeout=15000); h0=A.evaluate("TABLE.V.v.hand.slice().sort().join()"); play1(); s0=A.evaluate('NET.me.star'); A.wait_for_function("TABLE.V.v.phase!=='play'||TABLE.mine()",timeout=15000); A.screenshot(path=O+'und.png'); A.click('#undb'); A.click('#dlg [data-y]'); A.wait_for_timeout(1200); ok(A.evaluate("TABLE.V.v.hand.map(c=>c%36).sort().join()")==A.evaluate("h=>h.split(',').map(c=>c%36).sort().join()",h0),'yurish qaytdi (server)'); ok(A.evaluate('NET.me.star')==s0-5,'5 yulduz olindi',A.evaluate('NET.me.star'))
    # oʻyinni tugatamiz va orqaga aylantiramiz
    for z in range(6):
        for k in range(700):
            if A.evaluate("TABLE.V?.v?.phase==='over'"): break
            if A.evaluate("TABLE.mine()"): A.evaluate("TABLE.act(TABLE.V.v.drew?'pass':'draw',{m:1})")
            A.wait_for_timeout(250)
        A.wait_for_timeout(1600)
        if A.query_selector('#dlg [data-a=rw]') or A.evaluate("!!document.querySelector('#rwh')"): break
        A.click('#dlg [data-a=home]'); A.wait_for_timeout(300); A.evaluate("H21.one()"); A.click('#dlg [data-b]'); A.wait_for_function("TABLE.V?.st==='play'",timeout=9000)
    A.wait_for_selector('#anr .m1',timeout=15000); A.wait_for_timeout(400); A.screenshot(path=O+'res21.png'); A.evaluate("TABLE.result()"); A.wait_for_selector('#dlg [data-a=rw]',timeout=5000); g0=A.evaluate('NET.me.games'); A.click('#dlg [data-a=rw]'); A.wait_for_selector('#rwp'); A.wait_for_timeout(1200); A.evaluate("(()=>{const r=document.querySelector('#rwr');r.value=2;r.dispatchEvent(new Event('input'))})()"); A.wait_for_timeout(300); A.screenshot(path=O+'rw.png'); hh=A.evaluate("TABLE.V.v.hand.map(c=>c%36).sort().join()"); A.click('#rwp [data-ok]'); A.wait_for_function("TABLE.V?.st==='play'&&!TABLE.V.watch",timeout=6000); ok(A.evaluate("TABLE.V.v.hand.map(c=>c%36).sort().join()")==hh,'oʻsha joydan davom etadi')
    A.evaluate("TABLE.back()"); ok(not A.evaluate("TABLE.open"),'mashqdan savolsiz chiqadi'); A.wait_for_timeout(700); ok(A.evaluate('NET.me.games')==g0,'orqaga qaytarilgan oʻyin hisobga kirmaydi')
    A.evaluate("APP.go('an')"); A.wait_for_timeout(700); A.screenshot(path=O+'an21.png')
    # oʻtkazma
    r=A.evaluate("i=>NET.do('xfer',{id:i,bit:1000})",i2); ok(r.get('err')=='xyangi','yangi hisob oʻtkaza olmaydi',r)
    A.evaluate("([t])=>fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json',authorization:'Bearer '+t},body:JSON.stringify({m:'v21',xg:0})})",[tk]); A.evaluate("NET.do('refday')")
    # tezkor turnir
    A.evaluate("PLAY.DO.tfast();APP.go('mktour')"); A.wait_for_timeout(700); A.screenshot(path=O+'mkt.png'); t0=A.evaluate("NET.do('mktour',{v:2,fast:1,name:'Tez',max:4,fee:500,gift:0,deal:5,packs:1,mode:'single',form:'ko',vis:'all'}).then(r=>r.id)"); A.evaluate(f"APP.go('tour-{t0}')"); A.wait_for_timeout(500); b0=A.evaluate('NET.me.bit'); A.screenshot(path=O+'tf.png'); print('turnir kutilmoqda'); [A.wait_for_timeout(1000) for z in range(80) if A.evaluate(f"NET.do('tour',{{id:'{t0}'}}).then(r=>r.t.st==='lobby')")]; A.wait_for_timeout(1500); A.screenshot(path=O+'tf2.png'); x=A.evaluate(f"NET.do('tour',{{id:'{t0}'}}).then(r=>r.t)"); ok(len(x['pl'])==4 and sum(1 for q in x['pl'] if q.get('bot'))==3,'1 daqiqada botlar bilan boshlandi',x['st'])
    A.evaluate("APP.go('ref')"); A.wait_for_timeout(500); ok(A.query_selector('.pap') is not None,'referal sahifasi'); A.evaluate("SOC.st&&(SOC.st.tb='ref');APP.go('leader')"); A.wait_for_timeout(700); A.screenshot(path=O+'lead21.png')
    B.evaluate("NET.do('mktable',{n:2,deal:5,packs:1,mode:'single',stake:0,vis:'all',name:'Stol'}).then(r=>window.zz=r)") ; B.wait_for_timeout(500); print(B.evaluate('JSON.stringify(window.zz)'))
    # stiker
    B.evaluate("TABLE.start({n:2,team:0,deal:5,packs:1,stake:0,mode:'single',lv:50})"); B.wait_for_timeout(900); B.click('#rfs'); B.wait_for_timeout(700); B.screenshot(path=O+'stk21.png'); B.evaluate("document.querySelector('[data-pk=s9]').click()"); B.wait_for_timeout(600); B.click('[data-st="s9-4"]'); B.click('#dlg [data-y]'); B.wait_for_timeout(700); ok(B.evaluate("NET.me.inv.includes('S:s9-4')&&NET.me.star===290"),'harakatli stiker alohida sotiladi',B.evaluate('NET.me.star')); B.screenshot(path=O+'stk21b.png')
    # yangilanish oynasi oʻyin tugagach
    B.evaluate("OTA&&0"); b.close()
print('XATO',er)

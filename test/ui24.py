# 2.1: haqiqiy daromad boʻlimi, hotspot yoʻriqnomasi, yangi ekranlar (8787)
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A=mk(b,'Anvar',105,'m'); sh=lambda n:A.screenshot(path=O+n+'.png'); A.on('pageerror',lambda m:(er.append(str(m)),print('  JS',str(m)[:300])))
    A.evaluate("()=>{STORE.put('gd20',1);STORE.put('shr1',1);APP.dlg();NET.conf.tg={u:'Oyin108bot',on:1};APP.go('home')}"); A.wait_for_timeout(700); ok(A.locator('.pulb[data-go=pul]').count()==1,'bosh sahifada daromad boʻlimi'); sh('n1'); A.click('.pulb[data-go=pul]'); A.wait_for_timeout(900); sh('n2'); ok(A.evaluate("document.querySelector('#view').scrollWidth<=document.querySelector('#view').clientWidth"),'sahifa enidan chiqmaydi')
    A.click('.pulv'); A.wait_for_function("document.querySelector('#gdv video')?.videoWidth>0",timeout=20000); A.wait_for_timeout(1500); sh('n3'); ok(A.evaluate("document.querySelector('#gdv video').duration")>100,'dars videosi oʻynadi',A.evaluate("document.querySelector('#gdv video').duration")); A.click('#gdx')
    A.evaluate("()=>{document.querySelector('#view').scrollTop=9999}"); A.wait_for_timeout(300); sh('n4')
    A.evaluate("()=>{NET.conf.pul=0;APP.go('home')}"); A.wait_for_timeout(500); ok(A.locator('.pulb[data-go=pul]').count()==0,'paneldan oʻchirilsa koʻrinmaydi')
    A.evaluate("()=>{NEAR.mock={addListener:async()=>({}),allow:async()=>({ok:true}),open:async o=>{window.OPN=o.k},stop:async()=>({})};APP.go('near')}"); A.wait_for_timeout(600); A.evaluate("document.querySelector('details.pap').open=true;document.querySelector('details.pap').scrollIntoView()"); A.wait_for_timeout(300); sh('n5'); A.click('[data-nr="o:h"]'); ok(A.evaluate("OPN")=='h','modem sozlamasi ochiladi')
    A.evaluate("VOICE.lrPage()"); A.wait_for_timeout(400); sh('n6'); A.evaluate("APP.dlg();HANDS.how()"); A.wait_for_timeout(400); sh('n7'); A.evaluate("APP.dlg(HANDS.settings())"); A.wait_for_timeout(300); sh('n8')
    print('XATO:',er)

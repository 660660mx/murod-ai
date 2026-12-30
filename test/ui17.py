# 1.6: IQ, profil, missiya turlari, yangi qoida, yopiq guruh (8787)
import sys,json
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome')
    A=mk(b,'Murodjon',105,'m'); B=mk(b,'Lola',107,'f'); sh=lambda q,n:q.screenshot(path=O+n+'.png')
    A.wait_for_timeout(400); sh(A,'k_home'); ok('IQ-100' in A.inner_text('.me'),'bosh sahifada IQ')
    A.click('.me [data-me16]'); A.wait_for_selector('.pf6'); sh(A,'k_me'); ok(A.locator('.mdl span').count()==6,'oʻz kartam va medallar'); A.click('[data-a=r]'); A.wait_for_selector('.rkl'); sh(A,'k_ranks'); ok('Oddiy askar' in A.inner_text('.rkl'),'unvonlar'); A.click('#dlg .btn.go'); A.wait_for_selector('.pf6'); A.click('[data-a=x]')
    A.evaluate("APP.go('mis')"); A.wait_for_selector('.mtt'); A.wait_for_timeout(300); sh(A,'k_mis')
    for k in 'bcdq':
        A.click(f'.mtt [data-v={k}]'); A.wait_for_timeout(500); sh(A,'k_mis_'+k); ok(A.locator('.ms1').count()==25,'missiya '+k)
    ok(A.evaluate("NET.do('mis',{L:'b5'}).then(r=>r.err)")=='erta','oldinga sakrab boʻlmaydi'); ok(A.evaluate("NET.do('mis',{L:'c999'}).then(r=>r.err)")!=None,'notoʻgʻri bosqich')
    # botga qarshi: oʻynab tugatish
    def play(q,lim=150):
        t=time.time()
        while time.time()-t<lim and q.evaluate("TABLE.V?.st")!='done': bot(q); q.wait_for_timeout(110)
        return q.evaluate("TABLE.V?.st")=='done'
    for z in range(6):
        A.evaluate("FUN.mis('b1')"); A.wait_for_selector('#hd',timeout=9000); 
        if z==0: A.wait_for_timeout(600); sh(A,'k_tab'); ok('IQ-62' in A.inner_text('#ops'),'bot IQ si',A.inner_text('#ops')); A.click('#ops .pl'); A.wait_for_selector('.pf6'); sh(A,'k_bot'); ok('kompyuter' in A.inner_text('.pf6'),'bot kartasi'); A.click('#dlg .btn.go'); 
        ok(play(A),'partiya tugadi'); A.wait_for_selector('#msr p',timeout=8000); A.wait_for_timeout(500)
        if A.evaluate("H16.done('b')")==1: break
        A.evaluate("TABLE.D.quit();APP.dlg();document.querySelector('#game').hidden=true;TABLE.forfeit()")
    sh(A,'k_end'); ok(A.evaluate("H16.done('b')")==1,'1-bosqich oʻtildi'); ok(A.evaluate("NET.me.iq")!=100,'IQ oʻzgardi',A.evaluate("NET.me.iq")); print('IQ',A.evaluate("[NET.me.iq,TABLE.V.iqd]"))
    A.click('#msr [data-a=mis]'); A.wait_for_function("TABLE.V?.cfg?.mis==='b2'",timeout=9000); ok(True,'keyingi bosqich b2'); A.evaluate("TABLE.D.quit();APP.dlg();document.querySelector('#game').hidden=true"); 
    # 2x2 doʻst bilan
    A.evaluate("APP.go('mis')"); A.wait_for_timeout(300); A.evaluate("FUN.mis('d1')"); A.wait_for_selector('[data-h="1"]'); sh(A,'k_pair'); A.click('[data-h="1"]'); A.wait_for_function("TABLE.V?.st==='lobby'"); rid=A.evaluate("TABLE.V.id"); B.evaluate(f"TABLE.enter('{rid}')"); B.wait_for_function("TABLE.V?.seats.length===2"); A.wait_for_timeout(300); sh(A,'k_lob')
    A.evaluate("TABLE.D.send({a:'start'})"); B.wait_for_timeout(600); B.evaluate("TABLE.D.send({a:'ready'})"); A.wait_for_selector('#hd',timeout=9000); r=A.evaluate("TABLE.V.seats.map((x,i)=>[!!x.bot,TABLE.V.v.p[i].u,x.pct])"); ok(r[0][:2]==[False,0] and r[2][:2]==[False,0] and r[1][0] and r[3][0] and r[1][2]==.5,'doʻstlar bitta jamoada',r)
    A.evaluate("TABLE.D.quit();APP.dlg();document.querySelector('#game').hidden=true"); B.evaluate("TABLE.D.quit();APP.dlg();document.querySelector('#game').hidden=true"); A.wait_for_timeout(500)
    A.evaluate("FUN.mis('q1',0)"); A.wait_for_selector('#hd',timeout=9000); A.wait_for_timeout(500); sh(A,'k_4x4'); ok(A.evaluate("TABLE.V.seats.length")==8,'4x4 botlar bilan'); A.evaluate("TABLE.D.quit();APP.dlg();document.querySelector('#game').hidden=true")
    # odam profili
    A.evaluate("SOC.prof(%s)"%json.dumps(B.evaluate("NET.me.id"))); A.wait_for_selector('.pf6'); sh(A,'k_prof'); ok('Sovgʻalari' in A.inner_text('.pf6'),'odam profilida sovgʻa va status'); A.evaluate("APP.dlg()")
    # yopiq guruh
    g=A.evaluate("NET.do('mkchat',{name:'Maxfiy',k:'group',open:1}).then(async r=>{const c=(await NET.do('mems',{id:r.id})).code;await NET.do('setchat',{id:r.id,shut:1});return [r.id,c,(await NET.do('mems',{id:r.id}))]})"); ok(g[2]['code'] is None,'kod yashirildi'); ok(B.evaluate(f"NET.do('joinchat',{{code:'{g[1]}'}}).then(r=>r.err)") is not None,'eski kod ishlamaydi'); ok(B.evaluate(f"NET.do('joinchat',{{id:'{g[0]}'}}).then(r=>r.err)") is not None,'qidiruvdan kirib boʻlmaydi')
    A.evaluate(f"GS.open('{g[0]}')"); A.wait_for_selector('[data-k=shut]'); sh(A,'k_shut'); A.evaluate("APP.dlg()")
    # oflayn: yangi qoida ekrani
    A.evaluate("""()=>{TABLE.start({n:3,deal:5,packs:1,stake:0,mode:'108',level:'pct',pct:50})}"""); A.wait_for_timeout(400)
    A.evaluate("""()=>{const g=TABLE.D.g,C=(r,s)=>s*9+r;g.turn=0;g.dir=1;g.pend=null;g.wild=null;g.cover=false;g.drew=false;g.p[0].hand=[C(3,0),C(0,0),C(5,3)];g.p[1].hand=[C(3,1)];g.p[2].hand=[C(8,3),C(1,3)];g.pile=[C(7,0)];TABLE.D.act('_')}"""); A.wait_for_timeout(300); A.evaluate("TABLE.play(3)"); A.wait_for_selector('.mst',timeout=15000); A.wait_for_timeout(500); sh(A,'k_mist'); ok('+11' in A.inner_text('.mst'),'xato jarimasi koʻrinadi',A.inner_text('.mst'))
    A.evaluate("APP.dlg();TABLE.D.quit();document.querySelector('#game').hidden=true")
    A.evaluate("SOC.G.tb('iq');APP.go('leader')"); A.wait_for_timeout(700); sh(A,'k_iqtop'); ok('aqlli' in A.inner_text('#view'),'IQ taxtasi')
    print('XATO:',er)

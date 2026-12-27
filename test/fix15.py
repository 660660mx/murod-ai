# 28-dekabr tuzatishlari: tugmalar bir xil, maslahatda «1 ta qoldi», raqib kartalari, ulashish bonusi (8787)
import sys,json
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A=mk(b,'Murodjon',105,'m'); sh=lambda n:A.screenshot(path=O+n+'.png'); uid=A.evaluate('NET.me.id')
    tk=A.evaluate("fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({m:'login',login:'egasi',pass:'sinov-parol-108'})}).then(r=>r.json()).then(r=>r.token)")
    adm=lambda m,**o:A.evaluate("([t,o])=>fetch('/api/admin',{method:'POST',headers:{'content-type':'application/json',authorization:'Bearer '+t},body:JSON.stringify(o)}).then(r=>r.json())",[tk,{'m':m,**o}])
    b0=A.evaluate('NET.me.bit'); A.evaluate("Object.defineProperty(navigator,'share',{value:()=>Promise.resolve(),configurable:true});APP.share(NET.base+'/?ref='+NET.me.id,'x')"); A.wait_for_timeout(1700); ok(A.evaluate('NET.me.bit')==b0+1000,'ulashgani uchun +1000',A.evaluate('NET.me.bit')); A.evaluate("APP.share(NET.base+'/?ref='+NET.me.id,'x')"); A.wait_for_timeout(1500); ok(A.evaluate('NET.me.bit')==b0+1000,'kuniga bir marta')
    A.evaluate("Object.defineProperty(navigator,'share',{value:()=>Promise.reject(Object.assign(new Error,{name:'AbortError'})),configurable:true})")
    names=A.evaluate("[...Array(36).keys()].map(c=>CARDS.RN[E108.rankOf(c)]+'♠♥♣♦'[E108.suitOf(c)])"); I=lambda n:names.index(n)
    def solo():
        A.evaluate("Object.assign(STORE.last,{on:0,n:2,team:0,deal:5,packs:1,stake:0,mode:'single',level:'pct',pct:30});STORE.save();APP.go('create',true)"); A.wait_for_timeout(300); A.evaluate("document.querySelector('#start').click()"); A.wait_for_timeout(500); A.evaluate("[...document.querySelectorAll('#dlg:not([hidden]) button')][1]?.click()"); A.wait_for_function("TABLE.D?.g?.phase==='play'"); A.wait_for_timeout(900)
    setH=lambda h,top,opp:A.evaluate(f"(()=>{{const g=TABLE.D.g;g.p[1].hand={json.dumps([I(x) for x in opp])};g.p[0].hand={json.dumps([I(x) for x in h])};g.turn=0;g.pile=[{I(top)}];g.wild=null;g.pend=null;g.cover=false;g.drew=false;g.pre=null;g.said=null;g.unsaid=null;TABLE.D.go()}})()")
    solo(); setH(['9♥','10♣','K♣'],'J♠',['J♥','Q♥','10♥']); A.wait_for_timeout(400); J="['ac','o1','ps'].map(i=>{const e=document.getElementById(i),c=getComputedStyle(e);return c.opacity+e.textContent}).join('|')"
    s1=A.evaluate(J); A.evaluate("TABLE.act('draw',{m:1})"); A.wait_for_timeout(300); s2=A.evaluate(J); setH(['9♥','10♣','K♣'],'7♠',['J♥','Q♥','10♥']); A.evaluate("TABLE.D.g.pend={k:7,n:4};TABLE.D.go()"); A.wait_for_timeout(300); s3=A.evaluate(J); A.evaluate("TABLE.D.g.pend=null;TABLE.D.g.turn=1;TABLE.D.go()"); A.wait_for_timeout(150); s4=A.evaluate(J); ok(s1==s2==s3==s4 and s1.count('1')>=3,'uch tugma doim bir xil',(s1,s2,s3,s4))
    adm('money',id=uid,star=300,bit=1); print(adm('vip',id=uid,days=30)); A.wait_for_timeout(300)
    A.evaluate("NET.do('hlp',{days:7})"); A.wait_for_timeout(500); solo(); setH(['9♥','10♣','K♣'],'9♣',['J♥','Q♥','10♥']); A.evaluate("document.querySelector('#mTip').click()"); A.wait_for_timeout(700); ok(A.evaluate("!!document.querySelector('.hob')"),'raqib kartasini ochish tugmasi'); sh('f_tip1')
    print(A.evaluate("NET.do('hlp',{days:30}).then(r=>[r.err,NET.me.hlp,NET.me.hpk,NET.me.vip])")); A.wait_for_timeout(400); setH(['10♣','K♣'],'9♣',['J♥','Q♥','10♥']); A.wait_for_timeout(900); ok(A.evaluate("document.querySelectorAll('.hop .mc').length")==3,'raqib kartalari panelda ochiq'); ok(A.evaluate("document.querySelectorAll('#p1 .pkc .mc').length")==3,'raqib yonida ham ochiq'); ok(A.evaluate("!!document.querySelector('#o1.best')&&!!document.querySelector('#hp .h1')"),'«1 ta qoldi» eslatmasi'); sh('f_tip2')
    g=A.evaluate("(()=>{document.querySelector('#hp [data-do]').click();return [TABLE.D.g.p[0].hand.length,TABLE.D.g.said,TABLE.D.g.unsaid]})()"); A.wait_for_timeout(2500); ok(A.evaluate("TABLE.D.g.p[0].hand.length")<=1,'jarima yoʻq'); ok(g[0]==1 and g[1]==0,'maslahat bilan yurilganda «1 ta qoldi» ham aytildi',g)
    setH(['K♣'],'9♥',['J♠','Q♠','10♠']); A.evaluate("TABLE.D.g.unsaid=0;TABLE.D.g.turn=1;TABLE.D.go()"); A.wait_for_timeout(150); r=A.evaluate("(()=>{const e=document.querySelector('#hp [data-one]');if(!e)return 0;e.click();return [TABLE.D.g.said,TABLE.D.g.unsaid]})()"); ok(r==[0,None],'bitta karta qolganda paneldagi tugma ishladi',r)
    b.close()
print('XATO',er)

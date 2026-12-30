# 1.6: qoʻl bilan boshqarish: haqiqiy model suratda, keyin sintetik qoʻl bilan butun yoʻl (8787)
import sys,json,base64
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
PIC="""async s=>{const i=new Image();i.src='data:image/jpeg;base64,'+s;await i.decode();const c=window.CV||=document.createElement('canvas');c.width=640;c.height=480;const g=c.getContext('2d');clearInterval(window.CT);const d=()=>{g.fillStyle='#777';g.fillRect(0,0,640,480);const k=Math.min(640/i.width,480/i.height);g.drawImage(i,(640-i.width*k)/2,(480-i.height*k)/2,i.width*k,i.height*k)};d();window.CT=setInterval(d,50);HANDS.fake||=c.captureStream(20)}"""
img=lambda n:base64.b64encode(open(f'/home/claude/go108/test/qol/{n}.jpg','rb').read()).decode()
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--use-gl=swiftshader','--enable-unsafe-swiftshader'])
    A=mk(b,'Murodjon',105,'m'); sh=lambda n:A.screenshot(path=O+n+'.png'); A.on('console',lambda m:print('   ',m.text[:200]) if m.type in('error','warning') and 'gl' not in m.text.lower() else None); A.on('pageerror',lambda m:print(' JS',str(m)[:300]))
    A.evaluate("STORE.put('hnh',1)"); A.evaluate(PIC,img('pointing_up')); A.evaluate("HANDS.toggle()"); A.wait_for_selector('#dlg [data-y]'); sh('q_offer'); A.click('#dlg [data-y]'); t=time.time(); A.wait_for_function("HANDS.st==='on'",timeout=120000); print('yuklash va ochilish',round(time.time()-t,1),'s',A.evaluate("HANDS.delegate"))
    for n,g in (('pointing_up','point'),('fist','fist'),('thumb_up',None),('woman_hands',None)):
        A.evaluate(PIC,img(n)); A.wait_for_timeout(4500); r=A.evaluate("({n:HANDS.last?.hands.length,ms:HANDS.stat.ms,fps:HANDS.stat.fps,s:HANDS.cur?.s,f:(f=>f&&[f.pinch,f.fist,f.open,f.point].map(x=>+x.toFixed(2)))(HANDS.eng.hands[HANDS.cur?.s||'Right'].f),g:Object.fromEntries(Object.entries(HANDS.eng.g[HANDS.cur?.s||'Right'].l).map(([k,l])=>[k,l.active]))})"); ok(r['n']>0,'haqiqiy suratda qoʻl topildi: '+n,r); 
        if g: ok(r['g'][g],f'ishora: {g}',r)
        print('    ',r)
    sh('q_real')
    # sintetik qoʻl: kadrlarni toʻgʻridan-toʻgʻri beramiz
    A.evaluate("""()=>{clearInterval(CT);HANDS.fake.getVideoTracks()[0].enabled=false;window.HP={x:.5,y:.5,pinch:0,curl:[.08,.08,.08,.08,.08]};
      const cam=new VC.SynthCamera(()=>{const z=.45,f=.5/Math.tan(.45),a=4/3,X=.2+.6*HP.x,Y=.2+.5*HP.y;return{Right:{pos:[((1-X)-.5)*a*z/f,((Y-.5)*z/f)+.05,z],pinch:HP.pinch,curl:HP.curl}}},{noise:.0012,drop:.01,burst:0,swap:0,ghost:0,fps:30,latency:0});window.HT=setInterval(()=>{const f=cam.frame(performance.now());f.ms=10;HANDS._got(f)},33)}""")
    A.wait_for_timeout(600)
    def aim(sel,tm=5000):
        r=A.evaluate("s=>{const e=document.querySelector(s),r=e.getBoundingClientRect(),n=e.dataset.c!==undefined&&e.nextElementSibling?e.nextElementSibling.getBoundingClientRect():null,w=n&&n.top===r.top?n.left-r.left:r.width,g=document.querySelector('#app').getBoundingClientRect();return [(r.left+w/2-g.left)/g.width,(r.top+r.height/2-g.top)/g.height]}",sel)
        for _ in range(40):
            c=A.evaluate("HANDS.cur&&[HANDS.cur.x,HANDS.cur.y]")
            if not c: A.wait_for_timeout(60); continue
            dx,dy=r[0]-c[0],r[1]-c[1]
            if abs(dx)<.012 and abs(dy)<.012: break
            A.evaluate("d=>{HP.x+=d[0]*.6;HP.y+=d[1]*.6}",[dx,dy]); A.wait_for_timeout(110)
        return c,r
    def pinch(hold=160): A.evaluate("HP.pinch=1"); A.wait_for_timeout(hold); A.evaluate("HP.pinch=0"); A.wait_for_timeout(250)
    aim('[data-go="mis"]'); ok(A.evaluate("!!document.querySelector('[data-go=mis].hnt')"),'kursor tugmaga yopishdi'); sh('q_home'); pinch(); A.wait_for_timeout(500); ok(A.evaluate("APP.page")=='mis','qisish tugmani bosdi',A.evaluate("APP.page"))
    A.evaluate("Object.assign(STORE.last,{on:0});TABLE.start({n:3,deal:5,packs:1,stake:0,mode:'single',level:'pct',pct:50})"); A.wait_for_timeout(500)
    S="""(h,t)=>{}"""
    def setH(h,top): A.evaluate("([h,t])=>{APP.dlg();const g=TABLE.D.g;if(g.phase!=='play')g.deal();g.p.forEach((p,i)=>{if(i)p.hand=[1,2,3,10,11,12,20]});g.p[0].hand=h;g.turn=0;g.dir=1;g.pile=[t];g.wild=null;g.pend=null;g.cover=false;g.drew=false;g.unsaid=null;g.mv++;TABLE.D.act('_')}",[h,top])
    good=0
    for k in range(8):
        h=[3,12,21,30,5]; c=h[k%4]; setH(h,c+2 if c%9<7 else c-2); A.wait_for_timeout(450); aim(f'#hd [data-c="{c}"]'); A.evaluate("HP.pinch=1"); A.wait_for_timeout(220); 
        for i in range(8): A.evaluate("HP.y-=.035"); A.wait_for_timeout(45)
        if k==0: sh('q_drag')
        A.evaluate("HP.pinch=0"); A.wait_for_timeout(420); g=A.evaluate(f"!TABLE.D.g.p[0].hand.includes({c})"); good+=g; A.evaluate("HP.y=.5")
    ok(good>=7,'karta tortib yuriladi',good); print('karta',good,'/ 8')
    # 2.1: bir qoʻl bilan tanlash va silkitish
    A.evaluate("HP.pinch=0;HP.curl=[.08,.08,.08,.08,.08]"); good=0; seen=set()
    for k in range(6):
        h=[3,12,21,30,5]; c=h[k%4]; setH(h,c+2 if c%9<7 else c-2); i=A.evaluate(f"[...document.querySelectorAll('#hd [data-c]')].findIndex(e=>+e.dataset.c==={c})"); x=.06+.88*(i+.5)/5; A.evaluate(f"HP.y=.7;HP.x={x};HANDS.did=''"); A.wait_for_timeout(700)
        for _ in range(12):
            z=A.evaluate("HANDS.cur&&HANDS.cur.x")
            if z is None: A.wait_for_timeout(60); continue
            if abs(z-x)<.02: break
            A.evaluate(f"HP.x+={(x-z)*.6}"); A.wait_for_timeout(120)
        A.wait_for_timeout(300); seen.add(A.evaluate("HANDS.sel.e?.dataset.c")==str(c));
        if k==0: sh('q_tanla')
        A.evaluate("()=>{const x0=HP.x,t0=performance.now(),h=setInterval(()=>{const t=performance.now()-t0;if(t>850){clearInterval(h);HP.x=x0;return}HP.x=x0+.13*Math.sin(t/1000*2*Math.PI*3)},16)}"); A.wait_for_timeout(1500); g=A.evaluate(f"!TABLE.D.g.p[0].hand.includes({c})"); good+=g; print('   ',c,g,A.evaluate("HANDS.did"))
    ok(seen=={True},'qoʻl surilganda kerakli karta tanlandi'); ok(good>=5,'silkitish tanlangan kartani yurdi',good)
    setH([3,12,21],5); A.evaluate("HP.x=.5;HP.y=.7;HANDS.did=''"); A.wait_for_timeout(500)
    A.evaluate("()=>{const t0=performance.now(),h=setInterval(()=>{const t=performance.now()-t0;if(t>2400){clearInterval(h);return}HP.x=.5+.4*Math.sin(t/1000*2*Math.PI*.6)},16)}"); A.wait_for_timeout(2700); ok(A.evaluate("HANDS.did")=='','sekin surish karta tashlamaydi',A.evaluate("HANDS.did"))
    setH([3,12,21],5); A.wait_for_timeout(400); A.evaluate("HP.x=.5;HP.y=.35;HP.curl=[.9,.95,.95,.95,.95]"); A.wait_for_timeout(1500); sh('q_fist'); ok(A.evaluate("HANDS.did")=='need','musht: avval karta oling deydi',A.evaluate("HANDS.did"))
    A.evaluate("HP.curl=[.08,.08,.08,.08,.08];HP.y=.7"); A.wait_for_timeout(500); n=A.evaluate("TABLE.D.g.p[0].hand.length"); A.evaluate("HANDS.moved();STORE.sfxT=0;HANDS.clap()"); A.wait_for_timeout(500); ok(A.evaluate("HANDS.did")=='clap' and A.evaluate("TABLE.D.g.p[0].hand.length")==n+1,'qarsak: karta olindi')
    A.evaluate("()=>{const g=TABLE.D.g;g.turn=0;g.drew=true;g.cover=false;TABLE.D.act('_');HANDS.did=''}"); A.wait_for_timeout(200); A.evaluate("HP.curl=[.9,.95,.95,.95,.95];HP.y=.5"); A.wait_for_timeout(1600); ok(A.evaluate("HANDS.did")=='fist','musht: pas',A.evaluate("HANDS.did"))
    A.evaluate("HP.curl=[.08,.08,.08,.08,.08];HP.y=.7;HANDS.did=''"); A.wait_for_timeout(300); setH([3,12,21],5); A.wait_for_timeout(2300); ok(A.evaluate("HANDS.did")=='','pastdagi ochiq kaft hech narsa qilmaydi'); A.evaluate("HP.y=.12"); A.wait_for_timeout(1900); ok(A.evaluate("HANDS.did")=='open','baland kaft: karta olindi',A.evaluate("[HANDS.did,HANDS.cur]"))
    A.evaluate("HANDS.stop()"); ok(A.evaluate("!document.querySelector('#hnc')&&!document.querySelector('#hnv')"),'oʻchdi'); print('XATO:',er)

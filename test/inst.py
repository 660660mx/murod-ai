# Oʻrnatish sahifasi, katta ekran, internetsiz ochilish (8787)
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
UAS={'a':('Mozilla/5.0 (Linux; Android 12; SM-N976B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Mobile Safari/537.36',412,869),'i':('Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1',390,844),'w':('Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36',1366,700),'m':('Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Safari/605.1.15',1440,860)}
def reg(q,n='Ali'): q.wait_for_selector('#nick0'); q.evaluate("STORE.set.lang='uz';STORE.save();APP.go('hello')"); q.fill('#nick0',n); q.click('#adult'); q.click('#enter'); q.wait_for_function('NET.ok'); q.wait_for_timeout(500); q.evaluate("APP.dlg();document.querySelector('#nts').replaceChildren()")
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome')
    for k,(ua,w,h) in UAS.items():
        cx=b.new_context(user_agent=ua,viewport={'width':w,'height':h},has_touch=k in'ai',is_mobile=k in'ai',accept_downloads=True); q=cx.new_page();q.add_init_script("localStorage.setItem('go108.gd20','1')"); q.on('pageerror',lambda e:er.append(str(e)[:200])); q.goto(U); q.wait_for_timeout(500); ok(q.query_selector('.hello .inst0'),k+': birinchi sahifada tugma'); q.screenshot(path=O+f'i_{k}0.png'); reg(q); ok(q.query_selector('.inst0'),k+': bosh sahifa tepasida'); q.screenshot(path=O+f'i_{k}1.png')
        q.click('.inst0 [data-inst=page]'); q.wait_for_selector('.ing'); q.wait_for_timeout(700); ok(q.evaluate("document.querySelector('.ing button').dataset.ink")==k and q.get_attribute(f'[data-ink={k}]','aria-pressed')=='true',k+': qurilma aniqlandi, birinchi turadi'); q.screenshot(path=O+f'i_{k}2.png')
        ok((q.query_selector('link[rel=manifest]') is None)==(k=='i'),k+': manifest')
        if k=='a' or k=='w':
            with q.expect_download(timeout=30000) as d: q.click('[data-inst=apk],[data-inst=exe]')
            ok(d.value.suggested_filename.endswith('.apk' if k=='a' else '.exe'),k+': fayl yuklandi',d.value.suggested_filename); d.value.cancel()
        if k=='i':
            m=q.evaluate('location.hash'); ok(m.startswith('#k='),'iPhone: hisob kaliti manzilda'); me=q.evaluate('NET.me.id')
            z=b.new_context(user_agent=ua,viewport={'width':w,'height':h},is_mobile=True,has_touch=True); z.add_init_script("Object.defineProperty(navigator,'standalone',{get:()=>true})"); y=z.new_page();y.add_init_script("localStorage.setItem('go108.gd20','1')"); y.on('pageerror',lambda e:er.append(str(e)[:200])); y.goto(U+'?app=1'+m); y.wait_for_function('NET.ok',timeout=9000); ok(y.evaluate('NET.me.id')==me,'iPhone belgisidan ochilganda oʻsha hisob'); ok(not y.query_selector('.inst0') and not y.evaluate('location.hash'),'oʻrnatilgan ilovada tugma yoʻq, kalit oʻchdi'); y.evaluate("history.replaceState(null,'','/?app=1"+m+"')"); y.reload(); y.wait_for_function('NET.ok',timeout=9000); ok(y.evaluate('NET.me.id')==me,'ikkinchi ochilishda ham kirgan'); z.close()
            q.evaluate("APP.go('home')"); q.wait_for_timeout(900); ok(not q.evaluate('location.hash'),'sahifadan chiqqach kalit yoʻq')
        if k in 'wm':
            q.evaluate("APP.go('settings')"); q.wait_for_timeout(400); q.screenshot(path=O+f'i_{k}4.png'); q.evaluate("Object.assign(STORE.last,{on:0});TABLE.start({n:5,deal:7,packs:2,stake:0,mode:'single',level:'auto'})"); q.wait_for_timeout(2500); q.screenshot(path=O+f'i_{k}3.png')
            n0=q.evaluate('TABLE.D.g.p[0].hand.length'); q.evaluate("(()=>{const g=TABLE.D.g;g.turn=0;g.pend=null;g.cover=false;g.drew=false;TABLE.D.go()})()"); q.wait_for_timeout(300); q.evaluate("(()=>{const g=TABLE.D.g;g.turn=0;g.pend=null;g.cover=false;g.drew=false;TABLE.D.go()})()"); q.keyboard.press('d'); q.wait_for_timeout(600); ok(q.evaluate('TABLE.D.g.p[0].hand.length')>n0,'klaviatura: D karta oladi')
        cx.close()
    # toʻgʻridan-toʻgʻri havola va kalit bilan
    cx=b.new_context(viewport={'width':412,'height':869}); q=cx.new_page();q.add_init_script("localStorage.setItem('go108.gd20','1')"); q.goto(U+'?go=inst&d=m'); q.wait_for_selector('.ing'); ok(q.get_attribute('[data-ink=m]','aria-pressed')=='true','havola: roʻyxatdan oʻtmasdan Mac boʻlimi ochildi'); q.click('#bk'); q.wait_for_selector('#nick0'); reg(q); h=q.evaluate("NET.do('hand').then(r=>r.h)"); me=q.evaluate('NET.me.id'); cx.close()
    cx=b.new_context(viewport={'width':412,'height':869}); q=cx.new_page();q.add_init_script("localStorage.setItem('go108.gd20','1')"); q.goto(U+'?go=inst&d=i#h='+h); q.wait_for_selector('.ing',timeout=9000); q.wait_for_timeout(600); ok(q.evaluate('NET.me?.id')==me and q.get_attribute('[data-ink=i]','aria-pressed')=='true','Telegramdan kelgan: hisob ochildi va iPhone boʻlimi'); cx.close()
    # internetsiz
    cx=b.new_context(viewport={'width':412,'height':869}); q=cx.new_page();q.add_init_script("localStorage.setItem('go108.gd20','1')"); q.goto(U+'?app=1'); reg(q); q.evaluate("navigator.serviceWorker.ready.then(()=>1)"); q.wait_for_timeout(9000); cx.set_offline(True); q.reload(); q.wait_for_timeout(1500); ok(q.evaluate("typeof TABLE")=='object' and q.query_selector('#qk'),'internetsiz ochildi'); q.evaluate("TABLE.start({n:2,deal:5,packs:1,stake:0,mode:'single',level:'auto'})"); q.wait_for_timeout(1200); ok(q.evaluate("TABLE.V?.st")=='play','internetsiz bot bilan oʻyin'); q.screenshot(path=O+'i_off.png'); cx.close()
    b.close()
print('XATO',er)

from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); cx=b.new_context(viewport={'width':360,'height':640},is_mobile=True,has_touch=True); pg=cx.new_page(); er=[]; pg.on('pageerror',lambda e:er.append(str(e)))
    pg.goto('file:///home/claude/go108/www/index.html'); pg.evaluate("STORE.me.ok=true;STORE.me.nick='Murodjon';STORE.save();APP.go('home')"); pg.wait_for_timeout(200); pg.screenshot(path='test/shots/s1.png')
    pg.evaluate("TABLE.start({n:4,team:0,ts:2,deal:7,packs:2,mode:'108',stake:500,level:'easy'});TABLE.g.score=[108,5,5,5];TABLE.g.p[0].hand=[8,17,26,35];TABLE.g.turn=1;TABLE.g.p[1].hand=[TABLE.g.top===6?42:6];TABLE.refresh()")
    pg.wait_for_selector('[data-a=watch]',timeout=20000); pg.screenshot(path='test/shots/s2.png'); print('chiqdi',pg.evaluate("[TABLE.g.score,STORE.log.length,STORE.me.bit]"))
    pg.click('[data-a=watch]'); pg.wait_for_function("TABLE.g.phase==='over'",timeout=120000); pg.wait_for_timeout(1300); pg.screenshot(path='test/shots/s3.png'); print('yakun',pg.evaluate("[TABLE.g.round,TABLE.g.out,STORE.log.length]")); pg.click('[data-a=home]')
    # 1 ta qoldi unutilsa
    pg.evaluate("STORE.set.oneTap=true;STORE.set.speed=2;TABLE.start({n:2,team:0,deal:5,packs:1,mode:'single',stake:0,level:'mid'});TABLE.g.turn=0;TABLE.g.pile=[3];TABLE.g.p[0].hand=[12,30];TABLE.g.p[1].hand=[13,14,21,22,5];TABLE.g.pend=null;TABLE.g.cover=false;TABLE.refresh();document.querySelector('[data-c=\"12\"]').click()"); pg.wait_for_timeout(500); pg.screenshot(path='test/shots/s4.png'); pg.wait_for_timeout(3200); print('unutdi →',pg.evaluate("TABLE.g.p[0].hand.length"),'karta')
    pg.evaluate("APP.back()"); pg.click('[data-a=g]'); pg.evaluate("APP.go('dev')"); pg.fill('#msg','Salom & test'); print(pg.get_attribute('#stg','href')); pg.click('#sap'); print('murojaat',pg.evaluate("STORE.box.length"))
    pg.evaluate("APP.go('stats')"); pg.wait_for_timeout(100); pg.screenshot(path='test/shots/s5.png'); pg.evaluate("APP.go('ach')"); pg.wait_for_timeout(100); pg.screenshot(path='test/shots/s6.png'); print('xato',er); b.close()

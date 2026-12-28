# Admin: eslab qolish, barmoq izi (soxta), chiqish, boshqa qurilmalar (8787)
from playwright.sync_api import sync_playwright
U='http://localhost:8787/admin/'; er=[]
FK="self.UN=0;self.OKK=true;self.SEC=true;self.Capacitor={isNativePlatform:()=>true,Plugins:{AdminSave:{canLock:async()=>({ok:self.SEC}),unlock:async()=>{UN++;return{ok:self.OKK}}},App:{addListener(){}}}};"
def ok(c,s,x=''): print('✓' if c else '✗',s,x if not c else ''); c or er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome')
    def pg(cx,nat=1):
        q=cx.new_page(); nat and q.add_init_script(FK); q.on('pageerror',lambda e:er.append(str(e))); q.goto(U); return q
    enter=lambda q:(q.fill('#p','sinov-parol-108'),q.click('#lf .b.p'),q.wait_for_selector('.g .k'))
    cx=b.new_context(viewport={'width':412,'height':869}); q=pg(cx); ok(q.is_checked('#kp'),'ilovada belgi oʻzi yoqilgan'); q.screenshot(path='/home/claude/go108/test/shots/a_key1.png'); enter(q); q.close()
    q=pg(cx); q.wait_for_selector('.g .k'); ok(q.evaluate('UN')==1 and not q.locator('#lf').count(),'qayta ochilganda parolsiz, barmoq izi bilan')
    q.close(); q=cx.new_page(); q.add_init_script(FK+"self.OKK=false;"); q.goto(U); q.wait_for_selector('#lk'); q.wait_for_timeout(500); q.screenshot(path='/home/claude/go108/test/shots/a_key2.png'); ok(not q.locator('.g .k').count(),'barmoq izi oʻtmasa, panel ochilmaydi'); q.click('#lk [data-o]'); ok(q.locator('#lf').count()==1 and q.evaluate("localStorage.getItem('adm')")is None,'parol bilan kirishga oʻtsa bo‘ladi'); enter(q)
    q.evaluate("OKK=true;Object.defineProperty(document,'hidden',{get:()=>self.HD,configurable:true});HD=true;document.dispatchEvent(new Event('visibilitychange'));const D=Date.now;Date.now=()=>D()+4e5;HD=false;UN=0;document.dispatchEvent(new Event('visibilitychange'))"); q.wait_for_timeout(500); ok(q.evaluate('UN')==1 and not q.locator('#lk').count(),'5 daqiqadan keyin yana soʻraydi')
    q.route('**/api/admin',lambda r:r.abort()); q.reload(); q.wait_for_selector('#lk'); q.evaluate("OKK=true"); q.click('#lk [data-k]'); q.wait_for_selector('#rt'); ok(q.evaluate("!!localStorage.getItem('adm')"),'internet uzilsa kirish yoʻqolmaydi'); q.unroute('**/api/admin'); q.click('#rt'); q.wait_for_selector('.g .k'); ok(True,'qayta urinish')
    c2=b.new_context(viewport={'width':412,'height':869}); w=pg(c2,0); ok(not w.is_checked('#kp'),'brauzerda belgi oʻchiq'); enter(w); ok(w.evaluate("localStorage.getItem('adm')")is None,'belgilanmasa saqlanmaydi')
    q.click('#n [data-t=more]'); q.click('[data-to=conf]'); q.click('[data-oall]'); q.click('#d [data-y]'); q.wait_for_timeout(700); w.click('#n [data-t=users]'); w.wait_for_selector('#lf'); q.click('#n [data-t=home]'); q.wait_for_selector('.g .k'); ok(True,'boshqa qurilmalar chiqarildi, bu qoldi')
    t=q.evaluate("localStorage.getItem('adm')"); q.click('#out'); q.click('#d [data-y]'); q.wait_for_selector('#lf'); ok(q.evaluate("async t=>(await(await fetch('/api/admin',{method:'POST',headers:{authorization:'Bearer '+t},body:JSON.stringify({m:'who'})})).json()).err",t)=='auth','chiqilsa kalit serverda ham oʻladi')
    q.evaluate('SEC=false'); enter(q); ok(q.evaluate("localStorage.getItem('adm')")is None,'telefonda qulf boʻlmasa eslab qolinmaydi'); b.close()
print('XATO',er)

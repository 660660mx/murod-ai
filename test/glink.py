# Google bilan kirish va bogʻlash (soxta Google, 8788)
from playwright.sync_api import sync_playwright
U='http://localhost:8788/'; er=[]; import time; K=str(int(time.time()))
G="self.google={accounts:{id:{initialize(o){this.o=o},renderButton(e){e.innerHTML='<button id=gg class=btn>Google</button>';e.firstChild.onclick=()=>this.o.callback({credential:self.CR})}}}}"
def ok(c,s,x=''): print('✓' if c else '✗',s,x if not c else ''); c or er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome')
    def pg(cr):
        c=b.new_context(viewport={'width':412,'height':869},is_mobile=True,has_touch=True); q=c.new_page(); q.route('**/gsi/client',lambda r:r.fulfill(content_type='text/javascript',body=G)); q.on('pageerror',lambda e:er.append(str(e))); q.goto(U); q.wait_for_selector('#nick0'); q.evaluate("STORE.set.lang='uz';STORE.save();APP.go('hello')"); q.evaluate(f"self.CR='{cr}'"); return q
    A=pg('ok-'+K); A.fill('#nick0','Mehmon'); A.click('#adult'); A.click('#enter'); A.wait_for_function('NET.ok'); i=A.evaluate('NET.me.id'); A.evaluate("APP.go('settings')"); A.click('#goog'); A.wait_for_selector('#gg'); A.screenshot(path='/home/claude/go108/test/shots/s_g1.png'); A.click('#gg'); A.wait_for_function('NET.ok&&NET.me.google'); ok(A.evaluate('NET.me.id')==i,'mehmon hisobi Google ga bogʻlandi, oʻzgarmadi')
    B=pg('ok-'+K); B.click('#adult'); B.click('#goog'); B.wait_for_selector('#gg'); B.click('#gg'); B.wait_for_function('NET.ok'); ok(B.evaluate('NET.me.id')==i,'boshqa telefonda Google bilan oʻsha hisob ochildi')
    C=pg('ok-'+K); C.fill('#nick0','Boshqa'); C.click('#adult'); C.click('#enter'); C.wait_for_function('NET.ok'); j=C.evaluate('NET.me.id'); C.evaluate("async id=>{const f=(b,t)=>fetch('/api/admin',{method:'POST',headers:{authorization:'Bearer '+t},body:JSON.stringify(b)}).then(r=>r.json());const k=(await f({m:'login',login:'egasi',pass:'sinov-parol-108'})).token;return f({m:'money',id,star:5,bit:5},k)}",j)
    C.evaluate("APP.go('settings')"); C.click('#goog'); C.wait_for_selector('#gg'); C.click('#gg'); C.wait_for_selector('#dlg [data-y]'); C.wait_for_timeout(500); C.screenshot(path='/home/claude/go108/test/shots/s_g2.png'); C.click('#dlg [data-x]'); C.wait_for_function('NET.ok'); ok(C.evaluate('NET.me.id')==j,'band Google: soʻraydi, «qolish» da hisob joyida')
    C.click('#goog'); C.wait_for_selector('#gg'); C.click('#gg'); C.wait_for_selector('#dlg [data-y]'); C.click('#dlg [data-y]'); C.wait_for_function(f"NET.ok&&NET.me.id==='{i}'"); ok(True,'rozi boʻlsa oʻtadi'); b.close()
print('XATO',er)

import http.server,threading,functools,sys,time,os,glob
from playwright.sync_api import sync_playwright
os.makedirs('/tmp/w',exist_ok=True)
class H(http.server.SimpleHTTPRequestHandler):
    def translate_path(s,p):
        p=p.split('?')[0]; return '/tmp/v/en.bin' if p=='/en.bin' else '/home/claude/lab-ustoz/www'+p
    def log_message(s,*a): pass
http.server.ThreadingHTTPServer.allow_reuse_address=True
srv=http.server.ThreadingHTTPServer(('127.0.0.1',8124),H); threading.Thread(target=srv.serve_forever,daemon=True).start()
F=['/tmp/v/'+f+'.mp4' for f in sys.argv[1:]]
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader','--autoplay-policy=no-user-gesture-required'])
    c=b.new_context(viewport={'width':390,'height':844},device_scale_factor=2); g=c.new_page(); g.on('pageerror',lambda e:print('XATO',e)); g.on('console',lambda m:m.type=='error' and print('konsol',m.text[:200]))
    g.goto('http://127.0.0.1:8124/index.html?model=/en.bin'); g.wait_for_function('window.tayyor',timeout=20000); g.screenshot(path='/tmp/w/0.png')
    g.set_input_files('#fayl',F); g.wait_for_timeout(500); g.get_by_role('button',name='Boshlash').click(); t=time.time(); g.wait_for_timeout(9000); g.screenshot(path='/tmp/w/1.png')
    g.wait_for_function("!document.querySelector('#jonli').classList.contains('k')",timeout=380000); print('vaqt',round(time.time()-t)); print(g.inner_text('#jurnal')); print('xabar:',g.inner_text('#xabar')); g.screenshot(path='/tmp/w/2.png',full_page=True)
    for i,n in ((1,'Oʻrgangani'),(2,'Sinov')): g.locator('nav button').nth(i).click(); g.wait_for_timeout(400); g.screenshot(path=f'/tmp/w/{i+2}.png',full_page=True); print(g.inner_text(f'#s{i}')[:900])
    b.close()

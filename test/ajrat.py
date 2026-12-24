import json,sys,glob,os,base64
from playwright.sync_api import sync_playwright
import http.server,threading,functools
root='/home/claude/lab-ustoz'
class H(http.server.SimpleHTTPRequestHandler):
    def translate_path(s,p):
        p=p.split('?')[0]
        return '/tmp/v/'+p[3:] if p.startswith('/v/') else root+('/www'+p if p.startswith('/yuz') or p.startswith('/test/yuz') and False else p.replace('/test/yuz','/www/yuz'))
    def log_message(s,*a): pass
srv=http.server.ThreadingHTTPServer(('127.0.0.1',8123),H); threading.Thread(target=srv.serve_forever,daemon=True).start()
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader','--autoplay-policy=no-user-gesture-required'])
    g=b.new_page(); g.on('pageerror',lambda e:print('XATO',e)); g.goto('http://127.0.0.1:8123/test/video.html'); g.wait_for_function('window.ok')
    for f in sys.argv[1:]:
        try: r=g.evaluate('u=>oqi(u)','/v/'+f+'.mp4')
        except Exception as e: print(f,'XATO',str(e)[:200]); continue
        if r['r0']: open(f'/tmp/v/{f}.jpg','wb').write(base64.b64decode(r['r0'].split(',')[1]))
        json.dump(r,open(f'/tmp/v/{f}.json','w')); print(f,round(r['davom'],1),r['w'],r['h'],'kadr',len(r['K']),'rasm',r['rasm'],r['bayt']//max(1,r['rasm']),{k:round(v,2) for k,v in r['h1'].items()},'vaqt',round(r['s'],1),flush=True)
    b.close()

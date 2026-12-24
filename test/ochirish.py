# Papka qismi oʻrniga soxtasi: oʻchirish faqat saqlangan fayl tekshirilgach, himoya sonidan keyin va faqat yaroqli videoda boʻlishi kerak
import http.server,threading,sys
from playwright.sync_api import sync_playwright
class H(http.server.SimpleHTTPRequestHandler):
    def translate_path(s,p):
        p=p.split('?')[0]; return '/tmp/v/en.bin' if p=='/en.bin' else '/tmp/v/'+p[3:] if p.startswith('/v/') else '/home/claude/lab-ustoz/www'+p
    def log_message(s,*a): pass
srv=http.server.ThreadingHTTPServer(('127.0.0.1',8125),H); threading.Thread(target=srv.serve_forever,daemon=True).start()
SOXTA='''window.J=[];window.F=FF.map(n=>({uri:n,ota:"y",nom:n+".mp4",hajm:n.length*1000,odam:""}));const D={};const T=%s;
window.Capacitor={isNativePlatform:()=>true,convertFileSrc:x=>x,Plugins:{LabPapka:{holat:async()=>({bor:true}),royxat:async()=>({fayllar:[...F]}),ekran:async()=>{},nusxa:async({uri})=>({yol:"/v/"+uri+".mp4"}),ovoz:async()=>{throw new Error("x")},tozala:async()=>{},
yoz:async({nom,data,davomi})=>{const b=Uint8Array.from(atob(data),c=>c.charCodeAt(0));D[nom]=davomi?new Uint8Array([...D[nom],...b]):b},tekshir:async({nom})=>{J.push("tekshir");let c=-1;for(const x of D[nom]){c^=x;for(let k=0;k<8;k++)c=c&1?(c>>>1)^0xedb88320:c>>>1}return{hajm:D[nom].length,crc:((c^-1)>>>0)+T}},
ochir:async({uri})=>{J.push("ochir "+uri);F=F.filter(f=>f.uri!==uri)},kochir:async({uri,joy})=>{J.push("kochir "+uri+" "+joy);F=F.filter(f=>f.uri!==uri)}}}};'''
def sina(nom,fayl,seed,ochir,buz):
    c=b.new_context(viewport={'width':390,'height':844}); g=c.new_page(); g.on('pageerror',lambda e:print('XATO',e)); g.add_init_script('const FF=%s;'%fayl+SOXTA%buz)
    U='http://127.0.0.1:8125/index.html?model=/en.bin'; g.goto(U); g.wait_for_function('window.tayyor')
    g.evaluate('''async([n,o])=>{const d=await new Promise(k=>{const r=indexedDB.open("labustoz");r.onsuccess=()=>k(r.result)});const t=d.transaction(["video","holat"],"readwrite");for(let i=0;i<n;i++)t.objectStore("video").put({id:"s"+i,ochirilgan:true});t.objectStore("holat").put(o,"ochirish");await new Promise(k=>t.oncomplete=k)}''',[seed,ochir]); g.reload(); g.wait_for_function('window.tayyor')
    g.get_by_role('button',name='Boshlash').click(); g.wait_for_timeout(1500); g.wait_for_function("!document.querySelector('#jonli').classList.contains('k')",timeout=200000); print(nom,'|',g.evaluate('J'),'| navbatda qoldi',g.evaluate('F.length'),'|',g.inner_text('#xabar')); c.close()
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader','--autoplay-policy=no-user-gesture-required'])
    sina('himoya ishlaydi (3 ta)','["swiz3n"]',3,True,0); sina('20 dan keyin','["swiz3n","bola"]',25,True,0); sina('kalit oʻchiq','["sbia1a"]',25,False,0); sina('buzilgan nusxa','["swiz3n"]',25,True,1); b.close()

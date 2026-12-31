# Ulanishlar sahifasi (8791, soxta Google: /tmp/cc/g29.js yoki test/v29.js dagi 9096)
import json,subprocess
from playwright.sync_api import sync_playwright
er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,'' if c else str(x)[:400],flush=True)
    if not c: er.append(s)
pk=subprocess.run(['openssl','genpkey','-algorithm','RSA','-pkeyopt','rsa_keygen_bits:2048'],capture_output=True,text=True).stdout
A={'name':'murod1-firebase-adminsdk.json','mimeType':'application/json','buffer':json.dumps({'type':'service_account','project_id':'murod1','private_key':pk,'client_email':'firebase-adminsdk-x@murod1.iam.gserviceaccount.com'}).encode()}
G={'name':'google-services.json','mimeType':'application/json','buffer':json.dumps({'project_info':{'project_number':'172845900450','project_id':'murod1'},'client':[{'client_info':{'mobilesdk_app_id':'1:1:android:a','android_client_info':{'package_name':'uz.go108.app'}},'api_key':[{'current_key':'AIzaSinov'}]}],'configuration_version':'1'}).encode()}
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); L=[]
    for w,h in ((412,869),(1280,800)):
        D=b.new_context(viewport={'width':w,'height':h},is_mobile=w<500,has_touch=w<500).new_page(); D.on('pageerror',lambda e:L.append(str(e))); D.goto('http://localhost:8791/admin/'); D.fill('#p','sinov-parol-108'); D.click('.b.p'); D.wait_for_selector('#v .wdg, #v .c',timeout=20000)
        D.evaluate("ADMX.root('culs')"); D.wait_for_selector('#ulf',state='attached'); 
        D.screenshot(path=f'/tmp/cc/sh/ul{w}a.png',full_page=True)
        if w<500:
            D.set_input_files('#ulf',[A,G]); D.wait_for_timeout(2500); t=D.inner_text('#v'); ok('ulangan' in t and 'qoʻyilgan' in t,'ikkala fayl birdan tanlandi',t)
            D.click('[data-cx="ult:fcm"]'); D.wait_for_selector('#d h2'); ok('Ishlayapti' in D.inner_text('#d'),'tekshirish'); D.click('#d [data-n]')
            D.click('[data-cx="ulk:yt"]'); D.fill('#ulv0','AIzaNotogri1'); D.click('#d [data-k]'); D.wait_for_timeout(700); ok('Ulanmadi' in D.inner_text('#d'),'xato kalit aytiladi',D.inner_text('#d')); D.click('#d [data-n]')
            D.click('[data-cx="ulk:yt"]'); D.fill('#ulv0','AIzaTogri12345'); D.click('#d [data-k]'); D.wait_for_timeout(900); ok(D.locator('[data-cx="uld:yt"]').count()==1,'YouTube ulandi')
            D.set_input_files('#ulf',[{'name':'x.txt','mimeType':'text/plain','buffer':b'salom'}]); D.wait_for_timeout(700); ok('mos emas' in D.inner_text('#t'),'boshqa fayl rad',D.inner_text('#t'))
            r=D.evaluate("document.documentElement.scrollWidth<=innerWidth"); ok(r,'yonga chiqmaydi')
        D.screenshot(path=f'/tmp/cc/sh/ul{w}.png',full_page=True)
    ok(not L,'JS xatosi yoʻq',L)
print('XATO' if er else 'hammasi oʻtdi',er)

# 108 Command Center: statistika markazi, bepul AI, yangi koʻrinish (8787, avval node test/v26.js)
import sys,time,hmac,hashlib,struct,base64
from playwright.sync_api import sync_playwright
er=[]; O='/tmp/cc/sh/'
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,'' if c else str(x)[:300],flush=True)
    if not c: er.append(s)
def totp(k,o=0):
    h=hmac.new(base64.b32decode(k),struct.pack('>Q',int(time.time())//30+o),hashlib.sha1).digest(); i=h[19]&15; return '%06d'%((struct.unpack('>I',h[i:i+4])[0]&0x7fffffff)%10**6)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); L=[]
    def page(w=412,h=869):
        c=b.new_context(viewport={'width':w,'height':h},is_mobile=w<500,has_touch=w<500,accept_downloads=True); D=c.new_page(); D.on('pageerror',lambda e:L.append(str(e))); D.goto('http://localhost:8787/admin/'); return D
    def login(D,l,pw,code=None):
        if l: D.fill('#l',l) if D.locator('#l').count() else D.fill('input[autocapitalize]',l)
        D.fill('#p',pw); D.click('.b.p')
        if code: D.wait_for_selector('#cdl:not([hidden])'); D.fill('#cd2',code); D.click('.b.p')
        D.wait_for_selector('#v .wdg, #v .c.er',timeout=20000)
    go=lambda D,k:(D.evaluate(f"ADMX.root('{k}')"),D.wait_for_function("!document.querySelector('#v .sk')"),D.wait_for_timeout(300))
    def sudo(D):
        D.wait_for_timeout(500)
        if D.locator('#sdp').count(): D.fill('#sdp','sinov-parol-108'); D.click('#sdf .b.p'); D.wait_for_timeout(700)
    D=page(); login(D,'','sinov-parol-108')
    ec=lambda i:D.wait_for_function(f"(()=>{{const e=document.querySelector('#{i}');return e&&e.querySelector('canvas')&&echarts.getInstanceByDom(e)}})()",timeout=20000)
    ok(D.evaluate("document.documentElement.dataset.th")=='dark','birinchi ochilishda tungi mavzu'); D.wait_for_timeout(500); D.screenshot(path=O+'s_home.png',full_page=True)
    go(D,'cstats'); ec('ecm'); D.wait_for_timeout(700); D.screenshot(path=O+'s_all.png',full_page=True); ok(D.locator('.hero').count()==1,'boʻlim boshi')
    for g in ('h','d','w','m','y'): D.click(f'[data-cx="stg:{g}"]'); D.wait_for_timeout(700); ec('ecm'); ok('undefined' not in D.inner_text('#v') and 'NaN' not in D.inner_text('#v'),'koʻrinish: '+g)
    for r in ('1','y1','7','30','90','365','all'): D.click(f'[data-cx="str:{r}"]'); D.wait_for_timeout(500); ec('ecm')
    D.click('[data-cx="str:c"]'); D.wait_for_selector('#qa'); D.fill('#qa','2026-12-01'); D.fill('#qb','2026-12-31'); D.click('[data-cx=stc]'); D.wait_for_timeout(600); ok('31' in D.inner_text('.tb'),'oʻz davri'); D.click('[data-cx="str:30"]'); D.wait_for_timeout(500); D.click('[data-cx="stm:new"]'); D.wait_for_timeout(500); D.select_option('#qkd','stack'); D.wait_for_timeout(600); ec('ecm'); D.select_option('#qcm','year'); D.wait_for_timeout(600); ok(1,'chizma turi va yil bilan solishtirish'); D.select_option('#qkd','line'); D.wait_for_timeout(400)
    with D.expect_download() as f: D.click('[data-cx=stx]')
    import zipfile; z=zipfile.ZipFile(f.value.path()); ok(z.testzip() is None and any('sheet1' in n for n in z.namelist()),'haqiqiy Excel fayl')
    D.click('[data-cx="stt:one"]'); D.click('[data-cx=sto]'); D.wait_for_selector('[data-pu]'); D.fill('#pks','V1'); D.wait_for_timeout(900); D.locator('[data-pu]').first.click(); ec('ecr'); ec('ech'); ec('ecc'); D.wait_for_timeout(700); D.screenshot(path=O+'s_one.png',full_page=True); ok('Rekordlari' in D.inner_text('#v') and 'undefined' not in D.inner_text('#v'),'oʻyinchi statistikasi')
    D.locator('[data-cx^="vs2:"]').first.click(); D.wait_for_selector('.pl'); ec('ecr'); D.wait_for_timeout(600); D.screenshot(path=O+'s_vs.png',full_page=True); ok('Yonma-yon' in D.inner_text('#v'),'ikki oʻyinchi solishtirildi')
    D.click('[data-cx="stt:top"]'); D.wait_for_timeout(800); ec('ech'); D.screenshot(path=O+'s_top.png',full_page=True)
    for k in ('wins','hours','ball','wp','days'): D.select_option('#qtk',k); D.wait_for_timeout(350)
    ok('undefined' not in D.inner_text('#v'),'reytinglar')
    D.click('[data-cx="stt:ask"]'); D.wait_for_selector('#qq')
    for q,x in (('bugun soatlik oʻyinlar','Bugun'),('Oxirgi 7 kunda eng koʻp yutgan kim','yutgan'),('сколько новых игроков за прошлый месяц','Yangi'),('«V1» 30 kunda nechta oʻyin oʻynadi','V1'),('dekabrda qancha bit sarflandi','Sarflangan')): D.fill('#qq',q); D.click('[data-cx=qgo]'); D.wait_for_timeout(900); t=D.inner_text('#qan'); ok(x in t.split(q,1)[1][:200],q,t[:250])
    D.screenshot(path=O+'s_ask.png',full_page=True)
    D.evaluate("(async()=>{const u=(await ADMX.api('users',{q:'V0'})).list[0];ADMX.goT('users',{cur:u.id})})()"); D.wait_for_selector('[data-sg="ut:stat"]'); D.click('[data-sg="ut:stat"]'); ec('ecr'); ok(1,'oʻyinchi sahifasida Statistika boʻlimi')
    go(D,'caiks'); sudo(D); D.wait_for_timeout(300); D.click('[data-cx="akk:groq"]'); D.fill('#akv','gsk_ekran_sinov_1234567890'); D.click('#d [data-k]'); sudo(D); D.wait_for_timeout(700); ok('7890' in D.inner_text('#v') and 'ekran_sinov' not in D.content(),'AI kaliti yashirin saqlandi'); D.screenshot(path=O+'s_ai.png',full_page=True); D.click('[data-cx="akd:groq"]'); D.click('#d [data-y]'); D.wait_for_timeout(500)
    go(D,'csec'); D.click('[data-cx=mnew]'); sudo(D); D.wait_for_selector('#qr0 svg'); ok(1,'2-bosqich QR kodi'); D.screenshot(path=O+'s_qr.png'); D.click('#d [data-n]')
    go(D,'cbackup'); ok('shifrlanib' in D.inner_text('#v'),'Telegram zaxirasi'); go(D,'csegs')
    with D.expect_download() as f: D.click('[data-cx=sge]')
    ok('oyinchilar' in f.value.suggested_filename,'oʻyinchilar Excelda'); go(D,'home'); D.click('[data-cx=wed]'); D.wait_for_timeout(700); ok(D.locator('.grb').count()>3 and D.evaluate("!!self.Sortable"),'bloklarni surish'); D.click('[data-cx=wed]')
    K=page(1440,900); login(K,'','sinov-parol-108'); K.wait_for_timeout(700); K.screenshot(path=O+'k_home.png'); K.fill('#sdq','statis'); K.wait_for_timeout(200); ok(K.locator('#sdl button[data-t]').count()<4,'yon menyuda qidiruv'); K.fill('#sdq',''); K.evaluate("ADMX.root('cstats')"); K.wait_for_timeout(1800); K.screenshot(path=O+'k_stat.png'); ok(K.locator('#tbs span').count()>=2,'ochiq sahifalar qatori'); K.click('#tbs [data-tx]'); K.click('[data-cx=min]'); K.wait_for_timeout(200); ok(K.locator('.shl.min').count()==1,'menyu yigʻildi'); K.evaluate("ADMX.root('chealths')"); K.wait_for_timeout(900); K.screenshot(path=O+'k_sys.png')
    ok(not L,'sahifa xatosi yoʻq',L); b.close()
print('TAMOM' if not er else 'XATO: '+'; '.join(er)); sys.exit(bool(er))

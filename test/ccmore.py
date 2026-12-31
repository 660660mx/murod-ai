# 108 Command Center: asosiy ishlar ekranda oxirigacha bajariladi (8787, avval v26.js va v27.js)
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
    sudo_=lambda:sudo(D)
    uid=D.evaluate("(async()=>(await ADMX.api('users',{q:'Yetti3'})).list[0].id)()")
    go(D,'cmods'); ok('Yetti3' in D.inner_text('#v'),'moderatsiya navbati'); D.screenshot(path=O+'g_mod.png',full_page=True); D.click(f'[data-warn="{uid}"]'); ok(D.locator('#wt').count()==1,'navbatdan ogohlantirish oynasi'); D.click('#d [data-n]')
    go(D,'crecs'); D.fill('#rc1',uid); D.fill('#rc2','@egasi'); D.click('[data-cx=rca]'); D.wait_for_timeout(600); D.click('[data-cx="rco:0"]'); D.click('#d [data-ok]'); D.wait_for_timeout(400); ok(D.locator('#d [data-ok]').count()==1,'dalilsiz tasdiqlanmaydi'); [D.check(f'[data-rk={k}]') for k in ('nik','sana','dost')]; D.screenshot(path=O+'g_rec.png'); D.click('#d [data-ok]'); D.wait_for_timeout(600); D.click('[data-cx="rco:0"]'); D.click('#d [data-rs]'); D.click('#d [data-y]'); sudo(D); D.wait_for_selector('#d .code'); ok('Parol:' in D.inner_text('#d'),'vaqtinchalik parol berildi'); D.click('#d [data-n]')
    D.evaluate("ADMX.api('mknews',{title:'Ekran',body:'Matn'})"); D.wait_for_timeout(300); go(D,'cnewss'); D.click('[data-cx="nwe:0"]'); D.fill('[data-nt=ru]','Экран'); D.fill('[data-nb=uz]','Yangi matn'); D.screenshot(path=O+'g_news.png'); D.click('#d [data-k]'); D.wait_for_timeout(600); ok('ru' in D.inner_text('#v'),'tarjima saqlandi'); D.click('[data-cx="nwh:0"]'); D.click('#d [data-bk]'); D.wait_for_timeout(600); ok(D.evaluate("(async()=>(await ADMX.api('cnews0')).list[0].body)()")=='Matn','eski matn qaytdi')
    go(D,'crulevs'); ok('hozirgi' in D.inner_text('#v'),'qoida versiyalari'); D.screenshot(path=O+'g_rul.png'); D.locator('[data-cx^="rvb:"]').first.click(); D.click('#d [data-y]'); D.wait_for_timeout(700); ok(D.evaluate("(async()=>(await ADMX.api('uis')).game.turn)()")!=41,'eski oʻyin sozlamasi qaytdi')
    go(D,'carts'); D.click('[data-cx=arn]'); D.set_input_files('#ar1','/home/claude/go108ref/www/img/bot.jpg'); D.wait_for_function("/MB/.test(document.querySelector('#ar0').textContent)"); D.click('#d [data-k]'); D.wait_for_timeout(500); ok('bot.jpg' in D.inner_text('#v'),'fayl izi yozildi')
    go(D,'csums'); D.screenshot(path=O+'g_sum.png',full_page=True); ok('Prognoz' in D.inner_text('#v'),'aqlli xulosa')
    with D.expect_download() as f: D.click('[data-cx=sms]')
    ok('xulosa' in f.value.suggested_filename,'xulosa faylga saqlandi')
    for k in ('ccamps','cplats','cmms'): go(D,k); D.screenshot(path=O+f'g_{k}.png',full_page=True); ok(len(D.inner_text('#v'))>80 and 'undefined' not in D.inner_text('#v') and 'NaN' not in D.inner_text('#v'),k)
    go(D,'creps'); D.select_option('#rp1','faol'); D.click('[data-cx=rpg]'); D.wait_for_selector('#rbv table'); D.uncheck('[data-rcol="0"]'); D.select_option('#rb1','2'); D.check('#rb2'); D.wait_for_timeout(200); ok(D.locator('#rbv th').count()==4,'ustun olib tashlandi'); D.click('[data-cx=rss]'); D.fill('#rsn','Eng faollar'); D.screenshot(path=O+'g_rep.png'); D.click('#d [data-k]'); D.wait_for_timeout(400); go(D,'home'); D.wait_for_timeout(500); ok('Eng faollar' in D.inner_text('#v'),'oʻz hisoboti asosiy sahifada blok boʻldi'); D.screenshot(path=O+'g_home.png',full_page=True)
    go(D,'cautos'); D.select_option('#ak1','on'); D.fill('#ak2','500'); D.select_option('#ak5','sup'); D.select_option('#as1','rep'); D.select_option('#as2','xul'); D.fill('#ak4','Ikki shart'); D.click('[data-cx=aua]'); D.wait_for_timeout(600); ok('Ikki shart' in D.inner_text('#v') and ' va ' in D.inner_text('#v'),'koʻp qadamli qoida'); D.screenshot(path=O+'g_aut.png',full_page=True)
    go(D,'cme'); D.click('[data-cx="mth:light"]'); D.wait_for_timeout(300); go(D,'cme'); D.fill('#pfn','Kechki'); D.click('[data-cx=pfa]'); D.wait_for_timeout(400); D.click('[data-cx="mth:dark"]'); D.wait_for_timeout(300); go(D,'cme'); D.click('[data-cx="pfu:Kechki"]'); D.wait_for_timeout(600); ok(D.evaluate("document.documentElement.dataset.th")=='light','ish joyi profiliga oʻtildi')
    D.evaluate("(async()=>{const u=(await ADMX.api('users',{q:'V0'})).list[0];u&&ADMX.goT('users',{cur:u.id})})()"); D.wait_for_timeout(700)
    if D.locator('[data-sg="ut:t360"]').count(): D.click('[data-sg="ut:t360"]'); D.wait_for_timeout(900); ok(D.locator('svg [data-u]').count()>0,'munosabatlar chizmasi'); D.screenshot(path=O+'g_360.png',full_page=True); i=D.locator('svg [data-u]').first; i.click(); D.wait_for_timeout(600)
    go(D,'ctests'); D.click('[data-cx=tsr]'); D.wait_for_selector('#tsl .tag',timeout=90000); ok('hammasi oʻtdi' in D.inner_text('#tsl'),'oʻz-oʻzini sinash',D.inner_text('#tsl')[:300]); go(D,'ctests'); ok('Oldingi sinovlar' in D.inner_text('#v') and '/ 45' in D.inner_text('#v') or 'Yigʻishdan oldingi' in D.inner_text('#v'),'sinov tarixi')
    go(D,'home'); D.context.set_offline(True); go(D,'live'); D.evaluate("ADMX.root('home')"); D.wait_for_function("/dagi nusxa/.test(document.querySelector('#v').innerText)",timeout=20000); ok(1,'aloqa yoʻqda oxirgi nusxa koʻrinadi'); D.context.set_offline(False)
    ok(not L,'sahifa xatosi yoʻq',L); b.close()
print('TAMOM' if not er else 'XATO: '+'; '.join(er)); sys.exit(bool(er))

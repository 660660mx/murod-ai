# 108 Command Center: asosiy ishlar ekranda oxirigacha bajariladi (8787, avval node test/v26.js)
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
    # qidiruv
    D.click('[data-cx=pal]'); D.fill('#pqi','V1'); D.wait_for_selector('#po h3:has-text("Oʻyinchi")'); D.wait_for_timeout(400); D.screenshot(path=O+'f_pal.png'); D.locator('#po button:has-text("V1")').first.click(); D.wait_for_selector('#v h2:has-text("V1")'); ok(1,'qidiruvdan oʻyinchi ochildi')
    D.click('[data-sg="ut:t360"]'); D.wait_for_selector('.tmt'); D.screenshot(path=O+'f_360.png',full_page=True); ok('Oʻyin' in D.inner_text('#v'),'360° tarix')
    D.locator('.tmt[data-cx^="rp:"]').first.click(); D.wait_for_selector('#rpb .se'); n0=D.inner_text('#rpb'); [D.click('[data-m="1"]') for _ in range(6)]; ok(D.inner_text('#rpb')!=n0 and D.inner_text('#rpn').startswith('7 /'),'oʻyin yurishma-yurish koʻrsatiladi'); D.screenshot(path=O+'f_replay.png')
    e=D.evaluate("(()=>{const r=document.querySelector('#rpi');r.value=r.max;r.dispatchEvent(new Event('input'));return document.querySelector('#rpb').innerText})()"); ok('undefined' not in e and 'NaN' not in e,'oxirgi qadam',e); D.click('#d [data-n]')
    # xodim, tasdiq
    go(D,'cpols'); D.check('[data-ap=ban]'); D.click('[data-cx=pols]'); sudo(D); D.wait_for_timeout(600)
    go(D,'staff'); D.click('[data-cx=rled]'); D.fill('#rl0','sinovchi'); D.fill('#rl1','parol-12345'); D.select_option('#rl2','moderator'); D.screenshot(path=O+'f_role.png'); D.click('#d [data-k]'); sudo(D); D.wait_for_timeout(500); ok('sinovchi' in D.inner_text('#v') and 'Moderator' in D.inner_text('#v'),'rol bilan xodim qoʻshildi')
    M=page(); login(M,'sinovchi','parol-12345'); ok(M.evaluate("!ADMX.SEC.flatMap(x=>x[1]).some(x=>x[0]==='cdbs'&&ADMX.ok1(x))"),'xodimga egasi boʻlimlari yopiq')
    uid=D.evaluate("(async()=>(await ADMX.api('users',{q:'V2'})).list[0].id)()"); D.evaluate(f"ADMX.api('ban',{{id:'{uid}',k:'ban',h:0}})"); D.wait_for_timeout(300); M.evaluate(f"ADMX.api('ban',{{id:'{uid}',k:'ban',h:1,why:'sinov'}})"); M.wait_for_timeout(500)
    ok(D.evaluate(f"(async()=>(await ADMX.api('user',{{id:'{uid}'}})).u.ban)()")<time.time()*1000,'xodim bloklashi tasdiqsiz bajarilmadi'); go(D,'cappr'); D.screenshot(path=O+'f_appr.png'); D.locator('[data-cx^="apy:"]').first.click(); D.click('#d [data-y]'); D.wait_for_timeout(800); ok(D.evaluate(f"(async()=>(await ADMX.api('user',{{id:'{uid}'}})).u.ban)()")>time.time()*1000,'egasi tasdiqlagach bajarildi')
    go(D,'audit'); ok(D.locator('.df').count()>0,'jurnalda oldingi → keyingi qiymat'); D.screenshot(path=O+'f_audit.png')
    # tizim
    go(D,'cbackup'); D.click('[data-cx=bak]'); D.click('#d [data-y]'); D.wait_for_timeout(1500); go(D,'cbackup'); D.locator('[data-cx^="bkv:"]').first.click(); D.wait_for_selector('#bkr .tag'); ok('yaroqli' in D.inner_text('#bkr'),'zaxira ochilib tekshirildi',D.inner_text('#bkr'))
    go(D,'cdbs'); D.click('[data-cx=cir]'); D.wait_for_selector('#cir .r'); ok('ok' in D.inner_text('#cir'),'butunlik tekshiruvi'); D.click('[data-cx="dbt:users"]'); sudo(D); D.wait_for_selector('.tb.db'); D.screenshot(path=O+'f_db.png'); ok(D.locator('.tb.db tbody tr').count()>3,'jadval ochildi'); D.click('[data-cx="dbt:"]')
    go(D,'csand'); D.click('[data-cx=prc]'); D.wait_for_selector('#prr .tag'); ok('aynan' in D.inner_text('#prr'),'server va panel qoidasi bir xil',D.inner_text('#prr')); D.click('details summary'); D.select_option('#fx2','6'); D.click('[data-cx=sbx]'); D.wait_for_selector('#sbr table',timeout=60000); ok('Sinov qoidasi' in D.inner_text('#sbr'),'oʻzgargan qoida solishtirildi'); D.screenshot(path=O+'f_sand.png',full_page=True)
    go(D,'cflags'); D.uncheck('[data-fl0=music]'); D.click('[data-cx=fls]'); D.click('#d [data-y]'); D.wait_for_timeout(700); ok(D.evaluate("(async()=>(await ADMX.api('uis')).list.some(x=>x.j.hide?.includes('music')&&x.st))()"),'funksiya yashirildi'); D.check('[data-fl0=music]'); D.click('[data-cx=fls]'); D.click('#d [data-y]'); D.wait_for_timeout(700); ok(not D.evaluate("(async()=>(await ADMX.api('uis')).list.some(x=>x.j.hide?.includes('music')&&x.st))()"),'funksiya qaytdi')
    go(D,'csims'); D.evaluate("document.querySelectorAll('[data-sm1]').forEach(e=>{e.value=200;e.dispatchEvent(new Event('input',{bubbles:true}))})"); ok('Natija' in D.inner_text('#smr'),'simulyator hisobladi'); D.screenshot(path=O+'f_sim.png')
    go(D,'creps'); D.select_option('#rp1','kunlik'); D.click('[data-cx=rpg]'); D.wait_for_selector('#rpr table')
    with D.expect_download() as f: D.click('[data-cx=rpc]')
    ok('hisobot' in f.value.suggested_filename,'hisobot CSV yuklandi')
    go(D,'ctpls'); D.click('[data-cx="tpe:0"]'); D.fill('#tp2','Bayram'); D.fill('#tp3','Bayram bilan!'); D.click('#d [data-k]'); D.wait_for_timeout(500); go(D,'cscheds'); D.wait_for_selector('#sct'); D.select_option('#sct',label='Bayram'); ok(D.input_value('#sc2')=='Bayram bilan!','shablon rejaga qoʻyildi'); D.click('[data-cx=scg]'); D.click('#d [data-y]'); D.wait_for_timeout(600); ok('Bayram' in D.inner_text('#v'),'rejali yangilik roʻyxatda'); D.screenshot(path=O+'f_sched.png',full_page=True); D.locator('[data-cx^="scd:"]').first.click(); D.click('#d [data-y]'); D.wait_for_timeout(400)
    go(D,'cincs'); D.click('[data-cx=inn]'); D.fill('#in1','Sinov nosozligi'); D.click('#d [data-k]'); D.wait_for_timeout(500); D.click('[data-cx="ino:0"]'); D.set_input_files('#io5','/home/claude/go108ref/www/img/bot.jpg'); D.fill('#io4','Sabab topildi'); D.select_option('#io1','yopildi'); D.click('#d [data-k]'); D.wait_for_timeout(1200); ok(D.evaluate("(async()=>{const x=(await ADMX.api('cinc0')).list.find(x=>x.title==='Sinov nosozligi');return x.st==='yopildi'&&x.log.some(l=>l.ev)})()"),'hodisa dalil bilan yopildi')
    go(D,'cais'); D.fill('#ait','Pul harakati qanday?'); D.click('[data-cx=ais]'); D.wait_for_selector('.aib details',timeout=20000); ok('muomala' in D.inner_text('#aim'),'AI boʻlmasa ham haqiqiy raqamlar chiqadi'); D.screenshot(path=O+'f_ai.png')
    go(D,'ctests'); D.click('[data-cx=tsr]'); D.wait_for_selector('#tsl .tag',timeout=60000); ok('hammasi oʻtdi' in D.inner_text('#tsl'),'oʻz-oʻzini sinash',D.inner_text('#tsl')[:200]); D.screenshot(path=O+'f_test.png')
    go(D,'cprofs'); D.fill('#cpn','Asl'); D.click('[data-cx=cpa]'); D.wait_for_timeout(500); D.evaluate("ADMX.api('setgame',{turn:77,wait:9,max:0,deal:5})"); D.wait_for_timeout(300); go(D,'cprofs'); D.locator('[data-cx^="cpu:"]').first.click(); D.click('#d [data-y]'); sudo(D); D.wait_for_timeout(600); ok(D.evaluate("(async()=>(await ADMX.api('uis')).game.turn)()")!=77,'sozlama profili qaytarildi')
    go(D,'cscheds'); D.wait_for_selector('#sc1'); D.fill('#sc1','Salom'); D.fill('#sc2','Matn'); D.click('[data-cx=scp]'); ok('Salom' in D.inner_text('#d'),'xabar oldindan koʻriladi'); D.click('#d [data-n]')
    # ikki versiya farqi
    ok(D.evaluate("(async()=>{const v=(await ADMX.api('vers')).list[0],n=await ADMX.api('vnew',{id:v.id,name:'Farq sinovi'});const q=(await ADMX.api('vfiles',{id:n.id})).list.find(z=>z.tx&&z.n>300&&z.n<20000&&/\\.js$/.test(z.p)).p;const f=await ADMX.api('vfget',{id:n.id,p:q});return !!await ADMX.api('vfput',{id:n.id,p:q,x:f.x+'\\n// farq qatori'})})()"),'sinov versiyasi yaratildi'); go(D,'cdiffs'); D.click('[data-cx=vdg]'); D.wait_for_selector('#vdr .c'); ok('1 ta faylda' in D.inner_text('#vdr'),'faqat oʻzgargan fayl chiqdi',D.inner_text('#vdr')[:200]); D.click('[data-cx="vdf:0"]'); D.wait_for_selector('.dfl .a'); ok('farq qatori' in D.inner_text('.dfl .a >> nth=-1'),'qator farqi koʻrinadi'); D.screenshot(path=O+'f_diff.png'); D.click('#d [data-n]')
    # koʻrinish
    go(D,'cme'); D.click('[data-cx="mlg:ru"]'); D.wait_for_timeout(500); ok('Главная' in D.inner_text('#n'),'ruscha'); go(D,'home'); ok('Сейчас онлайн' in D.inner_text('#v'),'asosiy sahifa ruscha'); D.screenshot(path=O+'f_ru.png'); go(D,'cme'); D.click('[data-cx="mlg:en"]'); D.wait_for_timeout(400); ok('Overview' in D.inner_text('#n'),'inglizcha'); D.click('[data-cx="mth:dark"]'); D.wait_for_timeout(300); ok(D.evaluate("document.documentElement.dataset.th")=='dark','tungi mavzu'); D.click('[data-cx="mlg:uz"]'); D.wait_for_timeout(1300); D.reload(); D.wait_for_selector('#v .wdg'); ok(D.evaluate("document.documentElement.dataset.th")=='dark','mavzu eslab qolindi')
    D.click('[data-cx=wed]'); D.wait_for_selector('.wdt'); D.click('[data-cx="whd:hrs"]'); D.wait_for_timeout(500); D.click('[data-cx=wed]'); D.wait_for_timeout(700); ok('Oxirgi 24 soat: onlayn' not in D.inner_text('#v'),'blok yashirildi')
    # 2-bosqich
    go(D,'csec'); D.click('[data-cx=mnew]'); sudo(D); D.wait_for_selector('.code'); k=D.inner_text('.code').replace(' ',''); D.screenshot(path=O+'f_mfa.png'); D.fill('#mcd',totp(k)); D.click('#d [data-k]'); D.wait_for_selector('h2:has-text("Zaxira kodlar")'); rc=D.inner_text('.code').split('\n')[0]; D.click('#d [data-ok]')
    Z=page(); Z.fill('#p','sinov-parol-108'); Z.click('.b.p'); Z.wait_for_selector('#cdl:not([hidden])'); Z.fill('#cd2','000000'); Z.click('.b.p'); Z.wait_for_timeout(800); ok(Z.locator('#p').count()==1,'xato kod kiritmaydi'); Z.fill('#cd2',rc); Z.click('.b.p'); Z.wait_for_selector('#v .wdg'); ok(1,'zaxira kod bilan kirildi'); D.wait_for_timeout(300)
    r2=D.evaluate("ADMX.api('cmfaset',{k:'off',code:'%s'})"%totp(k,1)); ok(r2,'2-bosqich oʻchirildi (sinovdan keyin)'); go(D,'cpols'); D.uncheck('[data-ap=ban]'); D.click('[data-cx=pols]'); D.wait_for_timeout(500)
    ok(not L,'sahifa xatosi yoʻq',L); b.close()
print('TAMOM' if not er else 'XATO: '+'; '.join(er)); sys.exit(bool(er))

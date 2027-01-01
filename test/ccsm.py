# Marketing sahifasi (8793, soxta tarmoqlar, test/v33.js dan keyin)
import json,io
from playwright.sync_api import sync_playwright
er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,'' if c else str(x)[:500],flush=True)
    if not c: er.append(s)
from PIL import Image
bf=io.BytesIO(); Image.new('RGBA',(2400,1600),(40,90,200,255)).save(bf,'PNG')
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); L=[]
    for w,h in ((412,869),(1280,800)):
        D=b.new_context(viewport={'width':w,'height':h},is_mobile=w<500,has_touch=w<500,accept_downloads=True).new_page(); D.on('pageerror',lambda e:L.append(str(e)))
        D.goto('http://localhost:8793/admin/'); D.fill('#p','sinov-parol-108'); D.click('.b.p'); D.wait_for_selector('#v .wdg, #v .c',timeout=20000); D.evaluate("ADMX.root('csmm')"); D.wait_for_selector('[data-cx="smt:taq"]')
        for k in ('um','taq','pos','yoz','med','avt','nat','ula'):
            D.click(f'.sg [data-cx="smt:{k}"]'); D.wait_for_timeout(1500); t=D.inner_text('#v'); ok(not any(z in t for z in ('undefined','NaN','[object')) and len(t)>90 and 'ochilmadi' not in t,f'{w}: {k}',t[:300]); ok(D.evaluate("document.documentElement.scrollWidth<=innerWidth"),f'{w}: {k} sigʻadi'); D.screenshot(path=f'/tmp/cc/sh/sm{w}{k}.png',full_page=True)
        D.click('.sg [data-cx="smt:taq"]'); D.wait_for_timeout(700); D.click('[data-cx="sml:o"]'); D.wait_for_timeout(900); D.screenshot(path=f'/tmp/cc/sh/sm{w}oy.png'); D.click('[data-cx="sml:h"]'); D.wait_for_timeout(700)
        D.evaluate("CC.act('smw')"); D.wait_for_timeout(900); D.click('[data-cx="smz:tg"]'); D.wait_for_timeout(700); D.click('[data-cx="smz:ig"]'); D.wait_for_timeout(700); D.fill('#smx',f'Panel posti {w}'); D.set_input_files('#smf',[{'name':'rasm.png','mimeType':'image/png','buffer':bf.getvalue()}]); D.wait_for_selector('.mg img',timeout=15000); ok(D.input_value('#smx')==f'Panel posti {w}',f'{w}: matn yoʻqolmadi')
        D.click('[data-cx=smaf]'); D.wait_for_selector('#afc'); D.fill('[data-af=t]','Hafta oxiri birga oʻynaymiz'); D.fill('[data-af=b]','Doʻstlaringizni chaqiring'); D.wait_for_timeout(400); D.screenshot(path=f'/tmp/cc/sh/sm{w}af.png'); D.click('#d [data-k=p]'); D.wait_for_function("document.querySelectorAll('#v .mg img').length===2",timeout=15000); ok(True,f'{w}: afisha postga qoʻshildi')
        D.click('[data-cx=sma]'); D.wait_for_timeout(1800); ok(D.input_value('#smxig')!='',f'{w}: matn moslandi'); D.click('[data-cx="smg:plan"]'); D.wait_for_timeout(1500); ok(f'Panel posti' in D.inner_text('#v'),f'{w}: taqvimda',D.inner_text('#v')[:400]); D.screenshot(path=f'/tmp/cc/sh/sm{w}cal.png',full_page=True)
        D.locator('.ev',has_text='Panel posti').last.click(); D.wait_for_selector('#d .nd'); D.wait_for_timeout(500); D.screenshot(path=f'/tmp/cc/sh/sm{w}v.png'); D.click('#d [data-a=st]'); D.wait_for_timeout(900)
        D.click('.sg [data-cx="smt:avt"]'); D.wait_for_timeout(700); D.click('[data-cx="smre:0"]'); D.wait_for_selector('#arn'); D.fill('#arn',f'Avto {w}'); D.click('#d [data-q="nets|ig"]'); D.wait_for_timeout(200); ok(D.input_value('#arn')==f'Avto {w}',f'{w}: nom saqlanadi'); D.locator('#d .mg [data-q]').first.click(); D.wait_for_timeout(200); D.click('#d [data-k="1"]'); D.wait_for_timeout(900); ok(f'Avto {w}' in D.inner_text('#v'),f'{w}: avtopilot'); D.click(f'.c:has-text("Avto {w}") [data-cx^="smro"]'); D.wait_for_timeout(600)
        D.click('.sg [data-cx="smt:ula"]'); D.wait_for_timeout(700)
        for k in ('tg','ig','fb','yt','tt'): D.click(f'[data-cx="smu:{k}"]'); D.wait_for_selector('#d .ol'); D.screenshot(path=f'/tmp/cc/sh/smu{k}{w}.png'); D.click('#d [data-n]')
        D.click('.sg [data-cx="smt:nat"]'); D.wait_for_timeout(900); 
        with D.expect_download(timeout=15000) as dl: D.click('[data-cx=smxl]')
        ok(dl.value.suggested_filename.endswith('.xlsx'),f'{w}: Excel')
    ok(not L,'JS xatosi yoʻq',L[:4])
print('XATO' if er else 'hammasi oʻtdi',er)

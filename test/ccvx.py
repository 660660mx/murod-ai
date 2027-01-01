# Ovozli yordamchi koʻrinishi: soxta mikrofon (ovoz fayli), server tanigichi STT_TEST, soxta AI. 8787, toʻldirilgan baza
from playwright.sync_api import sync_playwright
er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,'' if c else str(x)[:500],flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-ui-for-media-stream','--use-fake-device-for-media-stream','--use-file-for-fake-audio-capture=/tmp/cc/gap.wav','--autoplay-policy=no-user-gesture-required']); L=[]
    for w,h in ((412,869),(1280,800)):
        cx=b.new_context(viewport={'width':w,'height':h},is_mobile=w<500,has_touch=w<500,accept_downloads=True); D=cx.new_page(); D.on('pageerror',lambda e:L.append(str(e)))
        D.goto('http://localhost:8787/admin/'); D.fill('#p','sinov-parol-108'); D.click('.b.p'); D.wait_for_selector('#v .wdg, #v .c',timeout=20000); D.wait_for_selector('#vxb',timeout=5000)
        D.evaluate("CC.P.vx={ear:'srv',auto:0}"); D.click('#vxb'); D.wait_for_function("CC.vxGet().st==='lis'"); D.wait_for_timeout(2000); wave=D.evaluate("(()=>{const c=document.querySelector('#vxw');if(!c)return 0;const d=c.getContext('2d').getImageData(0,0,c.width,c.height).data;let n=0;for(let i=3;i<d.length;i+=4)if(d[i])n++;return n})()"); D.screenshot(path=f'/tmp/cc/sh/vx{w}l.png'); ok(wave>200,f'{w}: toʻlqin haqiqiy ovozdan chiziladi',wave)
        D.wait_for_function("CC.vxGet().R",timeout=12000); D.wait_for_timeout(500); t=D.inner_text('#vxp0'); ok('Bugungi' in t and 'Bugun' in t and '51' in t,f'{w}: ovoz → matn → javob',t); D.screenshot(path=f'/tmp/cc/sh/vx{w}r.png')
        def say(x): D.fill('#vxi',x); D.press('#vxi','Enter'); D.wait_for_function("!['und','exe','proc'].includes(CC.vxGet().st)",timeout=15000); D.wait_for_timeout(700); return D.inner_text('#vxp0') if D.locator('#vxp0').count() else ''
        t=say('Kechagi bilan solishtir'); ok('Farq' in t,f'{w}: kontekst',t); D.click('#vxp0 [data-vx=fy]')
        say('Xavfsizlik boʻlimini och'); ok(D.evaluate('ADMX.tab')=='csec',f'{w}: sahifa ochildi'); say('Oʻyinlar grafigini chiqar'); D.wait_for_timeout(1500); ok(D.evaluate('ADMX.tab')=='cbi',f'{w}: grafik')
        with D.expect_download(timeout=20000) as dl: say('Haftalik hisobotni tayyorla')
        ok(dl.value.suggested_filename.endswith('.pdf'),f'{w}: hisobot PDF'); D.wait_for_timeout(600)
        t=say('50000004 ni blokla'); ok(D.locator('#d #vxp').count()==1 and 'Sinov4' in D.inner_text('#d'),f'{w}: parol oynasi',t); D.screenshot(path=f'/tmp/cc/sh/vx{w}c.png'); D.fill('#vxp','xato-parol'); D.click('#d [data-k="1"]'); D.wait_for_timeout(1200); ok(D.locator('#d #vxp').count()==1,f'{w}: xato parolda bajarilmadi'); D.click('#d [data-k="0"]'); D.wait_for_timeout(700); ok('Bekor' in D.inner_text('#vxp0'),f'{w}: bekor')
        t=say('Zaxira nusxa ol'); ok(D.locator('[data-vx=c3]').count()==1,f'{w}: 3-daraja tugma'); D.click('[data-vx=c3]'); D.wait_for_timeout(2500); ok('Bajarildi' in D.inner_text('#vxp0'),f'{w}: bajarildi',D.inner_text('#vxp0'))
        ok(D.evaluate("document.documentElement.scrollWidth<=innerWidth"),f'{w}: yonga chiqmaydi'); D.click('[data-vx=x]')
        D.evaluate("ADMX.root('cvxs')"); D.wait_for_timeout(900)
        for k in ('yor','tar','set','sif'): D.click(f'[data-cx="vxt:{k}"]'); D.wait_for_timeout(1400); t=D.inner_text('#v'); ok('undefined' not in t and 'NaN' not in t and len(t)>60,f'{w}: {k}',t[:200]); D.screenshot(path=f'/tmp/cc/sh/vxp{w}{k}.png',full_page=True)
        D.click('[data-cx="vxt:tar"]'); D.wait_for_timeout(700); D.locator('[data-cx^="vxi:"]').first.click(); D.wait_for_selector('#d .tb'); D.click('#d [data-k="1"]'); D.wait_for_timeout(600)
    # son oʻqilishi
    ok(not L,'JS xatosi yoʻq',L[:5])
print('XATO' if er else 'hammasi oʻtdi',er)

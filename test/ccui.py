# 108 Command Center: hamma sahifa telefonda va kompyuterda, xatosiz va yoniga chiqmasdan ochiladimi (8787, server/public tayyor)
import sys
from playwright.sync_api import sync_playwright
O='/tmp/cc/sh/'; import os; os.makedirs(O,exist_ok=True); er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,'' if c else str(x)[:300],flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome')
    for nm,w,h,th in (('tel',412,869,'light'),('pc',1440,900,'dark')):
        ctx=b.new_context(viewport={'width':w,'height':h},is_mobile=w<500,has_touch=w<500,color_scheme=th,accept_downloads=True); D=ctx.new_page(); L=[]; at=['kirish']
        D.on('pageerror',lambda e:L.append(f'{at[0]}: {e}')); D.on('console',lambda m:L.append(f'{at[0]}: {m.text[:200]}') if m.type=='error' and '404' not in m.text else None)
        D.goto('http://localhost:8787/admin/'); D.fill('#p','sinov-parol-108'); D.click('.b.p'); D.wait_for_selector('.g .k',timeout=20000); D.screenshot(path=f'{O}{nm}_home.png',full_page=True)
        K=D.evaluate("[...ADMX.TABS,...ADMX.SEC.flatMap(x=>x[1])].map(x=>x[0])"); wide=[]; bad=[]
        for k in K:
            at[0]=k; D.evaluate(f"ADMX.root('{k}')"); D.wait_for_timeout(500)
            try: D.wait_for_function("!document.querySelector('#v .sk')",timeout=15000)
            except Exception: bad.append(k+' ochilmadi')
            if D.locator('#v .er').count(): bad.append(k+' xato')
            if len(D.inner_text('#v').strip())<10: bad.append(k+' boʻsh')
            s=D.evaluate('document.documentElement.scrollWidth'); s>w+1 and wide.append((k,s)); D.screenshot(path=f'{O}{nm}_{k}.png',full_page=True)
        ok(not bad,f'{nm}: {len(K)} sahifa ochiladi',bad); ok(not wide,f'{nm}: yoniga chiqmaydi',wide); ok(not L,f'{nm}: brauzer xatosi yoʻq',L)
    b.close()
print('TAMOM' if not er else 'XATO: '+'; '.join(er)); sys.exit(bool(er))

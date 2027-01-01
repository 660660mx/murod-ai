# Tahlil markazi va xarita: ekranlar, ichiga tushish, yuklab olish (8787, toʻldirilgan baza)
import json,sys
from playwright.sync_api import sync_playwright
er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,'' if c else str(x)[:500],flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); L=[]
    for w,h in ((412,869),(1280,800)):
        cx=b.new_context(viewport={'width':w,'height':h},is_mobile=w<500,has_touch=w<500,accept_downloads=True); D=cx.new_page(); D.on('pageerror',lambda e:L.append(str(e))); D.on('console',lambda m:L.append(m.text) if m.type=='error' else None)
        D.goto('http://localhost:8787/admin/'); D.fill('#p','sinov-parol-108'); D.click('.b.p'); D.wait_for_selector('#v .wdg, #v .c',timeout=20000)
        def env(k,wait='#v .c'):
            D.evaluate(f"CC.biOpen('{k}')"); D.wait_for_timeout(300); D.wait_for_function("!document.querySelector('#v .sk')",timeout=20000); D.wait_for_selector(wait); D.wait_for_timeout(1300)
        for k in ('um','jon','tar','prog','taq','qar','sif','ish','lug'):
            env(k); t=D.inner_text('#v'); D.screenshot(path=f'/tmp/cc/sh/bi{w}{k}.png',full_page=True)
            bad=[z for z in ('undefined','NaN','[object','null') if z in t]; ok(not bad and len(t)>80 and 'ochilmadi' not in t,f'{w} {k}',(bad,t[:300])); ok(D.evaluate("document.documentElement.scrollWidth<=innerWidth"),f'{w} {k} yonga chiqmaydi')
        D.evaluate("ADMX.root('cgeos')"); D.wait_for_selector('#geo canvas',timeout=20000); D.wait_for_timeout(1500); D.screenshot(path=f'/tmp/cc/sh/geo{w}.png',full_page=True); t=D.inner_text('#v'); ok('Toshkent shahri' in t and 'NaN' not in t,f'{w} xarita',t[:300])
        D.click('[data-cx="gom:w"]'); D.wait_for_timeout(2500); D.locator('#geo').screenshot(path=f'/tmp/cc/sh/geow{w}.png')
        D.click('[data-cx="gor:UZ|TK"]'); D.wait_for_selector('#d .dnt'); D.click('#d [data-k=l]'); D.wait_for_timeout(700); ok(D.locator('#d [data-g]').count()==40,f'{w} hudud roʻyxati'); D.click('#d [data-k=m]'); D.wait_for_timeout(700); ok(D.locator('#d [data-g]').count()>40,f'{w} yana'); D.click('#d [data-n]')
        D.click('[data-cx="gog:f"]'); D.wait_for_timeout(900); ok('Ayol' in D.inner_text('#v') and 'NaN' not in D.inner_text('#v'),f'{w} filtr')
        D.click('[data-cx="gog:"]'); D.wait_for_timeout(600)
        # ichiga tushish
        env('um'); D.click('[data-cx="bid:games"]'); D.wait_for_selector('#d .dnt'); D.screenshot(path=f'/tmp/cc/sh/bid{w}.png'); D.click('#d [data-dm=age]'); D.wait_for_timeout(600); ok('25–34' in D.inner_text('#d'),f'{w} yosh boʻlagi'); D.click('#d [data-r]'); D.wait_for_timeout(600); ok(D.locator('#d [data-g]').count()==40,f'{w} yozuvlar'); D.click('#d [data-n] >> nth=-1')
        env('tar','#bit canvas'); 
        D.evaluate("echarts.getInstanceByDom(document.querySelector('#bit'))._zr")
        D.evaluate("(()=>{const c=echarts.getInstanceByDom(document.querySelector('#bit'));c._$handlers.click.forEach(h=>h.h({dataIndex:5,seriesIndex:0}))})()"); D.wait_for_timeout(1800); ok(D.locator('.bcr button').count()==2,f'{w} kun ochildi',D.inner_text('#v')[:200]); D.screenshot(path=f'/tmp/cc/sh/bicr{w}.png'); D.click('.bcr button >> nth=0'); D.wait_for_timeout(1200); ok(D.locator('.bcr').count()==0,f'{w} orqaga')
        for g in ('q','m','w','h'):
            if g=='h': D.click('[data-cx="bir:1"]')
            else: D.click(f'[data-cx="big:{g}"]')
            D.wait_for_timeout(900); ok('chiqmadi' not in D.inner_text('#v'),f'{w} oraliq {g}')
        D.click('[data-cx="bir:30"]'); D.wait_for_timeout(900); D.click('.dt summary'); D.select_option('#bsg','f'); D.click('[data-cx=bif]'); D.wait_for_timeout(1200); ok('ayollar' in D.inner_text('#v'),f'{w} segment'); D.click('[data-cx=bix0]'); D.wait_for_timeout(900)
        if w>500:
            for k in ('xlsx','csv','pdf'):
                with D.expect_download(timeout=20000) as dl: D.click(f'[data-cx="bix:{k}"]')
                dl.value.save_as(f'/tmp/cc/sh/tarix.{k}'); ok(True,'yuklandi '+k)
            D.click('[data-cx=biw]'); D.fill('#bwn','Haftalik qarash'); D.click('#d [data-k]'); D.wait_for_timeout(600); env('ish','#biw0 canvas'); ok('Haftalik qarash' in D.inner_text('#v'),'ish joyi'); D.screenshot(path='/tmp/cc/sh/biish.png',full_page=True)
            env('taq')
            for k in ('jins','yosh','hudud','oʻzim'): D.click(f'[data-cx="biq:{k}"]'); D.wait_for_timeout(1000); ok(D.locator('.tb.cf td').count()>6 and 'NaN' not in D.inner_text('#v'),'taqqoslash '+k)
            D.click('[data-cx=biqa]'); D.wait_for_timeout(800); ok(D.locator('.dt').count()==3,'guruh qoʻshildi'); D.click('[data-cx=biqs]'); D.wait_for_timeout(900)
            env('qar'); D.click('[data-cx=bidr]'); D.wait_for_timeout(1500); D.screenshot(path='/tmp/cc/sh/biqar.png',full_page=True); D.locator('[data-cx$="|qabul"]').first.click(); D.wait_for_timeout(900); D.click('[data-cx="bids:qabul"]'); D.wait_for_timeout(700); ok('egasi' in D.inner_text('#v'),'tavsiya qabul qilindi')
            D.evaluate("CC.act('theme')"); env('um'); D.screenshot(path='/tmp/cc/sh/bilight.png',full_page=True)
    ok(not L,'JS xatosi yoʻq',L[:5])
print('XATO' if er else 'hammasi oʻtdi',er)

# Majburiy anketa: telefon va kompyuter, 5 til, 18 dan kichik, mavjud oʻyinchi, oflayn (8787, anketa yoqilgan)
from playwright.sync_api import sync_playwright
import datetime
er=[]; Y=datetime.date.today().year
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,'' if c else str(x)[:500],flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); L=[]
    for w,h in ((360,640),(412,915),(1280,800)):
        cx=b.new_context(viewport={'width':w,'height':h},is_mobile=w<500,has_touch=w<500,timezone_id='Asia/Tashkent'); D=cx.new_page(); D.on('pageerror',lambda e:L.append(str(e)))
        # eski oʻyinchi: hisobi bor, anketasi yoʻq
        D.goto('http://localhost:8787/'); D.evaluate("()=>{const S=STORE;Object.assign(S.me,{ok:1,nick:'Eski',gender:'m'});S.set.lang='uz';S.save()}"); D.reload(); D.wait_for_selector('#anq select',timeout=30000); ok(True,f'{w}: eski oʻyinchidan soʻraldi')
        ok(D.input_value('#aqc')=='UZ','davlat vaqtdan taxmin qilindi'); ok(D.evaluate("document.querySelector('#aqr').options.length")==15,'14 viloyat')
        D.screenshot(path=f'/tmp/cc/sh/anq{w}.png')
        top=D.evaluate("(()=>{const e=document.elementFromPoint(innerWidth/2,innerHeight/2);return !!e.closest('#anq')})()"); ok(top,'ustida hech narsa yoʻq'); ok(D.evaluate("document.querySelector('#anq').scrollWidth<=innerWidth"),'yonga chiqmaydi')
        D.click('#anq .btn.go'); ok('toʻldiring' in D.inner_text('#aqe'),'boʻsh boʻlsa oʻtmaydi')
        D.select_option('#aqy',str(Y-15)); D.select_option('#aqr','SA'); D.click('#anq .btn.go'); ok('18' in D.inner_text('#aqe'),'18 dan kichik kira olmaydi')
        if w==412:
            for k,t in (('ru','Год рождения'),('en','Year of birth'),('ko','출생 연도'),('de','Geburtsjahr'),('uz','Tugʻilgan yil')): D.click(f'[data-aql={k}]'); D.wait_for_timeout(400); ok(t in D.inner_text('#anq') and D.input_value('#aqr')=='SA','til '+k,D.inner_text('#anq')[:200])
            D.select_option('#aqc','RU'); ok(D.evaluate("document.querySelector('#aqr').options.length")>50,'Rossiya hududlari'); D.select_option('#aqc','UZ'); D.select_option('#aqr','SA')
        D.select_option('#aqy',str(Y-30)); D.click('#anq .btn.go'); D.wait_for_selector('#anq',state='detached',timeout=8000); ok(True,'saqlandi'); D.wait_for_timeout(3200); ok(D.locator('#anq').count()==0,'qayta soʻramadi'); ok(D.evaluate("NET.me.rg")=='SA','serverda saqlandi')
        D.reload(); D.wait_for_timeout(5000); ok(D.locator('#anq').count()==0,'keyingi kirishda soʻralmaydi')
    ok(not L,'JS xatosi yoʻq',L[:4])
print('XATO' if er else 'hammasi oʻtdi',er)

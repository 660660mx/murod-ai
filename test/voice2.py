# Ovoz + aloqa: navbatda mikrofon yopilishi va qoʻngʻiroqqa «alo» bilan javob
import json,base64
from playwright.sync_api import sync_playwright
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
src=open('/home/claude/go108/test/voice.py').read(); A0='/home/claude/vt/a/'; exec(src[src.index('FX='):src.index('with sync_playwright() as p:',src.index('FX='))])
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
def wait(q,js,ms=15000):
    try: q.wait_for_function(js,timeout=ms); return True
    except Exception: return False
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-features=WebRtcHideLocalIpsWithMdns','--autoplay-policy=no-user-gesture-required'])
    A,B=[mk(b,n,a,s) for n,a,s in (('Anvar',105,'m'),('Barno',107,'f'))]; ids=[q.evaluate('NET.me.id') for q in (A,B)]
    for q in (A,B): q.evaluate("STORE.put('eyeok',1)")
    A.evaluate(f"NET.do('add',{{id:'{ids[1]}'}})"); B.wait_for_timeout(500); B.evaluate(f"NET.do('add',{{id:'{ids[0]}'}});APP.dlg()"); A.wait_for_timeout(500); A.evaluate("APP.dlg()")
    B.evaluate(FX); B.evaluate("STORE.put('vcAsk',1);VOICE.fetchLang('uz').then(()=>VOICE.start())"); B.wait_for_function("VOICE.st==='on'",timeout=90000)
    dm=A.evaluate(f"NET.do('dm',{{id:'{ids[1]}'}}).then(r=>r.id)"); A.evaluate(f"SOC.startCall('{dm}',false)"); B.wait_for_selector('.rng'); B.wait_for_timeout(400); r=say(B,'uz',0,'koʻtar'); ok(wait(B,"SOC.inCall",6000),'«koʻtar» qoʻngʻiroqni ochdi',r); print(r); A.evaluate("SOC.endCall()"); B.evaluate("SOC.inCall&&SOC.endCall()"); A.wait_for_timeout(1500)
    A.evaluate(f"SOC.startCall('{dm}',false)"); B.wait_for_selector('.rng'); B.wait_for_timeout(400); r=say(B,'uz',1,'olma'); B.wait_for_timeout(500); ok(B.evaluate("!SOC.inCall&&!document.querySelector('.rng')"),'«olma» qoʻngʻiroqni rad etdi',r); A.evaluate("SOC.inCall&&SOC.endCall()"); A.wait_for_timeout(800)
    rid=A.evaluate("NET.do('mk',{n:2,deal:7,open:1}).then(r=>{TABLE.enter(r.id);return r.id})"); A.wait_for_function("TABLE.V?.id"); B.evaluate(f"TABLE.enter('{rid}')"); A.wait_for_function('TABLE.V.seats.length===2'); A.wait_for_timeout(500); A.evaluate("document.querySelector('[data-l=go]')?.click()"); A.wait_for_function('TABLE.V.rd||TABLE.V.st==="play"'); [q.evaluate("TABLE.D.send({a:'ready'})") for q in (A,B)]
    B.wait_for_selector('#hd'); A.evaluate("TABLE.media('audio')"); B.click('#askc [data-k=a]',timeout=9000); B.wait_for_timeout(1500); res={}
    for i in range(30):
        m=B.evaluate("[TABLE.V.v.turn===TABLE.V.me,TABLE.rtc.hush,!!TABLE.rtc.tgt('audio','x')]"); res[m[0]]=m[1:]
        if len(res)==2: break
        for q in (A,B): q.evaluate("TABLE.mine()&&TABLE.act('draw',{m:1})")
        B.wait_for_timeout(600)
    ok(res.get(True)==[True,False] and res.get(False)==[False,True],'navbatda ovoz ketmaydi, keyin ketadi',res); b.close()

import os,sys,time,json
src=open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'ui25.py')).read(); exec(src[:src.index('# 2.2: yangi bosh')])
# 2.3: robot admin video suhbati, darslar, oʻquv telefoni, eshitish (soxta ovoz), chuqur havola
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader','--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--autoplay-policy=no-user-gesture-required'])
    A=mk(b,'Suhbat26',105,'m'); A.set_viewport_size({'width':360,'height':721}); ev=A.evaluate; W=A.wait_for_timeout; sh=lambda n:A.screenshot(path=O+n+'.png')
    ev("STORE.set.sound=true;APP.go('home')"); W(900); sh('26home'); assert ev("document.querySelector('.g-friends img').src.includes('friends')")
    A.goto(U+'?go=robocall'); A.wait_for_function("window.H23&&H23.bc?.w==='adm'",timeout=20000); print('✓ havola (botdagi tugma) video suhbatni darrov ochadi')
    A.wait_for_function("H23.bc.b?.ofis",timeout=60000); A.wait_for_function("H23.bc.b.xodimlar()>5",timeout=60000); print('✓ 3D idora ochildi, xodimlar:',ev("H23.bc.b.xodimlar()"))
    A.wait_for_function("H23.bc.mic&&!H23.bc.talk",timeout=40000); sh('26idora'); assert ev("EAR23.on"); print('✓ salom berdi va eshityapti, usul:',ev("EAR23.m"))
    # gap boshi va oxirini topish: 0,6 s jim, 1,2 s ovoz, 1,4 s jim
    r=ev("""()=>{const sr=48000,o=[];const f=EAR23.vad(sr,x=>o.push(x.length/16000));const g=(s,a)=>{for(let i=0;i<s*sr/2048;i++){const x=new Float32Array(2048);for(let j=0;j<2048;j++)x[j]=a*Math.sin((i*2048+j)*.03)+(Math.random()-.5)*.004;f(x)}};g(.6,0);g(1.2,.2);g(1.4,0);g(.05,.2);g(1.5,0);g(.8,.15);g(1.3,0);return o}"""); assert len(r)==2 and 1.1<r[0]<2.8,r; w=ev("EAR23.wav(new Float32Array(16000)).size"); assert w==32044; print('✓ gapni jimlikdan ajratadi, shovqinni oʻtkazib yuboradi',[round(x,2) for x in r])
    ev("void H23.hear('oʻz botimni qanday ochaman')"); A.wait_for_function("H23.bc.vt&&H23.bc.ls",timeout=9000); A.wait_for_function("[...document.querySelectorAll('.vm p')].some(e=>/yarating/.test(e.textContent))",timeout=60000); sh('26bot'); A.wait_for_function("[...document.querySelectorAll('.vm p')].some(e=>/Botingiz tayyor/.test(e.textContent))",timeout=60000); print('✓ savoldan keyin oʻz telefonida bot ochib koʻrsatdi')
    ev("void H23.hear('oʻynab koʻrsat')"); A.wait_for_function("document.querySelector('.vfr')&&H23.bc.vt.app==='108'",timeout=30000); W(5000); f=[x for x in A.frames if '/demo' in x.url][0]; f.wait_for_function("window.TABLE&&TABLE.open&&TABLE.V?.v?.phase==='play'",timeout=30000); n0=f.evaluate("TABLE.V.v.hand.length"); W(14000); sh('26oyin'); assert f.evaluate("TABLE.V.v.pile.length")>1 or f.evaluate("TABLE.V.v.hand.length")!=n0; assert ev("NET.me.nick")=='Suhbat26' and f.evaluate("NET.me.nick")=='Robot admin' and ev("STORE.get('token')")!='oquv'; print('✓ oʻquv telefonidagi haqiqiy ilova: oʻz hisobi alohida, sizniki tegilmadi')
    ev("H23.bc.e.querySelector('[data-v=off]').click()"); W(700); assert not ev("!!H23.bc.vt||!!document.querySelector('.vt')")
    for k in ev("DARS23.ids"):   # hamma darsning birinchi qadami xatosiz, tugmalar joyida
        for i in range(len(ev(f"DARS23.D['{k}'].s"))):
            m=ev("""async([k,i])=>{const W=[];const w=console.warn;console.warn=(...a)=>{W.push(a.join(' '))};H23.bc.vt??=VTEL.och(H23.bc.e,{base:NET.base});await H23.bc.vt.qadam(DARS23.D[k].s[i][1].filter(a=>a[0]!=='wait'&&a[0]!=='turn'&&a[0]!=='ekran'));console.warn=w;return W.filter(x=>/vtel/.test(x))}""",[k,i]); assert not m,(k,i,m)
    print('✓ 13 dars, hamma tugmalar topildi'); sh('26dars')
    ev("H23.bc.vt.yop();H23.bc.vt=null"); 
    for i in (1,2,3): ev("void H23.hear('ahmoq')"); W(9000)
    sh('26odob'); assert ev("!!H23.bc"); ev("void H23.hear('ahmoq')"); A.wait_for_function("!H23.bc",timeout=40000); r=ev("NET.post('/api/auth',{token:NET.token})"); assert r.get('err')=='ban',r; print('✓ odob: 3 marta ogohlantirdi, 4-da suhbat yopildi va hisob 24 soat bloklandi')
    print('xato:',[e for e in er if 'GL Driver' not in e and '403' not in e][:6]); assert not [e for e in er if 'GL Driver' not in e and 'Failed to load' not in e and 'WebSocket' not in e]; print('HAMMASI OʻTDI')

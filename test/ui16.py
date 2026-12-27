# 1.5: guruh sozlamalari, oʻchadigan surat, butun ekran kamera, kuzatish, shu stolda yana oʻynash (8787)
import sys,json
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
FAKE="""async n=>{const im=[143,114,105,107,120,131,139,100];RTC.prototype.hasVideo=function(u){return !!this.st.get(u)?.fk};const V=TABLE.V;for(let i=0;i<V.seats.length;i++){}}"""
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-features=WebRtcHideLocalIpsWithMdns'])
    A=mk(b,'Murodjon',105,'m'); B=mk(b,'Lola',107,'f'); sh=lambda q,n:q.screenshot(path=O+n+'.png')
    if 'g' in sys.argv[1:] or len(sys.argv)<2:
        gid=A.evaluate("NET.do('mkchat',{name:'Doʻstlar',k:'group',open:1}).then(r=>r.id)"); B.evaluate(f"NET.do('joinchat',{{id:'{gid}'}})"); A.evaluate(f"SOC.openChat('{gid}','Doʻstlar')"); B.evaluate(f"SOC.openChat('{gid}','Doʻstlar')"); A.wait_for_selector('#cx'); B.wait_for_selector('#cx')
        A.fill('#cx','Bugun 21:00 da turnir!'); A.press('#cx','Enter'); B.wait_for_selector('.mg:has-text("turnir")'); mid=B.evaluate("SOC.cur.list.at(-1).id")
        B.evaluate(f"document.querySelector('.mg[data-m=\"{mid}\"]').click()"); B.wait_for_timeout(300); sh(B,'h_menu'); ok(B.query_selector('[data-rx0]'),'reaksiya qatori'); B.click('[data-rx0="🔥"]'); A.wait_for_selector('.rxr'); ok(True,'reaksiya keldi')
        A.evaluate(f"document.querySelector('.mg[data-m=\"{mid}\"]').click()"); A.click('[data-g=pin]'); B.wait_for_selector('.pinb'); A.evaluate(f"document.querySelector('.mg[data-m=\"{mid}\"]').click()"); A.click('[data-g=edit]'); A.fill('#ed0','Bugun 22:00 da turnir!'); A.click('#dlg [data-y]'); B.wait_for_selector('.mg:has-text("22:00")'); ok(True,'qadash va tahrirlash')
        A.evaluate("GS.sec=10"); A.set_input_files('#cf',O+'g_quick.png'); B.wait_for_selector('[data-secm]',timeout=8000); A.wait_for_timeout(300); sh(A,'h_chat'); B.click('[data-secm]'); B.wait_for_selector('#scv img'); B.wait_for_timeout(1500); sh(B,'h_sec'); ok(int(B.inner_text('#sct'))<10,'sanoq yuryapti'); B.click('#scv button'); B.wait_for_timeout(400); ok(B.query_selector('.sct.op'),'qayta ochilmaydi'); ok('1' in A.inner_text('.sct small'),'egasi koʻradi: ochildi')
        A.evaluate(f"GS.open('{gid}')"); A.wait_for_selector('.gs'); sh(A,'h_set'); A.click('[data-k="-nomed"]'); A.click('[data-p=slow][data-v="30"]'); A.wait_for_timeout(400); A.evaluate("document.querySelector('.bx').scrollTop=700"); A.wait_for_timeout(200); sh(A,'h_set2')
        B.fill('#cx','bir'); B.press('#cx','Enter'); B.wait_for_timeout(500); B.fill('#cx','ikki'); B.press('#cx','Enter'); B.wait_for_timeout(400); ok('soniya' in B.inner_text('#tst'),'sekin rejim',B.inner_text('#tst')); ok(B.input_value('#cx')=='ikki','matn yoʻqolmaydi')
        A.click('[data-a=stat]'); A.wait_for_selector('.bars'); sh(A,'h_stat'); A.click('#dlg [data-x]'); A.wait_for_selector('.gs'); A.click('[data-a=log]'); A.wait_for_selector('.lg0'); sh(A,'h_log'); A.click('#dlg [data-x]'); A.wait_for_selector('.gs'); A.click('[data-a=mem]'); A.wait_for_selector('[data-mm]'); sh(A,'h_mem'); A.click('[data-mm]'); A.wait_for_timeout(300); sh(A,'h_man'); A.click('[data-m="60"]'); A.wait_for_timeout(500); B.fill('#cx','uch'); B.press('#cx','Enter'); B.wait_for_timeout(400); ok('yopilgan' in B.inner_text('#tst'),'jimlatish',B.inner_text('#tst')); A.evaluate("APP.dlg()")
    if 't' in sys.argv[1:] or len(sys.argv)<2:
        # 1x1 haqiqiy video, tugagach shu stolda yana
        rid=A.evaluate("NET.do('mk',{n:2,deal:5,packs:1,mode:'single',stake:0,open:1}).then(r=>r.id||JSON.stringify(r))"); print(rid)
        A.evaluate(f"TABLE.enter('{rid}')"); A.wait_for_function("TABLE.V?.st==='lobby'"); B.evaluate(f"TABLE.enter('{rid}')"); B.wait_for_function("TABLE.V?.seats.length===2"); A.evaluate("TABLE.D.send({a:'start'})"); B.wait_for_timeout(500); B.evaluate("TABLE.D.send({a:'ready'})"); A.wait_for_selector('#hd'); B.wait_for_selector('#hd')
        A.click('[data-t=cam]'); B.wait_for_selector('#askc'); B.click('#askc [data-k=v]')
        for q in (A,B): q.wait_for_function("[...document.querySelectorAll('#vbg video')].some(v=>v.videoWidth>0)",timeout=25000)
        A.wait_for_timeout(500); sh(A,'v1'); r=A.evaluate("(()=>{const a=document.querySelector('#vbg>div').getBoundingClientRect(),g=document.querySelector('#game').getBoundingClientRect();return [a.width/g.width,a.height/g.height]})()"); ok(min(r)>.99,'video butun ekranda',r)
        t=time.time()
        while time.time()-t<200 and A.evaluate("TABLE.V?.st")!='done': bot(A); bot(B); A.wait_for_timeout(120)
        A.wait_for_selector('[data-a=more]',timeout=5000); sh(A,'v_end'); st0=A.evaluate("TABLE.rtc.st.size"); A.click('[data-a=more]'); B.wait_for_timeout(600); A.wait_for_timeout(700); sh(A,'v_more'); ok(A.query_selector('#mts'),'kutish koʻrinadi'); B.wait_for_timeout(900); sh(B,'v_moreB'); B.click('[data-a=more]'); A.wait_for_function("TABLE.V.st==='play'&&TABLE.V.v.phase==='play'",timeout=6000); A.wait_for_timeout(500); ok(A.evaluate("[...document.querySelectorAll('#vbg video')].some(v=>v.videoWidth>0&&!v.paused)") and A.evaluate("document.querySelector('#dlg').hidden"),'yana oʻyin, video uzilmadi'); sh(A,'v_again')
        for q in (A,B): q.evaluate("TABLE.D.quit();APP.home()")
    if 'm' in sys.argv[1:] or len(sys.argv)<2:
        # 2,3,4,6,8 suhbatdosh: joylashuv
        for n in (2,3,4,6,8):
            A.evaluate("""async n=>{Object.assign(STORE.last,{on:0});TABLE.start({n:n+1,deal:5,packs:2,stake:0,mode:'108',level:'auto'});await new Promise(r=>setTimeout(r,300));
             const av=[143,114,107,120,131,139,100,118],R=RTC.prototype;window.FK=new Map();const V=TABLE.V;for(let i=1;i<=n;i++){const u='f'+i;V.seats[i].uid=u;V.seats[i].bot=0;V.seats[i].cl=1;V.seats[i].on=1;const im=new Image();im.src='img/av/'+av[i-1]+'.webp';await im.decode().catch(()=>{im.x=1});const c=document.createElement('canvas');c.width=480;c.height=640;const g=c.getContext('2d');const dr=()=>{g.fillStyle='hsl('+i*45+' 40% 45%)';g.fillRect(0,0,480,640);if(im.naturalWidth){const s=640/im.naturalHeight;g.drawImage(im,(480-im.naturalWidth*s)/2,0,im.naturalWidth*s,640)}};dr();setInterval(dr,200);FK.set(u,c.captureStream(5));}
             R.hasVideo=function(u){return FK.has(u)};R.local=()=>null;R.levels=async()=>({});}""",n)
            A.evaluate("async()=>{const D=TABLE.D;D.on=true;D.send=D.quiet=()=>{};await TABLE.joined(false);for(const[k,v]of FK)TABLE.rtc.st.set(k,v);TABLE.faces()}"); A.wait_for_timeout(2600); sh(A,f'v_n{n}'); print(n,A.evaluate("[...document.querySelectorAll('#vbg video')].map(v=>[v.readyState,v.paused,v.videoWidth,v.srcObject?.active].join())")); A.evaluate("TABLE.D.quit();document.querySelector('#game').hidden=true;APP.dlg()")
    if 'k' in sys.argv[1:] or len(sys.argv)<2:
        # yutqazgan odam kuzatadi, maslahat va raqib kartasi oʻchadi
        A.evaluate("Object.assign(STORE.last,{on:0});TABLE.start({n:4,deal:5,packs:1,stake:0,mode:'108',level:'auto'})"); A.wait_for_timeout(500); A.evaluate("(()=>{const g=TABLE.D.g;g.score[0]=107})()"); t=time.time()
        while time.time()-t<150 and not A.evaluate("document.querySelector('#dlg [data-a=watch]')&&1"):
            A.evaluate("(()=>{const v=TABLE.V.v,D=TABLE.D;if(v.phase==='play'&&v.turn===0&&v.hand.length<12)D.act('draw');if(v.phase==='play'&&v.turn===0)D.act('pass');const n=document.querySelector('#dlg [data-a=next]');if(n)n.click()})()"); A.wait_for_timeout(120)
        sh(A,'k_out'); ok(A.query_selector('#dlg [data-a=watch]'),'chiqqan odamga kuzatish'); A.click('#dlg [data-a=watch]'); A.wait_for_timeout(1500); sh(A,'k_look'); ok(A.is_visible('#lk') and not A.is_visible('#ac'),'kuzatuv paneli'); ok(A.evaluate("H14.local(TABLE.D.g,{})===undefined"),'karta koʻrsatilmaydi'); A.click('#lkf'); A.wait_for_function("TABLE.V.st==='done'",timeout=60000); ok(True,'tez tugatish')
    b.close()
print('XATO',er)

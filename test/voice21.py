# 2.1: soʻzlarni oʻrgatish, raqamlar, aytib yozish (8787). Ovozlar: /tmp/vl (edge-tts)
import json,base64,subprocess
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
src=open('/home/claude/go108/test/voice.py').read(); exec(src[src.index('FX='):src.index('\n',src.index('FX='))])
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
def wav(n):
    return base64.b64encode(subprocess.check_output(['ffmpeg','-v','error','-i',f'/tmp/vl/{n}.mp3','-af','apad=pad_dur=0.1','-ar','16000','-ac','1','-f','wav','-'])).decode()
say=lambda q,n:q.evaluate("s=>SAY(s)",wav(n))
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--autoplay-policy=no-user-gesture-required','--use-fake-ui-for-media-stream','--use-fake-device-for-media-stream'])
    A=mk(b,'Anvar',105,'m'); sh=lambda n:A.screenshot(path=O+n+'.png'); A.on('pageerror',lambda m:print('  JS',str(m)[:300]))
    A.evaluate("APP.dlg();STORE.put('eyeok',1);STORE.put('vcAsk',1);VOICE.cfg.own=0"); A.evaluate(FX); A.evaluate("VOICE.fetchLang('uz').then(()=>VOICE.start())"); A.wait_for_function("VOICE.st==='on'",timeout=120000)
    V='ahm'   # turkcha talaffuz bilan oʻzbekcha soʻzlar: ogʻir talaffuzli odam oʻrnida
    def cards():
        A.evaluate("APP.dlg();if(!TABLE.open){Object.assign(STORE.last,{on:0});TABLE.start({n:2,deal:5,packs:1,stake:0,mode:'single',level:'pct',pct:50})}"); A.wait_for_function("TABLE.D?.g?.phase==='play'"); n=g=0; w=[]
        for r in range(9):
            A.evaluate("()=>{const g=TABLE.D.g;g.turn=0;g.dir=1;g.pend=null;g.cover=false;TABLE.D.act('_');window.RC=null;window.OP||=TABLE.play;TABLE.play=(c,s)=>{RC=[E108.rankOf(c),E108.suitOf(c)]}}")
            A.evaluate("r=>{const g=TABLE.D.g;g.p[0].hand=[0,1,2,3].flatMap(s=>[...Array(36).keys()].filter(c=>E108.rankOf(c)===r&&E108.suitOf(c)===s)).concat([...Array(36).keys()].filter(c=>E108.rankOf(c)===(r+1)%9).slice(0,1));g.mv++;TABLE.D.act('_')}",r); A.wait_for_timeout(250)
            for f in sorted(os.listdir('/tmp/vl')):
                m=re.match(rf'{V}_r{r}s(\d)_te0',f)
                if not m: continue
                n+=1; z=say(A,f[:-4]); A.wait_for_timeout(120); c=A.evaluate("VOICE.last?.c"); t=c and c.get('a')=='card' and c.get('r')==r and (c.get('s') or [None])[0]==int(m[1]); g+=bool(t); w.append(f'{r}{m[1]}→{c and [c.get("a"),c.get("r"),c.get("s"),c.get("own")]}') if not t else 0; A.evaluate("APP.dlg()")
        A.evaluate("TABLE.play=OP"); return g,n,w
    import os,re
    a=cards(); print('oʻrgatishdan oldin',a[0],'/',a[1],a[2][:6]); A.evaluate("TABLE.D.stop?.();TABLE.leave?.()"); A.evaluate("()=>{APP.dlg()}")
    A.evaluate("VOICE.LR.uz={}"); A.evaluate("void VOICE.lrPage()"); A.wait_for_timeout(300); sh('lr1'); A.click('[data-lr=all]'); A.wait_for_timeout(500); sh('lr2')
    for k in [f'r{i}' for i in range(9)]+[f's{i}' for i in range(4)]+['draw','pass','one','yes','no','tip']:
        for i in (0,1): say(A,f'{V}_{k}_tr{i}'); A.wait_for_timeout(120)
    A.wait_for_timeout(600); n=A.evaluate("Object.keys(VOICE.LR.uz).length"); ok(n==19,'19 soʻz oʻrgatildi',[n,A.evaluate("Object.fromEntries(Object.entries(VOICE.LR.uz).map(([k,a])=>[k,a.length]))")]); sh('lr3'); A.evaluate("APP.dlg()")
    b2=cards(); print('oʻrgatgandan keyin',b2[0],'/',b2[1],b2[2][:8]); ok(b2[0]>=a[0] and b2[0]>=b2[1]*.8,'oʻrgatgandan keyin yaxshiroq',[a[0],b2[0],b2[1]])
    A.evaluate("TABLE.D.stop?.();APP.dlg();TABLE.back();"); A.wait_for_timeout(400); A.evaluate("document.querySelector('#dlg .btn.go')?.click()"); A.wait_for_timeout(400); A.evaluate("APP.dlg();APP.go('home')"); A.wait_for_timeout(700)
    # raqamlar
    A.evaluate("VOICE.run({a:'nums'})"); A.wait_for_timeout(300); sh('lr4'); k=A.evaluate("VOICE.NM.findIndex(e=>e.matches('[data-go=friends]'))+1"); print('raqam',k,A.evaluate("VOICE.mode()")); r=A.evaluate("k=>VOICE.run({a:'num',n:k})",k); A.wait_for_timeout(600); ok(A.evaluate("APP.page")=='friends','raqam aytilsa tugma bosildi',[r,A.evaluate("APP.page")]); ok(not A.evaluate("document.querySelector('#nmb')"),'raqamlar yopildi')
    # ovoz bilan raqam
    A.evaluate("APP.go('home')"); A.wait_for_timeout(500); A.evaluate("VOICE.run({a:'nums'})"); A.wait_for_timeout(300); A.evaluate("window.NN=VOICE.NM[5]"); say(A,'sar_r0_te0'); A.wait_for_timeout(400); print('olti →',A.evaluate("VOICE.last?.c?.n"),A.evaluate("APP.page")); ok(A.evaluate("VOICE.last?.c?.a")=='num' and A.evaluate("VOICE.last?.c?.n")==6,'«olti» deyilsa 6-tugma')
    # aytib yozish
    A.evaluate("APP.dlg();APP.go('home');APP.dlg('<h2>x</h2><textarea id=tt></textarea>')"); A.wait_for_timeout(300); ok(A.evaluate("VOICE.run({a:'dict'})")=='said','yozish ochildi'); say(A,'sar_x0_te0'); A.wait_for_timeout(2500); x=A.evaluate("document.querySelector('#tt').value"); print('yozildi:',x); ok('havo' in x.lower(),'aytilgan gap yozildi',x)
    s=A.evaluate("(()=>{const e=document.querySelector('#view');APP.dlg();APP.go('ach');return 1})()"); A.wait_for_timeout(700); A.evaluate("VOICE.run({a:'flow'})"); A.wait_for_timeout(1500); y=A.evaluate("document.querySelector('#view').scrollTop"); A.evaluate("VOICE.run({a:'hold'})"); y1=A.evaluate("document.querySelector('#view').scrollTop"); A.wait_for_timeout(400); ok(y>30 and abs(A.evaluate("document.querySelector('#view').scrollTop")-y1)<4,'sekin siljidi va toʻxtadi',[y,y1])
    print('XATO:',er)

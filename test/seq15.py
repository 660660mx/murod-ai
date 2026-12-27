# ketma-ket kartalarni ovoz bilan yurish (8787), haqiqiy model va sintez ovoz
import json,base64,sys
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
FX=open('/home/claude/go108/test/voice.py').read().split('FX="""')[1].split('"""')[0]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--autoplay-policy=no-user-gesture-required','--use-fake-ui-for-media-stream','--use-fake-device-for-media-stream']); A=mk(b,'Murodjon',105,'m'); A.evaluate(FX); A.evaluate("STORE.put('vcAsk',1)")
    A.evaluate("Object.assign(STORE.last,{on:0,n:2,team:0,deal:5,packs:1,stake:0,mode:'single',level:'pct',pct:30});STORE.save();APP.go('create',true)"); A.wait_for_timeout(300); A.evaluate("document.querySelector('#start').click()"); A.wait_for_function("TABLE.D?.g?.phase==='play'")
    N=A.evaluate("[...Array(36).keys()].map(c=>CARDS.RN[E108.rankOf(c)]+'♠♥♣♦'[E108.suitOf(c)])"); I=lambda n:N.index(n)
    def setH(h,top,opp=('J♥','9♥','10♥','A♦')): A.evaluate(f"(()=>{{const g=TABLE.D.g;g.p[1].hand={json.dumps([I(x) for x in opp])};g.p[0].hand={json.dumps([I(x) for x in h])};g.turn=0;g.pile=[{I(top)}];g.wild=null;g.pend=null;g.cover=false;g.drew=false;g.pre=null;g.said=null;g.unsaid=null;window.PL=[];if(!g._p){{g._p=1;const o=g.act.bind(g);g.act=(i,a,c,s)=>{{if(i===0)PL.push([a,c,s,g.wild]);return o(i,a,c,s)}}}};TABLE.D.go()}})()"); A.wait_for_timeout(700)
    def say(f): r=A.evaluate("s=>SAY(s)",base64.b64encode(open(f'/home/claude/vt/a/q_{f}.wav','rb').read()).decode()); A.wait_for_timeout(2600); return r
    names=lambda:[(x[0],N[x[1]%36] if x[1] is not None else None,x[2]) for x in A.evaluate('PL')]
    for l in ('uz','ru','en'):
        A.evaluate(f"VOICE.stop();VOICE.cfg.l='{l}';VOICE.cfg.sel=1;VOICE.fetchLang('{l}').then(()=>VOICE.start())"); A.wait_for_function("VOICE.st==='on'",timeout=120000); A.wait_for_timeout(600)
        for f in (['uz0','uzm0'] if l=='uz' else [l+'0']):
            setH(['8♠','8♣','Q♥','7♥','K♥'],'9♠'); r=say(f); q=names(); ok([x[1] for x in q[:3]]==['8♠','8♣','Q♥'] and q[2][2]==0,f'{f}: 8♠ 8♣ Q→♠',(r,q))
        if l=='uz':
            A.screenshot(path=O+'h_seq.png'); setH(['8♦','9♦','7♥','K♥'],'10♦'); r=say('uz1'); q=names(); ok([x[1] for x in q[:2]]==['8♦','9♦'],'8♦ 9♦',(r,q))
            setH(['7♣','9♦','K♥'],'9♣'); r=say('uz2'); q=names(); ok([x[1] for x in q]==['7♣'],'bitta karta avvalgidek',(r,q))
            setH(['Q♦','9♦','K♥'],'9♦'); r=say('uz3'); q=names(); ok(q and q[0][1]=='Q♦' and q[0][2]==2,'dama → chir',(r,q))
            setH(['8♥','9♦','K♥','7♥'],'10♦'); h0=4; r=say('uz1'); q=names(); ok(q==[],'qoʻlda yoʻq karta aytilsa toʻxtaydi, jarima yoʻq'); print('   ',r,q)
            setH(['8♦','9♦','7♥','K♥'],'10♠'); r=say('uz1'); print('    xato yurish:',names(),A.evaluate("TABLE.D.g.p[0].hand.length")); ok(A.evaluate("TABLE.D.g.p[0].hand.length")==6,'xato karta: qoidadagi +2 jarima')
    b.close()
print('XATO',er)

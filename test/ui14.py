# 1.4: skrinshotlar va asosiy yangi oqimlar
import sys
from playwright.sync_api import sync_playwright
O='/home/claude/go108/test/shots/'; er=[]
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
TAP="(()=>{const R=self.RTC;self.RTC=class extends R{constructor(...a){super(...a);self.R0=this}}})()"
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s+' '+str(x))
def wait(q,js,ms=15000):
    try: q.wait_for_function(js,timeout=ms); return True
    except Exception: return False
import json,urllib.request
def adm(m,**o):
    r=urllib.request.Request(U+'api/admin' if U.endswith('/') else U+'/api/admin',data=json.dumps({'m':m,**o}).encode(),headers={'content-type':'application/json','authorization':'Bearer '+TOK}); return json.loads(urllib.request.urlopen(r).read())
TOK=''; TOK=adm('login',login='egasi',**{'pass':'sinov-parol-108'})['token']
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-features=WebRtcHideLocalIpsWithMdns','--autoplay-policy=no-user-gesture-required'])
    P=[mk(b,n,a,s) for n,a,s in (('Murodjon',105,'m'),('Lola',107,'f'),('Vali',106,'m'))]; A,B,C_=P; sh=lambda q,n:q.screenshot(path=O+n+'.png')
    for q in P: q.evaluate(TAP); q.evaluate("S0=localStorage;STORE.put('eyeok',1)")
    ids=[q.evaluate('NET.me.id') for q in P]
    for i in ids: adm('money',id=i,bit=100000,star=500)
    A.wait_for_timeout(400); sh(A,'e_home'); A.evaluate("APP.go('champs')"); A.wait_for_timeout(700); sh(A,'e_champs'); A.click('[data-do=cjoin]'); A.wait_for_timeout(600); ok(A.evaluate("!!document.querySelector('[data-do=cleave]')"),'chempionatga yozildi'); sh(A,'e_champs2')
    A.evaluate("APP.go('mis')"); A.wait_for_timeout(500); sh(A,'e_mis'); A.click('.mps [data-v="6"]'); A.wait_for_timeout(400); sh(A,'e_mis2')
    A.evaluate("APP.go('mktour')"); A.wait_for_timeout(400); A.click('[data-do=tcu][data-v=s]'); A.wait_for_timeout(300); A.click('[data-do=tgi][data-v="50"]'); A.wait_for_timeout(300); A.evaluate("document.querySelector('#tgx').scrollIntoView({block:'center'})"); sh(A,'e_mkstar')
    A.evaluate("APP.go('sponsors')"); A.wait_for_timeout(500); A.evaluate("document.querySelector('[data-do=swap]').scrollIntoView({block:'center'})"); A.click('[data-do=swap]'); A.click('[data-n="10"]'); A.wait_for_timeout(200); sh(A,'e_swap'); b0=A.evaluate('NET.me.bit'); A.click('#dlg [data-ok]'); ok(wait(A,f'NET.me.bit==={b0+10000}'),'yulduz almashdi')
    A.evaluate("APP.go('gifts')"); A.wait_for_timeout(600); sh(A,'e_gifts'); A.evaluate("APP.go('settings')"); A.wait_for_timeout(300); sh(A,'e_set')
    A.evaluate("APP.go('sup')"); A.wait_for_timeout(500); A.fill('#spx','Menda savol bor'); A.click('[data-do=sps]'); A.wait_for_timeout(500); adm('supsay',id=ids[0],x='Salom, eshitaman'); A.wait_for_timeout(700); sh(A,'e_sup'); ok('eshitaman' in A.inner_text('#cl'),'admin javobi keldi')
    # soʻrov
    B.evaluate(f"NET.do('add',{{id:'{ids[0]}'}})"); ok(wait(A,"document.querySelector('.rqd')"),'doʻstlik soʻrovi oynasi'); sh(A,'e_req'); A.click('#dlg [data-a=y]'); A.wait_for_timeout(500)
    C_.evaluate(f"NET.do('add',{{id:'{ids[0]}'}})"); wait(A,"document.querySelector('.rqd')"); A.click('#dlg [data-a=n]'); A.wait_for_timeout(500); ok(A.evaluate("NET.do('friends').then(r=>r.list.length===1&&!r.req.length)"),'qabul va rad ishladi')
    # guruh
    A.evaluate(f"NET.do('mkchat',{{k:'group',name:'Navroʻz jamoasi',open:1}}).then(async r=>{{window.gid=r.id;await NET.do('setchat',{{id:r.id,un:'navroz_uz'}});await NET.do('addmem',{{id:r.id,ids:['{ids[1]}']}})}})"); A.wait_for_function('window.gid'); A.wait_for_timeout(600); gid=A.evaluate('gid')
    C_.evaluate("NET.do('joinchat',{code:'@navroz_uz'})"); C_.wait_for_timeout(300)
    for q,x in ((A,'Assalomu alaykum'),(B,'Va alaykum assalom! Bugun oʻynaymizmi?'),(B,'Men tayyorman'),(C_,'Men ham bor'),(A,'Zoʻr, boshladik')): q.evaluate(f"NET.do('say',{{id:gid0='{gid}',x:{json.dumps(x)}}})"); q.wait_for_timeout(250)
    A.evaluate(f"SOC.openChat('{gid}','Navroʻz jamoasi')"); A.wait_for_timeout(900); sh(A,'e_grp'); A.click('.cht'); A.wait_for_timeout(600); sh(A,'e_mem'); A.click('[data-ed]'); A.wait_for_timeout(300); sh(A,'e_edit'); A.click('#dlg [data-x]')
    A.click('.mnm'); ok(wait(A,"document.querySelector('#dlg .pf')"),'yozgan odam profili ochildi'); A.wait_for_timeout(300); sh(A,'e_prof'); A.click('#dlg [data-a=x]')
    # admin kuzatuvi
    adm('watch',id=gid); ok(wait(A,"document.querySelector('.modx')"),'qizil chet yondi'); sh(A,'e_watch'); adm('watchoff',id=gid); ok(wait(A,"!document.querySelector('.modx')"),'chiqqach oʻchdi')
    # qoʻngʻiroq, kichik oyna
    A.evaluate(f"SOC.startCall('{gid}',true)"); wait(B,"document.querySelector('.rng')"); B.click('#dlg [data-a=y]'); wait(C_,"document.querySelector('.rng')"); C_.click('#dlg [data-a=y]')
    ok(wait(A,"self.R0&&R0.p.size===2&&[...R0.p.values()].every(x=>x.pc.connectionState==='connected')",20000),'3 kishilik qoʻngʻiroq'); A.wait_for_timeout(1500); sh(A,'e_call'); ok(':' in A.inner_text('#cto'),'1 soatlik hisob',A.inner_text('#cto'))
    A.click('#call [data-k=mic]'); A.wait_for_timeout(400); ok(A.evaluate("!R0.tr.audio&&!!document.querySelector('#call [data-k=mic].off')"),'mikrofon oʻchdi, chiziq chiqdi'); A.click('#call [data-k=mic]'); A.wait_for_timeout(500)
    A.click('#call [data-k=min]'); A.wait_for_timeout(500); r0=A.evaluate("(()=>{const r=document.querySelector('#call').getBoundingClientRect();return [r.x,r.y,r.width,r.height,document.querySelectorAll('#call .cb').length]})()"); ok(r0[2]<=100 and r0[4]==0,'kichik oyna, tugmasiz',r0)
    A.mouse.move(r0[0]+30,r0[1]+40); A.mouse.down(); A.mouse.move(120,500,steps=6); A.mouse.up(); A.wait_for_timeout(200); r1=A.evaluate("(()=>{const r=document.querySelector('#call').getBoundingClientRect();return [r.x,r.y,r.width]})()"); ok(abs(r1[1]-460)<20 and r1[0]<140,'surildi',r1)
    A.mouse.move(r1[0]+r1[2]-6,r1[1]+r1[2]*1.25-6); A.mouse.down(); A.mouse.move(r1[0]+62,r1[1]+80,steps=5); A.mouse.up(); w=A.evaluate("document.querySelector('#call').offsetWidth"); ok(w<76,'yanada kichraydi',w); sh(A,'e_min'); A.mouse.click(r1[0]+20,r1[1]+25); A.wait_for_timeout(300); ok(A.evaluate("!document.querySelector('#call').classList.contains('min')"),'bosilsa toʻliq ochildi')
    adm('ccut',id=gid,uid=ids[2]); ok(wait(C_,"!document.querySelector('#call')"),'admin uzdi')
    for q in (A,B): q.evaluate("SOC.endCall()")
    C_.evaluate("APP.dlg()")
    # stol: maslahat, strelka, gapirish
    adm('vip',id=ids[0],days=30); A.evaluate("NET.do('hlp',{days:30})"); A.wait_for_timeout(300)
    A.evaluate("NET.do('mk',{n:3,deal:7,open:0}).then(r=>{window.rid=r.id;TABLE.enter(r.id)})"); A.wait_for_function("window.rid&&TABLE.V?.id"); 
    for q in (B,C_): q.evaluate(f"TABLE.enter('{A.evaluate('rid')}')")
    A.wait_for_function("TABLE.V.seats.length===3"); A.evaluate("TABLE.D.send({a:'start'})"); wait(A,'TABLE.V.rd'); [q.evaluate("TABLE.D.send({a:'ready'})") for q in P]; [q.wait_for_selector('#hd') for q in P]; A.wait_for_timeout(900); sh(A,'e_table'); sh(B,'e_tableB'); ok(B.evaluate("!!document.querySelector('.pe')"),'👁 belgisi raqiblarga koʻrindi'); ok(A.evaluate("document.querySelectorAll('.pkc .mc').length>=14"),'raqib kartalari koʻrindi')
    A.click('#mTip'); A.wait_for_timeout(300)
    for _ in range(40):
        if A.evaluate("TABLE.V.v.turn===TABLE.V.me"): break
        for q in (B,C_): bot(q)
        A.wait_for_timeout(300)
    ok(wait(A,"document.querySelector('#hp [data-do]')",9000),'maslahat chiqdi'); sh(A,'e_tip'); n=A.evaluate("TABLE.V.v.hand.length+'|'+TABLE.V.v.pile.at(-1)"); A.click('#hp [data-do]'); A.wait_for_timeout(700); ok(A.evaluate("TABLE.V.v.hand.length+'|'+TABLE.V.v.pile.at(-1)")!=n,'maslahatdagi yurish bajarildi'); A.click('#hp [data-x]') if A.query_selector('#hp [data-x]') else 0
    bx=A.evaluate("(()=>{const r=document.querySelector('#p1 .av').getBoundingClientRect();return [r.x+r.width/2,r.y+r.height/2]})()"); A.mouse.move(*bx); A.mouse.down(); wait(B,"document.querySelector('#askc')",6000); B.click('#askc [data-k=a]'); wait(C_,"document.querySelector('#askc')",3000); C_.click('#askc [data-k=a]')
    ok(wait(A,"self.R0?.p.size===2&&[...R0.p.values()].every(x=>x.pc.connectionState==='connected')",15000),'stolda ulandi'); A.wait_for_timeout(1500)
    LV="(async()=>{const l=await R0.levels();return l[NET0]||0})()".replace('NET0',"'"+ids[0]+"'")
    lb=max(B.evaluate(LV) or (B.wait_for_timeout(250) or 0) for _ in range(12)); lc=max(C_.evaluate(LV) or (C_.wait_for_timeout(120) or 0) for _ in range(12)); ok(lb>.01 and lc<.005,'faqat bosib turilgan odam eshitdi',(lb,lc)); ok(C_.evaluate("!!document.querySelector('#wv path')"),'tebranuvchi chiziq hammaga koʻrindi'); sh(C_,'e_wave'); A.mouse.up(); A.wait_for_timeout(1500)
    adm('look',id=A.evaluate('rid')); ok(wait(A,"document.querySelector('.modx')"),'stol kuzatilganda qizil chet'); sh(A,'e_modt')
    for q in P: ok(q.evaluate("document.documentElement.scrollWidth")<=413,'keng emas')
    e2=[e for e in er if 'ERR_' not in e]; print('XATO',e2); b.close(); sys.exit(1 if e2 else 0)

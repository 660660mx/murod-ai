# 1.4 admin: yangi panel, jonli stol va qoʻngʻiroq kuzatuvi, arxiv (8787 dagi serverda)
import json
from playwright.sync_api import sync_playwright
O='/home/claude/go108/test/shots/'; er=[]
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0])
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s+' '+str(x))
def wait(q,js,ms=15000):
    try: q.wait_for_function(js,timeout=ms); return True
    except Exception: return False
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-features=WebRtcHideLocalIpsWithMdns','--autoplay-policy=no-user-gesture-required'])
    A,B=[mk(b,n,a,s) for n,a,s in (('Anvar',105,'m'),('Barno',107,'f'))]; ids=[q.evaluate('NET.me.id') for q in (A,B)]
    for q in (A,B): q.evaluate("STORE.put('eyeok',1)")
    A.evaluate(f"NET.do('add',{{id:'{ids[1]}'}})"); B.wait_for_timeout(500); B.evaluate(f"NET.do('add',{{id:'{ids[0]}'}});APP.dlg()"); A.wait_for_timeout(500)
    A.evaluate("NET.do('supsay',{k:'taklif',x:'Yangi fon qoʻshing'})"); 
    ctx=b.new_context(viewport={'width':412,'height':869},device_scale_factor=1.3,is_mobile=True,has_touch=True,permissions=['camera','microphone'],accept_downloads=True); D=ctx.new_page(); D.on('pageerror',lambda e:er.append('admin '+str(e))); D.on('console',lambda m:er.append('admin '+m.text[:150]) if m.type=='error' else None); sh=lambda n:D.screenshot(path=O+n+'.png')
    D.goto('http://localhost:8787/admin/'); D.fill('#p','sinov-parol-108'); D.click('.b.p'); D.wait_for_selector('.g .k'); D.wait_for_timeout(400); sh('q_home')
    D.click('#n [data-t=msgs]'); D.click('[data-sp]'); D.fill('#spx','Rahmat, qoʻshamiz'); D.click('#spf .b'); D.wait_for_timeout(600); ok('qoʻshamiz' in D.inner_text('#spl'),'murojaatga javob'); sh('q_sup')
    # stol
    rid=A.evaluate("NET.do('mk',{n:2,deal:5,open:1}).then(r=>{TABLE.enter(r.id);return r.id})"); A.wait_for_function("TABLE.V?.id"); B.evaluate(f"TABLE.enter('{rid}')"); A.wait_for_function("TABLE.V.seats.length===2")
    if A.evaluate("TABLE.V.st")!='play':
        wait(A,"!!TABLE.V.rd",4000) or A.evaluate("document.querySelector('[data-l=go]')?.click()"); A.wait_for_function('TABLE.V.rd||TABLE.V.st==="play"'); [q.evaluate("TABLE.D.send({a:'ready'})") for q in (A,B)]
    B.wait_for_selector('#hd'); B.evaluate("TABLE.D.send({a:'chat',x:'salom'})"); A.evaluate("TABLE.media('video')"); B.wait_for_selector('#askc',timeout=8000); B.click('#askc [data-k=a]'); A.wait_for_timeout(1500)
    D.click('#n [data-t=live]'); D.wait_for_timeout(700); sh('q_on'); D.click('[data-sg="sub:rooms"]'); D.wait_for_selector('.u [data-wt]'); D.wait_for_timeout(300); sh('q_rooms'); D.click('.u .b[data-wt]'); D.wait_for_selector('[data-jn]'); sh('q_look'); ok(wait(A,"document.querySelector('.modx')"),'stolda qizil chet')
    D.click('[data-jn]'); ok(wait(D,f"[...document.querySelectorAll('.tv')].filter(x=>!/ulanmoqda/.test(x.innerText)).length===2",25000),'admin stol ovoziga ulandi',D.inner_text('#wtop')); ok(wait(D,"[...document.querySelectorAll('.tv:not(.nv) video')].some(v=>v.videoWidth>0)",12000),'admin videoni koʻradi'); D.wait_for_timeout(500); sh('q_join'); A.screenshot(path=O+'q_joinA.png')
    D.click('[data-jm=audio]'); D.wait_for_timeout(1500); ok(D.evaluate("document.querySelector('[data-jm=audio]').className.includes('p')"),'admin mikrofoni'); D.click('[data-jx]'); D.wait_for_timeout(500)
    # oʻyin tugashi: bittasi chiqadi → arxiv
    for i in range(6):
        for q in (A,B): q.evaluate("TABLE.mine()&&TABLE.act('draw',{m:1})"); q.wait_for_timeout(450)
    D.click('#bk'); D.wait_for_timeout(300); B.evaluate("TABLE.D.quit()"); A.wait_for_timeout(2500); A.evaluate("TABLE.D.stop()"); [q.reload() for q in (A,B)]; [q.wait_for_function('NET.ok') for q in (A,B)]
    # qoʻngʻiroq
    dm=A.evaluate(f"NET.do('dm',{{id:'{ids[1]}'}}).then(r=>r.id)"); A.evaluate(f"NET.do('say',{{id:'{dm}',x:'Qalaysan?'}})"); A.evaluate(f"SOC.startCall('{dm}',true)"); B.wait_for_selector('.rng',timeout=9000); B.click('#dlg [data-a=y]'); A.wait_for_timeout(2500)
    D.click('#n [data-t=live]'); D.click('[data-sg="sub:calls"]'); D.wait_for_selector('[data-wc]'); D.wait_for_timeout(300); sh('q_calls'); D.click('.b[data-wc]'); D.wait_for_selector('[data-jn]'); D.click('[data-jn]'); ok(wait(D,"[...document.querySelectorAll('.tv')].filter(x=>!/ulanmoqda/.test(x.innerText)).length===2",25000),'admin qoʻngʻiroqqa ulandi',D.inner_text('#wtop')); D.wait_for_timeout(800); sh('q_call'); ok(wait(A,"/Admin/.test(document.querySelector('#call').innerText)"),'qoʻngʻiroqda Administrator oynasi',A.inner_text('#call')); A.screenshot(path=O+'q_callA.png')
    D.click('#wbd .b.d[data-cc]:not([data-uid])'); D.click('#d [data-y]'); ok(wait(A,"!SOC.inCall"),'admin qoʻngʻiroqni uzdi'); D.wait_for_timeout(500); D.click('#bk'); D.wait_for_timeout(300)
    # oʻyinchi, arxiv
    D.click('#n [data-t=users]'); D.wait_for_selector('[data-u]'); D.wait_for_timeout(300); sh('q_users'); D.click(f'[data-u="{ids[0]}"]'); D.wait_for_selector('.tb'); D.wait_for_timeout(300); sh('q_user')
    for k in ('games','chat','money','lim'): D.click(f'[data-sg="ut:{k}"]'); D.wait_for_timeout(500); sh('q_u_'+k); w=D.evaluate("document.documentElement.scrollWidth"); w>413 and er.append(f'{k} keng {w}')
    D.click('#n [data-t=more]'); D.wait_for_timeout(300); sh('q_more'); D.click('[data-to=arch]'); D.wait_for_timeout(600); sh('q_arch'); ok(D.evaluate("!!document.querySelector('[data-ag]')"),'arxivda oʻyin bor')
    D.click('[data-ag]'); D.wait_for_selector('#d pre'); t=D.inner_text('#d pre'); ok('Tarqatildi' in t and 'Anvar' in t,'oʻyin yozuvi',t[:300]); print(t[:700]); sh('q_log'); D.click('#d [data-n0]')
    with D.expect_download() as dl: D.click('[data-aw]')
    f=dl.value.path(); ok('=== KOMPYUTER' in open(f,encoding='utf-8-sig').read(),'haftalik fayl yuklandi',dl.value.suggested_filename); print(dl.value.suggested_filename)
    for k in ('chats','reps','tours','champs','news','shop','buys','staff','audit','conf'):
        D.click('#n [data-t=more]'); D.wait_for_timeout(150); D.click(f'[data-to={k}]'); D.wait_for_timeout(500); w=D.evaluate("document.documentElement.scrollWidth"); ok(w<=413 and len(D.inner_text('#v'))>10,'boʻlim '+k,w)
        if k in('champs','conf','chats'): sh('q_'+k)
    b.close()
print('XATO',er)

# 1.6 admin: yangi tartib, qalloblar, daftar, Telegram, sovgʻa. Oʻyinda: qallob belgisi va joylashuv oynasi (8787)
import json,subprocess,os
from playwright.sync_api import sync_playwright
O='/home/claude/go108/test/shots/'; er=[]
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0])
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s+' '+str(x))
print(subprocess.run(['node','test/honest.js'],capture_output=True,text=True,env={**os.environ,'KEEP':'1'},cwd='/home/claude/go108').stdout[-200:])
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A,B=[mk(b,n,a,s) for n,a,s in (('Anvar',105,'m'),('Barno',107,'f'))]; ids=[q.evaluate('NET.me.id') for q in (A,B)]
    ctx=b.new_context(viewport={'width':412,'height':869},device_scale_factor=1.3,is_mobile=True,has_touch=True,accept_downloads=True); D=ctx.new_page(); D.on('pageerror',lambda e:er.append('admin '+str(e))); D.on('console',lambda m:er.append('admin '+m.text[:150]) if m.type=='error' else None); D.on('dialog',lambda d:d.accept())
    def sh(n): D.wait_for_timeout(350); D.screenshot(path=O+n+'.png'); w=D.evaluate("document.documentElement.scrollWidth"); w>413 and er.append(f'{n} keng {w}')
    PL="(async([n,o])=>{const g=new E108.Game({deal:5,packs:n>3?2:1,...o},Array(n).fill({}));while(g.phase==='play'){g.ev=[];BOT108.step(g,g.turn,.5,1,1)}HONEST.log(g,Array.from({length:n},(_,i)=>i?{bot:1,pct:50}:{}),'o');await new Promise(r=>setTimeout(r,1500));return STORE.get('bkq',[]).length})"; B.evaluate(PL,[4,{'teams':2}])
    D.goto('http://localhost:8787/admin/'); D.fill('#p','sinov-parol-108'); D.click('.b.p'); D.wait_for_selector('.g .k'); sh('r_home')
    more=lambda k:(D.click('#n [data-t=more]'),D.wait_for_selector('.ms'),D.click(f'[data-to={k}]'),D.wait_for_timeout(500))
    D.click('#n [data-t=more]'); D.wait_for_selector('.ms'); sh('r_more'); D.fill('#mq','daftar'); ok(D.locator('.ms [data-to]:visible').count()==1,'boʻlim qidirish'); D.fill('#mq','')
    more('quals'); ok('qallob' in D.inner_text('#v'),'belgi turganlar'); sh('r_q1'); D.click('[data-sg="qs:list"]'); D.wait_for_timeout(400); ok('toʻxtatadigan' in D.inner_text('#v') or 'yurmadi' in D.inner_text('#v'),'sezilganlar sababi bilan',D.inner_text('#v')[:300]); sh('r_q2'); D.click('[data-sg="qs:geo"]'); D.wait_for_timeout(400); ok('bir joyda' in D.inner_text('#v'),'ikki akkaunt'); sh('r_q3')
    more('books'); sh('r_books')
    with D.expect_download() as dl: D.click('[data-bk="1x1"]')
    t=open(dl.value.path()).read(); ok(t.count('108v1|1x1|')>=5 and t.count('\n')==t.count('108v1|'),'1x1 fayli',t[:100]); print('  ',dl.value.suggested_filename,len(t))
    with D.expect_download() as dl: D.click('[data-bkm="1x1"]')
    L=[json.loads(x) for x in open(dl.value.path()) if x.strip()]; ok(len(L)>50,'model uchun fayl',len(L)); print('  ',dl.value.suggested_filename,len(L),json.dumps(L[5])[:260])
    D.click('[data-bkd="2x2"]'); D.click('#d [data-y]'); D.wait_for_timeout(700); ok(not D.locator('[data-bk="2x2"]').count(),'bitta tur oʻchirildi')
    more('tgg'); sh('r_tgg'); D.fill('#gb','700'); D.click('[data-geco]'); D.wait_for_timeout(600); ok(D.input_value('#gb')=='700','Telegram mukofoti'); D.fill('#gb','500'); D.click('[data-geco]'); D.wait_for_timeout(500)
    m0=A.evaluate('NET.me.bit'); more('gifts'); D.fill('#gfb','250'); D.fill('#gfw','Bayram'); sh('r_gift'); D.click('[data-gfg]'); D.wait_for_selector('#d [data-y]'); D.click('#d [data-y]'); A.wait_for_timeout(900); ok(A.evaluate('NET.me.bit')==m0+250,'hammaga sovgʻa')
    D.click('#n [data-t=users]'); D.wait_for_selector(f'[data-u="{ids[1]}"]'); D.click(f'[data-u="{ids[1]}"]'); D.wait_for_timeout(500); sh('r_user'); D.click('[data-sg="ut:games"]'); D.wait_for_timeout(500); D.fill('#eiq','133'); D.click('[data-do=iq]'); D.wait_for_timeout(500); ok(B.evaluate('Math.round(NET.me.iq)')==133,'IQ panelda'); D.click('[data-sg="ut:lim"]'); D.wait_for_timeout(500); D.click('[data-do=ql1]'); D.wait_for_timeout(700); sh('r_lim'); ok(B.evaluate('NET.me.ql')==1,'belgi qoʻyildi')
    A.evaluate(f"NET.do('add',{{id:'{ids[1]}'}})"); rid=A.evaluate("NET.do('mk',{n:2,deal:5,open:0}).then(r=>{TABLE.enter(r.id);return r.id})"); A.wait_for_function("TABLE.V?.id"); B.evaluate(f"TABLE.enter('{rid}')"); A.wait_for_function("TABLE.V.seats.length===2"); A.wait_for_timeout(700); ok('qallob' in A.inner_text('body'),'stolda ismi yonida belgi'); A.screenshot(path=O+'r_tbl.png'); A.evaluate("document.querySelector('[data-l=go]')?.click()"); A.wait_for_timeout(900); [q.evaluate("TABLE.D.send({a:'ready'})") for q in (A,B)]; A.wait_for_timeout(2500); A.screenshot(path=O+'r_tbl2.png'); [q.evaluate("TABLE.exit?TABLE.exit(1):TABLE.D.quit()") for q in (A,B)]; A.wait_for_timeout(400)
    [q.reload() for q in (A,B)]; [q.wait_for_function('NET.ok') for q in (A,B)]
    B.evaluate("APP.dlg();HONEST.ask('Anvar')"); B.wait_for_timeout(400); B.screenshot(path=O+'r_geo.png'); B.context.grant_permissions(['geolocation']); B.context.set_geolocation({'latitude':41.3,'longitude':69.2,'accuracy':20}); B.click('#dlg [data-y]'); B.wait_for_timeout(1200); ok('Joylashuvni' not in B.inner_text('#dlg') and not B.evaluate('NET.me.geo'),'joylashuv yuborildi',B.inner_text('#dlg'))
    # internetsiz oʻyin daftarga tushadi
    n=B.evaluate(PL,[3,{}]); more('books'); ok(n==0 and '3 kishi' in D.inner_text('#v'),'internetsiz oʻyin ham yozildi',n)
    for k in ('chats','reps','tours','champs','arch','tg','news','shop','buys','staff','audit','conf'): more(k); w=D.evaluate("document.documentElement.scrollWidth"); ok(w<=413 and len(D.inner_text('#v'))>10,'boʻlim '+k,w)
    b.close()
print('XATO',er)

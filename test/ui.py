import sys,time
from playwright.sync_api import sync_playwright
out='/home/claude/go108/test/shots/'; import os; os.makedirs(out,exist_ok=True)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); cx=b.new_context(viewport={'width':412,'height':869},device_scale_factor=1.5,has_touch=True,is_mobile=True,locale='uz-UZ'); pg=cx.new_page(); er=[]
    pg.on('pageerror',lambda e:er.append(str(e))); pg.on('console',lambda m:er.append(m.text) if m.type=='error' else None)
    reqs=[]; pg.on('request',lambda r:reqs.append(r.url) if not r.url.startswith(('file:','data:','blob:')) else None)
    sh=lambda n:pg.screenshot(path=out+n+'.png')
    pg.goto('file:///home/claude/go108/www/index.html'); pg.wait_for_timeout(400); sh('0hello')
    pg.fill('#nick0','Murodjon'); pg.click('#adult'); pg.click('#enter'); pg.wait_for_timeout(200); sh('1home')
    for q in ['create','rules','settings','dev','stats','ach','soon-tour']:
        pg.evaluate(f"APP.go('{q}')"); pg.wait_for_timeout(120); sh('2'+q)
        ov=pg.evaluate("document.querySelector('#view').scrollWidth-document.querySelector('#view').clientWidth"); 
        if ov>0: er.append(f'overflow {q} {ov}')
    pg.evaluate("APP.go('home')"); pg.click('#qk'); pg.wait_for_timeout(700); sh('3duel')
    # odam oʻrnida oʻynash: haqiqiy bosishlar bilan
    def human(limit=400):
        for _ in range(limit):
            if pg.evaluate("TABLE.g.phase!=='play'"): return True
            if pg.evaluate("TABLE.g.unsaid===0"): pg.click('#ac',force=True); continue
            if pg.evaluate("TABLE.g.turn===0"):
                c=pg.evaluate("(()=>{const l=TABLE.g.legalCards(0);return l.length?l[0]:null})()")
                if c is None: pg.click('#ac',force=True)
                else:
                    pg.evaluate(f"document.querySelector('[data-c=\"{c}\"]').click()"); pg.evaluate(f"document.querySelector('[data-c=\"{c}\"]')?.click()")
                    if pg.evaluate("!document.querySelector('#dlg').hidden"): sh('4suit'); pg.click('[data-s="1"]')
            pg.wait_for_timeout(120)
        return False
    pg.evaluate("STORE.set.speed=2"); ok=human(); print('duel tugadi',ok); pg.wait_for_timeout(1200); sh('5res')
    print('log',pg.evaluate("JSON.stringify(STORE.log)"),pg.evaluate("STORE.me.bit"))
    pg.click('[data-a=home]'); 
    pg.evaluate("Object.assign(STORE.last,{team:1,ts:3,mode:'108',stake:500,deal:7,packs:2,level:'mid'});APP.go('create')"); pg.click('#start'); pg.wait_for_timeout(2500); sh('6team')
    pg.reload(); pg.wait_for_timeout(300); sh('7cont'); pg.click('#cont'); pg.wait_for_timeout(400); print('davom',pg.evaluate("TABLE.g.p.length")); human(500); pg.wait_for_timeout(1200); sh('8round')
    pg.click('[data-a=home]'); pg.wait_for_timeout(200)
    pg.evaluate("TABLE.forfeit();Object.assign(STORE.last,{team:0,n:100,mode:'single',stake:0,deal:5,packs:20});APP.go('create')"); pg.click('#start'); pg.wait_for_timeout(2500)
    pg.evaluate("TABLE.g.p[0].hand=[0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,20,22,24,26,28,30];TABLE.refresh()"); pg.wait_for_timeout(200); sh('9hundred')
    for l in ['ru','en','ko','de']:
        pg.evaluate(f"STORE.set.lang='{l}'"); pg.evaluate("document.querySelector('#game').hidden=true")
        for q in ['home','create','settings','rules','stats','dev']:
            pg.evaluate(f"APP.go('{q}')"); 
            ov=pg.evaluate("Math.max(...[...document.querySelectorAll('#view *,#nav *,.bar *')].filter(e=>e.offsetParent&&!e.closest('.card,.fan,svg')).map(e=>e.getBoundingClientRect().right))"); 
            if ov>413: er.append(f'{l} {q} {ov}')
    pg.evaluate("STORE.set.lang='ru';APP.go('home')"); sh('10ru')
    print('XATOLAR',er,'TARMOQ',reqs); b.close()

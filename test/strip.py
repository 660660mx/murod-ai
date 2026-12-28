from playwright.sync_api import sync_playwright
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
def ok(c,s,x=''): print('✓' if c else '✗',s,x if not c else ''); c or er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A=mk(b,'Anvar',105,'m'); A.on('pageerror',lambda e:er.append(str(e)))
    A.evaluate("NET.conf.tg={u:'Oyin108bot'};NET.conf.tgm={g:{n:'6',u:'https://t.me/g1'},c:{n:'108 Kanal',u:'https://t.me/c1'}};self.OP=[];window.open=u=>{OP.push(u);return {}};APP.share=(u,m)=>OP.push('share '+u);APP.go('home')"); A.wait_for_selector('.tgr6')
    for l in ('uz','ru','de','ko','en'):
        A.evaluate(f"STORE.set.lang='{l}';APP.go('home')"); A.wait_for_timeout(250); ok(A.locator('.tgr6 button').count()==5 and A.evaluate("[...document.querySelectorAll('.tgr6 b')].every(b=>b.scrollWidth<=b.clientWidth+1&&b.offsetHeight<20)"),'5 tugma sigʻadi '+l)
        if l in('uz','ru'): A.screenshot(path=O+f's_strip_{l}.png')
    A.evaluate("STORE.set.lang='uz';APP.go('home')"); A.wait_for_timeout(200)
    for i in range(4): A.locator('.tgr6 button').nth(i).click(); A.wait_for_timeout(150)
    print(A.evaluate('OP')); ok(len(A.evaluate('OP'))==4,'bot, guruh, kanal, taklif'); A.locator('.tgr6 button').nth(4).click(); A.wait_for_timeout(500); ok(A.evaluate('APP.page')=='sup','adminga murojaat'); b.close()
print('XATO',er)

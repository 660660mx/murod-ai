from playwright.sync_api import sync_playwright
O='/home/claude/go108/test/shots/'; er=[]
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); pg=b.new_context(viewport={'width':412,'height':869},device_scale_factor=1.2,is_mobile=True,has_touch=True,accept_downloads=True).new_page(); pg.on('pageerror',lambda e:er.append(str(e)))
    pg.goto('http://localhost:8788/admin/'); pg.fill('#p','sinov-parol-108'); pg.click('.b.p'); pg.wait_for_selector('#n [data-t=conf]')
    for t in ['home','users','apps','reps','chats','news','tours','shop','buys','staff','audit','conf']: pg.click(f'#n [data-t={t}]'); pg.wait_for_timeout(500); pg.screenshot(path=O+'adm_'+t+'.png',full_page=t in('conf','news','buys')); w=pg.evaluate("document.documentElement.scrollWidth"); w>413 and er.append(f'{t} keng {w}')
    pg.fill('#e1','12000'); pg.click('[data-ec]'); pg.wait_for_timeout(500); print('eco',pg.evaluate("document.querySelector('#e1').value")); pg.click('#n [data-t=users]'); pg.wait_for_selector('[data-csv]')
    with pg.expect_download() as d: pg.click('[data-csv]')
    print('csv',open(d.value.path(),encoding='utf-8-sig').read()[:160]); pg.click('[data-u] >> nth=0'); pg.wait_for_selector('#it'); pg.select_option('#it','a40'); pg.click('[data-do=item]'); pg.wait_for_timeout(500); pg.screenshot(path=O+'adm_user.png'); print(pg.evaluate("[...document.querySelectorAll('.k')].slice(-2).map(x=>x.innerText)")); pg.click('#n [data-t=news]'); pg.wait_for_selector('#bt'); pg.fill('#bt','Salom'); pg.click('[data-bl]'); pg.click('[data-y]'); pg.wait_for_timeout(500); print('push:',pg.inner_text('#t'),'xato',er); b.close()

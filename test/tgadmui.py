import json,hashlib,urllib.request
from playwright.sync_api import sync_playwright
U='http://localhost:8791'; urllib.request.urlopen(U+'/js/config.js').read(); import time; time.sleep(3)
HK=hashlib.sha256(b'hook:777:SINOV').hexdigest()[:48]
def hook(b): return urllib.request.urlopen(urllib.request.Request(U+'/tg/hook',json.dumps({'update_id':int(time.time()*1000),**b}).encode(),{'content-type':'application/json','x-telegram-bot-api-secret-token':HK})).read()
ali={'id':101,'first_name':'Ali','language_code':'uz'}
for i,(c,inv) in enumerate((({'id':-100555,'type':'channel','title':'108 Kanal'},False),({'id':-100666,'type':'supergroup','title':'6','username':'gr6'},True))): print(hook({'my_chat_member':{'chat':c,'from':ali,'old_chat_member':{'status':'left'},'new_chat_member':{'status':'administrator','can_invite_users':inv,'user':{'id':777,'is_bot':True}}}}))
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); q=b.new_page(viewport={'width':412,'height':869}); q.on('pageerror',lambda e:print('ERR',e)); q.on('response',lambda r:'/api/admin' in r.url and print(r.request.post_data[:120],'→',r.text()[:200]))
    q.goto(U+'/admin/'); q.fill('#p','sinov-parol-108'); q.click('.b.p'); q.wait_for_selector('.g .k'); q.click('#n [data-t=more]'); q.click('[data-to=tgg]'); q.wait_for_selector('[data-gset]'); 
    for i in range(2):
        q.locator('[data-gset]').nth(0 if i==0 else 1).click(); q.wait_for_timeout(900); print(q.inner_text('body')[-160:].replace('\n',' | '))
    q.click('[data-gref]'); q.wait_for_timeout(700); q.fill('#tgn','@ochiq108'); q.click('[data-gadd]'); q.wait_for_timeout(700); q.fill('#gb','600'); q.click('[data-geco]'); q.wait_for_timeout(700); q.fill('#tgx','Salom'); q.locator('[data-gpost]').nth(0).click(); q.click('#d [data-y]'); q.wait_for_timeout(600); q.click('#bk') if q.locator('#bk').count() else None; q.screenshot(path='/tmp/x.png',full_page=True); print(q.locator('.tag.o').count(),'ta asosiy'); b.close()

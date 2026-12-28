# tezlik: sekin telefon (CPU 5 marta sekin) sharoitida ochilish, sahifalar, stol
import json,sys
from playwright.sync_api import sync_playwright
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A=mk(b,'Anvar',105,'m'); c=A.context.new_cdp_session(A); c.send('Emulation.setCPUThrottlingRate',{'rate':5})
    A.add_init_script("self.__lt=[];new PerformanceObserver(l=>l.getEntries().forEach(e=>__lt.push([Math.round(e.startTime),Math.round(e.duration)]))).observe({type:'longtask',buffered:true})")
    A.reload(); A.wait_for_function('self.NET&&NET.ok'); A.wait_for_timeout(2500)
    print('ochilish',A.evaluate("({fcp:Math.round(performance.getEntriesByName('first-contentful-paint')[0]?.startTime),dcl:Math.round(performance.getEntriesByType('navigation')[0].domContentLoadedEventEnd),long:__lt.map(x=>x[1]).sort((a,b)=>b-a).slice(0,8),sum:__lt.reduce((a,x)=>a+x[1],0)})"))
    for v in ['home','open','priv','mk','friends','shop','top','missions','set']:
        try: print(v,A.evaluate("async v=>{const a=performance.now();APP.go(v);await new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)));return Math.round(performance.now()-a)}",v),end=' | ')
        except Exception as e: print(v,'?',end=' ')
    print()
    A.evaluate("APP.go('home')"); A.evaluate("__lt.length=0"); A.evaluate("TABLE.local({deal:5,packs:1,n:4,mode:'single',pct:60,name:'x'})") if 0 else A.evaluate("TABLE.start({n:5,deal:5,packs:1,mode:'single',level:'mix',pct:90,stake:0,name:'x'})")
    A.evaluate("self.__f=[];let l=performance.now();const f=t=>{__f.push(t-l);l=t;requestAnimationFrame(f)};requestAnimationFrame(f)"); A.wait_for_timeout(1500)
    for i in range(24): A.evaluate("TABLE.mine&&TABLE.mine()&&(TABLE.act('draw',{m:1}),TABLE.act('pass',{}))"); A.wait_for_timeout(500)
    print('stol',A.evaluate("(()=>{const s=[...__f].sort((a,b)=>a-b);return{n:s.length,avg:+(s.reduce((a,b)=>a+b,0)/s.length).toFixed(1),p95:Math.round(s[Math.floor(s.length*.95)]),max:Math.round(s.at(-1)),long:__lt.map(x=>x[1]).sort((a,b)=>b-a).slice(0,8),n50:__lt.length}})()"))
    b.close()
print(er)

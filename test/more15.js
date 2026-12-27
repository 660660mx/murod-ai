/* Kuzatish va shu stolda yana oʻynash (8787) */
const fs=require('fs');const src=fs.readFileSync(__dirname+'/server.js','utf8');eval(src.slice(0,src.indexOf('(async()=>{')).replace(/const /g,'var ')+`;(async()=>{
 const a=await mk('Ali'),b=await mk('Vali'),c=await mk('Gani');
 /* 1x1, tikilgan */
 let r=await a.do('mk',{n:2,deal:5,packs:1,mode:'single',stake:500,open:1});const x=table(a,r.id);await until(()=>x.v);const y=table(b,r.id);await until(()=>x.v.seats.length===2);x.ws.send('{"a":"start"}');await until(()=>x.v.st==='play',9000);await until(()=>x.v.st==='done',90000);const m=async q=>(await q.do('me')).me.bit,A1=await m(a),B1=await m(b);
 x.ws.send('{"a":"more"}');await until(()=>y.v.seats.some(s=>s.more),3000);A(y.v.mt>15000&&y.v.st==='done');y.ws.send('{"a":"more"}');await until(()=>x.v.st==='play'&&x.v.v.phase==='play',4000);A(A1-await m(a)===500&&B1-await m(b)===500);ok('ikkalasi rozi: shu stolda yangi oʻyin, tikish qayta yechildi');
 await until(()=>x.v.st==='done',90000);x.ws.send('{"a":"more"}');await sleep(300);y.ws.close();await sleep(1200);A(x.v.st==='done'&&!x.v.seats.some(s=>s.more)&&x.v.mt===0);ok('raqib ketsa yangi oʻyin boshlanmaydi, pul yechilmaydi');
 /* 3 kishi, 108: Ali faqat olib oʻtadi va chiqib ketadi */
 r=await a.do('mk',{n:3,deal:10,packs:1,mode:'108',stake:0,open:1});const w=[table(a,r.id,false)];await until(()=>w[0].v);w.push(table(b,r.id));w.push(table(c,r.id));await until(()=>w[0].v.seats.length===3);w[0].ws.send('{"a":"start"}');await until(()=>w[0].v.st==='play',9000);const me=w[0].v.me;let bad=0;
 const T=setInterval(()=>{const v=w[0].v;if(v.st!=='play'||v.v.phase!=='play')return;if(v.v.p[me].out){if(v.v.hand?.length||v.h)bad++;return}if(v.v.turn===me)w[0].ws.send(JSON.stringify({a:Math.random()<.5&&v.v.hand.length<25?'draw':'pass',m:1}))},180);
 await until(()=>w[0].v.v.p[me].out||w[0].v.st==='done',240000);if(w[0].v.st==='play'){const k=w[0].v.v.mv,n0=w[0].v.seats[me].on;await sleep(6000);A(n0&&w[0].v.st==='play'||w[0].v.st==='done');A.equal(bad,0);ok('chiqqan odam stolda qoldi, oʻyin davom etdi, kartalar koʻrsatilmadi')}else console.log('  (oʻyin birinchi boʻlib tugadi)');clearInterval(T);
 console.log(n,'ta sinov oʻtdi');process.exit(0)})().catch(e=>{console.error('✗',e);process.exit(1)})`);

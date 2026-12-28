// Oʻyinlar daftari: yozilgan kod oʻyinni aynan qayta tiklaydi
const E=require('../www/js/engine.js');globalThis.E108=E;const B=require('../www/js/bot.js'),K=require('../www/js/book.js'),A=require('assert');let sz=0,N=0;
for(const [n,teams,mode,cnt] of [[2,0,'single',400],[4,2,'single',200],[8,2,'108',20],[5,0,'108',60],[11,0,'single',60],[40,0,'single',6]])for(let q=0;q<cnt;q++){
 const g=new E.Game({deal:5+q%3,packs:E.minPacks(n,5+q%3),mode,teams},Array(n).fill({})),seats=[...Array(n)].map((_,i)=>i?{bot:1,pct:50}:{iq:112});
 for(let k=0;k<30000&&g.phase!=='over';k++){if(g.phase==='roundEnd'){g.deal();continue}g.ev=[];const i=g.turn,r=Math.random();if(r<.02){g.timeout(i);continue}if(r<.04){g.act((i+1)%n,'draw');continue}if(r<.06){g.act(i,'pass');continue}if(r<.08){g.act(i,'play',g.p[i].hand[0]);continue}if(r<.09){g.say(i);continue}B.step(g,i,.5,1,1)}
 A(g.phase==='over');const x=K.line(g,seats,{src:'s'});sz+=x.length;N++;const z=K.replay(x);A.deepEqual(z.score,g.score);A.equal(z.result.champion,g.result.champion);A.deepEqual(z.p.map(p=>p.hand.map(c=>c%36).sort((a,b)=>a-b)),g.p.map(p=>p.hand.map(c=>c%36).sort((a,b)=>a-b)));if(q<2){const s=K.samples(x);A(s.length>2);if(n===2&&!q)console.log(x+'\n'+s[0])}
 // saqlab qayta yuklansa ham yozuv yoʻqolmaydi
 A.equal(E.Game.load(JSON.parse(JSON.stringify(g))).rc,g.rc)}
console.log('✓',N,'oʻyin aynan tiklandi, oʻrtacha',Math.round(sz/N),'belgi');
{const g=new E.Game({deal:5,packs:1},[{},{}]);let l=0,c=0;for(let q=0;q<200;q++){const g=new E.Game({deal:5,packs:1},[{},{}]);while(g.phase==='play'){g.ev=[];B.step(g,g.turn,.5,1,1)}l+=K.line(g,[{iq:100},{bot:1,pct:50}],{}).length}console.log('1x1 oʻrtacha',l/200,'bayt')}

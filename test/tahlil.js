// 2.0: tahlil: kuchli oʻyinchi yuqori ball oladi, vaqt va natija mos, tezligi
const A=require('assert'),E=require('../www/js/engine.js'),B=require('../www/js/bot.js'),K=require('../www/js/book.js'),T=require('../www/js/tahlil.js');let n=0;const ok=s=>{n++;console.log('✓',s)};
const game=(iq,o={})=>{const g=new E.Game({deal:5,packs:iq.length>3?2:1,...o},iq.map(()=>({})));g.ev=[];let q=0;while(g.phase!=='over'){if(g.phase==='roundEnd'){g.deal();continue}g.tq=g.turn===0?2500:0;B.stepL(g,g.turn,iq[g.turn]);q++}return{g,x:K.line(g,iq.map(v=>({iq:v})),{src:'s'}),tl:g.tl}};
const S={};let ms=0,c=0;for(let k=0;k<70;k++){for(const L of [[0,90],[40,150]]){const z=game(L),t=performance.now(),a=T.analyze(z.x,z.tl);ms+=performance.now()-t;c++;A(a&&a.P.length===2);a.P.forEach((p,i)=>{if(p.A!=null)(S[L[i]]||=[]).push(p.A)})}}
const av=q=>S[q].reduce((a,b)=>a+b,0)/S[q].length;console.log(Object.keys(S).map(q=>q+': '+av(q).toFixed(1)).join('  '),' oʻrtacha',(ms/c).toFixed(0)+' ms');A(av(0)<av(90)-1.5&&av(40)<av(150)-3&&av(150)>88);ok('aniqlik % aqlga mos oʻsadi');
{const z=game([100,100,100,100],{teams:2,mode:'108'}),t=performance.now(),a=T.analyze(z.x,z.tl);console.log('108 gacha 4 kishi',a.M.length,'qaror',Math.round(performance.now()-t),'ms',JSON.stringify(a).length,'bayt',JSON.stringify({T:a.T,why:a.why}));A(a.rounds>1&&a.P[0].sp===2.5&&a.P[1].sp===null);ok('koʻp partiyali jamoa oʻyini, vaqt mos')}
const z=game([10,140]);const a=T.analyze(z.x,z.tl);console.log(JSON.stringify(a.P),JSON.stringify(a.M.filter(m=>m.q).slice(0,2)));A.deepEqual(T.analyze(z.x,z.tl),a);ok('bir xil oʻyin har safar bir xil baholanadi');
{const z=game([90,90],{rl:{c:[[4,0],[0,0],[7,0]]}});A(T.analyze(z.x,z.tl));ok('oʻzgargan qoida bilan ham ishlaydi')}
console.log(n,'ta sinov oʻtdi');

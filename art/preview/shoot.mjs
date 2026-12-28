// 셰이더를 PC에서 본다: node art/preview/shoot.mjs <저장할 png> [page=paper.html] [zoom]
import http from 'http';import fs from 'fs';import path from 'path';import {createRequire} from 'module';
const root=path.resolve(import.meta.dirname,'../..');const require=createRequire('D:/Project/lumina-daily-android/package.json');
const {chromium}=require('@playwright/test');
const map=u=>u.startsWith('/fonts/')?'C:/Windows/Fonts/'+path.basename(u):u.startsWith('/raw/')?path.join(root,'android/app/src/main/res/raw',path.basename(u)):u.startsWith('/press/')?path.join(root,'android/app/build/press',path.basename(u)):path.join(root,'art/preview',path.basename(u));
const s=http.createServer((q,r)=>{try{const f=map(q.url.split('?')[0]);r.setHeader('content-type',f.endsWith('html')?'text/html':f.endsWith('.js')?'text/javascript':'application/octet-stream');r.end(fs.readFileSync(f))}catch{r.statusCode=404;r.end()}}).listen(0,async()=>{
 const b=await chromium.launch({channel:'chrome',args:['--use-angle=d3d11','--enable-gpu']});
 try{const p=await b.newPage({viewport:{width:+(process.env.W||2460),height:+(process.env.H||1040)}});p.on('console',m=>console.log(m.text()));p.on('pageerror',e=>console.log('PAGE',e.message));
 await p.goto(`http://localhost:${s.address().port}/${process.argv[3]||'paper.html'}`);await p.waitForFunction(()=>document.title==='ready',null,{timeout:40000});
 await p.screenshot({path:process.argv[2]});
 if(process.argv[4]){const d=await p.evaluate(()=>document.querySelector('canvas').toDataURL());fs.writeFileSync(process.argv[4],Buffer.from(d.split(',')[1],'base64'))}
 }finally{await b.close();s.close()}});

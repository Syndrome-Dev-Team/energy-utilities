import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';

const PORT=8787;
const TOKEN='241b203a42427d0a0659e73cd0a723b1fdb16e8516b1e8ee56633e3ade5715c5';
const root=path.dirname(new URL(import.meta.url).pathname.replace(/^\/(.:)/,'$1'));
const dbFile=path.join(root,'devices.json');
const backupFile=path.join(root,'devices.backup.json');
const unresolvedFile=path.join(root,'unresolved-barcodes.json');
const conflictsFile=path.join(root,'barcode-conflicts.json');
const migrationFile=path.join(root,'migration-state.json');
const apkFile=path.join(root,'updates','utilities-electrician.apk');
let deviceCache=JSON.parse(fs.readFileSync(dbFile,'utf8'));
const read=()=>deviceCache;
const write=(data)=>{const temp=dbFile+'.tmp';if(fs.existsSync(dbFile))fs.copyFileSync(dbFile,backupFile);fs.writeFileSync(temp,JSON.stringify(data),'utf8');fs.renameSync(temp,dbFile);deviceCache=data};
let unresolvedCache=fs.existsSync(unresolvedFile)?JSON.parse(fs.readFileSync(unresolvedFile,'utf8')):{};
const writeUnresolved=()=>{const temp=unresolvedFile+'.tmp';fs.writeFileSync(temp,JSON.stringify(unresolvedCache,null,2),'utf8');fs.renameSync(temp,unresolvedFile)};
const rememberUnresolved=(code,reason='not_found')=>{const now=new Date().toISOString();const old=unresolvedCache[code]||{};unresolvedCache[code]={barcode:code,status:'pending',reason,googleSearchUrl:`https://www.google.com/search?q=${encodeURIComponent(code)}`,googleElectricalSearchUrl:`https://www.google.com/search?q=${encodeURIComponent(code+' электрооборудование автоматический выключатель')}`,firstSeen:old.firstSeen||now,lastAttempt:now,attempts:(Number(old.attempts)||0)+1};writeUnresolved()};
const resolveUnresolved=(code,item)=>{if(!unresolvedCache[code])return;unresolvedCache[code]={...unresolvedCache[code],status:'resolved',resolvedAt:new Date().toISOString(),maker:item.maker||'',model:item.model||''};writeUnresolved()};
let conflictsCache=fs.existsSync(conflictsFile)?JSON.parse(fs.readFileSync(conflictsFile,'utf8')):[];
const detectConflict=(code,oldItem,newItem,newSource)=>{if(!oldItem)return;const fields=['maker','model','nominal'];const differences=fields.filter(key=>String(oldItem[key]||'').trim()&&String(newItem[key]||'').trim()&&String(oldItem[key]).trim().toLowerCase()!==String(newItem[key]).trim().toLowerCase());if(!differences.length)return;conflictsCache.push({barcode:code,fields:differences,existing:{source:oldItem.source||'unknown',maker:oldItem.maker||'',model:oldItem.model||'',nominal:oldItem.nominal||''},incoming:{source:newSource,maker:newItem.maker||'',model:newItem.model||'',nominal:newItem.nominal||''},detectedAt:new Date().toISOString()});if(conflictsCache.length>5000)conflictsCache=conflictsCache.slice(-5000);fs.writeFileSync(conflictsFile,JSON.stringify(conflictsCache,null,2),'utf8')};
const send=(res,status,data,type='application/json')=>{res.writeHead(status,{'Content-Type':type,'Access-Control-Allow-Origin':'*'});res.end(type==='application/json'?JSON.stringify(data):data)};
const body=(req,maxBytes=65536)=>new Promise((resolve,reject)=>{let s='';req.on('data',c=>{s+=c;if(s.length>maxBytes){reject(new Error('payload_too_large'));req.destroy()}});req.on('end',()=>{try{resolve(JSON.parse(s||'{}'))}catch(e){reject(e)}})});
const lookupExternal=async(code)=>{const controller=new AbortController();const timer=setTimeout(()=>controller.abort(),10000);try{const response=await fetch(`https://api.upcitemdb.com/prod/trial/lookup?upc=${encodeURIComponent(code)}`,{signal:controller.signal,headers:{'User-Agent':'Utilities-Electrician/3.0'}});if(!response.ok)throw new Error(`catalog_${response.status}`);const json=await response.json();const item=json.items?.[0];if(!item)return null;const category=String(item.category||'');const electrical=/(electrical|circuit|breaker|meter|industrial|power)/i.test(category+' '+(item.title||''));return{type:electrical?'Электрооборудование':'Товар по штрихкоду',maker:String(item.brand||'').slice(0,160),model:String(item.model||item.title||'').slice(0,200),nominal:'',details:[item.title,item.description,category].filter(Boolean).join(' · ').slice(0,2000),source:'UPCitemdb',barcode:code,updatedAt:new Date().toISOString()};}finally{clearTimeout(timer)}};

http.createServer(async(req,res)=>{
  if(req.url==='/health')return send(res,200,{ok:true,name:'Утилиты Электрика'});
  if(req.headers.authorization!==`Bearer ${TOKEN}`)return send(res,401,{error:'unauthorized'});
  if(req.url==='/api/devices'&&req.method==='GET')return send(res,200,read());
  if(req.url==='/api/devices/stats'&&req.method==='GET'){const data=read();return send(res,200,{count:Object.keys(data).length,mode:'lookup'});}
  if(req.url==='/api/unresolved'&&req.method==='GET')return send(res,200,unresolvedCache);
  if(req.url==='/api/conflicts'&&req.method==='GET')return send(res,200,conflictsCache);
  if(req.url==='/api/migration'&&req.method==='GET')return send(res,200,fs.existsSync(migrationFile)?JSON.parse(fs.readFileSync(migrationFile,'utf8')):{});
  if(req.url==='/api/migration'&&req.method==='POST'){try{const payload=await body(req,2*1024*1024);fs.writeFileSync(migrationFile,JSON.stringify(payload),'utf8');return send(res,200,{ok:true});}catch(e){return send(res,400,{error:'invalid_migration'});}}
  if(req.url==='/api/devices/import'&&req.method==='POST'){try{const payload=await body(req,5*1024*1024);const incoming=payload.devices||{};const data=read();let imported=0;for(const [codeRaw,item] of Object.entries(incoming)){const code=String(codeRaw).trim();if(!code||code.length>128||!item||typeof item!=='object')continue;const clean={type:String(item.type||'').slice(0,160),maker:String(item.maker||'').slice(0,160),model:String(item.model||'').slice(0,200),nominal:String(item.nominal||'').slice(0,120),details:String(item.details||'').slice(0,2000),barcode:code,updatedAt:new Date().toISOString(),source:'supplier_import',confidence:'supplier'};detectConflict(code,data[code],clean,'supplier_import');data[code]=clean;resolveUnresolved(code,clean);imported++;}write(data);return send(res,200,{ok:true,imported});}catch(e){return send(res,400,{error:'invalid_import'});}}
  if(req.url?.startsWith('/api/lookup/')&&req.method==='GET'){const code=decodeURIComponent(req.url.slice(12)).trim();if(!code||code.length>128)return send(res,400,{error:'invalid_code'});const data=read();if(data[code]){resolveUnresolved(code,data[code]);return send(res,200,{found:true,device:data[code],cached:true});}try{const item=await lookupExternal(code);if(!item){rememberUnresolved(code);return send(res,200,{found:false,queued:true});}data[code]=item;write(data);resolveUnresolved(code,item);return send(res,200,{found:true,device:item,cached:false});}catch(e){rememberUnresolved(code,'external_catalog_unavailable');return send(res,503,{error:'catalog_unavailable',queued:true});}}
  if(req.url?.startsWith('/api/devices/')&&req.method==='PUT'){const code=decodeURIComponent(req.url.slice(13)).trim();if(!code||code.length>128)return send(res,400,{error:'invalid_code'});try{const item=await body(req);const clean={type:String(item.type||'').slice(0,160),maker:String(item.maker||'').slice(0,160),model:String(item.model||'').slice(0,200),nominal:String(item.nominal||'').slice(0,120),details:String(item.details||'').slice(0,2000),barcode:code,updatedAt:new Date().toISOString(),source:String(item.source||'manual').slice(0,80),confidence:String(item.confidence||'manual').slice(0,40)};const data=read();detectConflict(code,data[code],clean,clean.source);data[code]=clean;write(data);resolveUnresolved(code,clean);return send(res,200,data[code]);}catch(e){return send(res,400,{error:'invalid_payload'});}}
  if(req.url?.startsWith('/api/devices/')&&req.method==='DELETE'){const code=decodeURIComponent(req.url.slice(13));const data=read();delete data[code];write(data);return send(res,200,{ok:true});}
  if(req.url==='/api/version'){const exists=fs.existsSync(apkFile);return send(res,200,{versionCode:50,versionName:'3.25',apkUrl:'https://utilities-electrician.duckdns.org/apk',available:exists});}
  if(req.url==='/apk'&&fs.existsSync(apkFile)){res.writeHead(200,{'Content-Type':'application/vnd.android.package-archive','Content-Length':fs.statSync(apkFile).size});return fs.createReadStream(apkFile).pipe(res);}
  send(res,404,{error:'not_found'});
}).listen(PORT,'0.0.0.0',()=>console.log(`Утилиты Электрика: сервер 0.0.0.0:${PORT}`));

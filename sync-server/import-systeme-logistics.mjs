import fs from 'node:fs';
import path from 'node:path';
import readline from 'node:readline';

const root = path.dirname(new URL(import.meta.url).pathname.replace(/^\/(.:)/, '$1'));
const input = process.argv[2];
if (!input) throw new Error('Usage: node import-systeme-logistics.mjs <file.csv>');
const dbFile = path.join(root, 'devices.json');
const backupFile = path.join(root, 'devices.backup.json');
const data = JSON.parse(fs.readFileSync(dbFile, 'utf8'));
const parse = line => { const out=[]; let cell='', quoted=false; for(let i=0;i<line.length;i++){const c=line[i];if(c==='"'){if(quoted&&line[i+1]==='"'){cell+='"';i++;}else quoted=!quoted;}else if(c===';'&&!quoted){out.push(cell.trim());cell='';}else cell+=c;}out.push(cell.trim());return out; };
const lines = readline.createInterface({ input: fs.createReadStream(input), crlfDelay: Infinity });
let header;
let imported=0, skipped=0;
for await (const line of lines) {
  const row=parse(line.replace(/^\uFEFF/,''));
  if(!header){header=row;continue;}
  const get=name=>row[header.indexOf(name)]||'';
  const barcode=get('EAN').replace(/\s+/g,'');
  if(!/^\d{8,14}$/.test(barcode)){skipped++;continue;}
  const article=get('Референс'), model=get('Описание'), maker=get('Бренд')||'Systeme Electric';
  const amp=model.match(/(?:^|\s|[-,/])(\d+(?:[.,]\d+)?)\s*[АA](?:\s|$|[-,/])/i);
  const nominal=amp?`${amp[1].replace(',','.')} А`:'';
  const type=/автоматическ.*выключател|авт\.\s*выкл/i.test(model)?'Автоматический выключатель':/счетчик/i.test(model)?'Прибор учёта':'Электрооборудование';
  const details=[`Артикул: ${article}`,`Упаковка: ${get('Тип упаковки')} (уровень ${get('Уровень')})`,`Количество: ${get('Кол-во в упаковке')} ${get('Ед. измерения')}`].join(' · ');
  data[barcode]={type,maker,model,nominal,details,barcode,article,source:'Systeme Electric official CSV',updatedAt:new Date().toISOString()}; imported++;
}
fs.copyFileSync(dbFile,backupFile);const temp=dbFile+'.tmp';fs.writeFileSync(temp,JSON.stringify(data),'utf8');fs.renameSync(temp,dbFile);
console.log(JSON.stringify({imported,skipped,totalDatabase:Object.keys(data).length},null,2));

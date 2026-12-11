import fs from 'node:fs';
import path from 'node:path';
import readline from 'node:readline';

const root = path.dirname(new URL(import.meta.url).pathname.replace(/^\/(.:)/, '$1'));
const input = process.argv[2];
const sourceName = process.argv[3] || 'supplier YML';
if (!input) throw new Error('Usage: node import-yml.mjs <catalog.yml> [source]');
const dbFile = path.join(root, 'devices.json');
const backupFile = path.join(root, 'devices.backup.json');
const data = fs.existsSync(dbFile) ? JSON.parse(fs.readFileSync(dbFile, 'utf8')) : {};
const decode = s => String(s || '').replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, '$1').replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&amp;/g, '&').trim();
const value = (xml, tag) => decode(xml.match(new RegExp(`<${tag}(?:\\s[^>]*)?>([\\s\\S]*?)</${tag}>`, 'i'))?.[1]);
const categories = new Map();
let offer = '';
let imported = 0;
let skipped = 0;
const lines = readline.createInterface({ input: fs.createReadStream(input), crlfDelay: Infinity });
for await (const line of lines) {
  const category = line.match(/<category\s+id="([^"]+)"[^>]*>([\s\S]*?)<\/category>/i);
  if (category) categories.set(category[1], decode(category[2]));
  if (line.includes('<offer ')) offer = line + '\n';
  else if (offer) offer += line + '\n';
  if (!offer || !line.includes('</offer>')) continue;
  const barcode = value(offer, 'barcode').replace(/\s+/g, '');
  if (!/^\d{8,14}$/.test(barcode)) { skipped++; offer = ''; continue; }
  const article = value(offer, 'vendorCode') || offer.match(/<offer\s+id="([^"]+)"/)?.[1] || '';
  const model = value(offer, 'model') || value(offer, 'name');
  const maker = value(offer, 'vendor') || sourceName;
  const categoryId = value(offer, 'categoryId');
  const params = [...offer.matchAll(/<param\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/param>/gi)].map(m => ({ name: decode(m[1]), value: decode(m[2]) }));
  const nominalParam = params.find(p => /номин(альный|\.)?\s*(рабочий\s*)?ток/i.test(p.name));
  const nominal = nominalParam ? `${nominalParam.value}${/\([^)]*а\)/i.test(nominalParam.name) ? ' А' : ''}` : '';
  const type = params.find(p => /категория\s*etim/i.test(p.name))?.value || categories.get(categoryId) || 'Электрооборудование';
  const useful = params.filter(p => /(напряж|полюс|отключ|характерист|ток|мощност|частот)/i.test(p.name)).slice(0, 10);
  const details = [`Артикул: ${article}`, ...useful.map(p => `${p.name}: ${p.value}`), value(offer, 'description')].filter(Boolean).join(' · ').slice(0, 2000);
  data[barcode] = { type, maker, model, nominal, details, barcode, article, source: sourceName, updatedAt: new Date().toISOString() };
  imported++;
  offer = '';
}
if (fs.existsSync(dbFile)) fs.copyFileSync(dbFile, backupFile);
const temp = dbFile + '.tmp';
fs.writeFileSync(temp, JSON.stringify(data), 'utf8');
fs.renameSync(temp, dbFile);
console.log(JSON.stringify({ source: sourceName, imported, skippedWithoutBarcode: skipped, totalDatabase: Object.keys(data).length }, null, 2));

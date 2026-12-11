import fs from 'node:fs';
import path from 'node:path';
import { StringDecoder } from 'node:string_decoder';

const serverRoot = path.dirname(new URL(import.meta.url).pathname.replace(/^\/(.:)/, '$1'));
const projectRoot = path.dirname(serverRoot);
const logisticsFile = process.argv[2] || path.join(projectRoot, 'supplier-data', 'IEK-logisticsPrice.xml');
const etimFile = process.argv[3] || path.join(projectRoot, 'supplier-data', 'IEK-etimPrice.xml');
const dbFile = path.join(serverRoot, 'devices.json');
const backupFile = path.join(serverRoot, 'devices.backup.json');

const decode = value => String(value || '')
  .replace(/&quot;/g, '"').replace(/&apos;/g, "'")
  .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&amp;/g, '&').trim();
const tag = (xml, name) => decode(xml.match(new RegExp(`<${name}>([\\s\\S]*?)</${name}>`))?.[1]);

async function eachProduct(file, callback) {
  const stream = fs.createReadStream(file);
  const decoder = new StringDecoder('utf8');
  let buffer = '';
  for await (const chunk of stream) {
    buffer += decoder.write(chunk);
    let end;
    while ((end = buffer.indexOf('</Product>')) >= 0) {
      const start = buffer.indexOf('<Product>');
      if (start < 0 || start > end) { buffer = buffer.slice(end + 10); continue; }
      callback(buffer.slice(start + 9, end));
      buffer = buffer.slice(end + 10);
    }
  }
  buffer += decoder.end();
}

const logistics = new Map();
let logisticsProducts = 0;
await eachProduct(logisticsFile, xml => {
  logisticsProducts++;
  const article = tag(xml, 'Article');
  const name = tag(xml, 'Name');
  const category = tag(xml, 'CategoryP');
  const barcodes = [...xml.matchAll(/<barcode>([\s\S]*?)<\/barcode>/g)]
    .map(match => decode(match[1]).replace(/\s+/g, ''))
    .filter((value, index, all) => /^\d{8,14}$/.test(value) && all.indexOf(value) === index);
  if (article && barcodes.length) logistics.set(article, { name, category, barcodes });
});

const existing = fs.existsSync(dbFile) ? JSON.parse(fs.readFileSync(dbFile, 'utf8')) : {};
let matched = 0;
let imported = 0;
await eachProduct(etimFile, xml => {
  const article = tag(xml, 'Article');
  const log = logistics.get(article);
  if (!log) return;
  matched++;
  const name = tag(xml, 'Name') || log.name;
  const type = tag(xml, 'Class') ? tag(tag(xml, 'Class'), 'Name') : log.category;
  const features = [...xml.matchAll(/<Feature>([\s\S]*?)<\/Feature>/g)].map(match => {
    const feature = match[1];
    return { name: tag(feature, 'Name'), value: tag(feature, 'Value'), unit: tag(feature, 'Unit') };
  });
  const nominalFeature = features.find(f => /номин(альный|\.)?\s*(рабочий\s*)?ток/i.test(f.name));
  const nominal = nominalFeature ? `${nominalFeature.value}${nominalFeature.unit ? ' ' + nominalFeature.unit : ''}` : '';
  const useful = features.filter(f => /(полюс|характеристик.*срабатывания|отключающая способность|номин.*напряж)/i.test(f.name)).slice(0, 8);
  const details = [`Артикул: ${article}`, ...useful.map(f => `${f.name}: ${f.value}${f.unit ? ' ' + f.unit : ''}`)].join(' · ');
  for (const barcode of log.barcodes) {
    existing[barcode] = {
      type: type || log.category || 'Электрооборудование', maker: 'IEK', model: name,
      nominal, details: details.slice(0, 2000), barcode,
      updatedAt: new Date().toISOString(), source: 'IEK official XML', article
    };
    imported++;
  }
});

if (fs.existsSync(dbFile)) fs.copyFileSync(dbFile, backupFile);
const temp = dbFile + '.tmp';
fs.writeFileSync(temp, JSON.stringify(existing), 'utf8');
fs.renameSync(temp, dbFile);
console.log(JSON.stringify({ logisticsProducts, articlesWithBarcode: logistics.size, matched, imported, totalDatabase: Object.keys(existing).length }, null, 2));

package ru.tochnyischetchik.app;

import android.content.Context;
import android.net.Uri;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import android.util.Xml;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class SupplierImport {
    private SupplierImport(){}
    public static JSONObject read(Context context,Uri uri)throws Exception{String name=String.valueOf(uri.getLastPathSegment()).toLowerCase(Locale.ROOT);try(InputStream in=context.getContentResolver().openInputStream(uri)){if(name.endsWith(".xlsx"))return readXlsx(in);return readCsv(in);}}
    private static JSONObject readCsv(InputStream in)throws Exception{BufferedReader reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8));List<List<String>> rows=new ArrayList<>();String line;char separator=',';boolean first=true;while((line=reader.readLine())!=null){if(first){line=line.replace("\uFEFF","");separator=chooseSeparator(line);first=false;}if(!line.trim().isEmpty())rows.add(parseCsvLine(line,separator));}return toDevices(rows);}
    private static char chooseSeparator(String s){int sem=count(s,';'),tab=count(s,'\t'),comma=count(s,',');return tab>sem&&tab>comma?'\t':sem>=comma?';':',';}
    private static int count(String s,char c){int n=0;for(int i=0;i<s.length();i++)if(s.charAt(i)==c)n++;return n;}
    private static List<String> parseCsvLine(String line,char separator){List<String> out=new ArrayList<>();StringBuilder cell=new StringBuilder();boolean quoted=false;for(int i=0;i<line.length();i++){char c=line.charAt(i);if(c=='"'){if(quoted&&i+1<line.length()&&line.charAt(i+1)=='"'){cell.append('"');i++;}else quoted=!quoted;}else if(c==separator&&!quoted){out.add(cell.toString().trim());cell.setLength(0);}else cell.append(c);}out.add(cell.toString().trim());return out;}
    private static JSONObject readXlsx(InputStream in)throws Exception{byte[] shared=null,sheet=null;try(ZipInputStream zip=new ZipInputStream(in)){ZipEntry entry;while((entry=zip.getNextEntry())!=null){if(entry.getName().equals("xl/sharedStrings.xml"))shared=bytes(zip);else if(entry.getName().equals("xl/worksheets/sheet1.xml"))sheet=bytes(zip);}}if(sheet==null)throw new Exception("В XLSX не найден первый лист");List<String> strings=shared==null?new ArrayList<>():readShared(shared);return toDevices(readSheet(sheet,strings));}
    private static byte[] bytes(InputStream in)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;while((n=in.read(b))>0)out.write(b,0,n);return out.toByteArray();}
    private static List<String> readShared(byte[] xml)throws Exception{List<String> out=new ArrayList<>();XmlPullParser p=Xml.newPullParser();p.setInput(new ByteArrayInputStream(xml),"UTF-8");StringBuilder value=null;for(int e=p.getEventType();e!=XmlPullParser.END_DOCUMENT;e=p.next()){if(e==XmlPullParser.START_TAG&&p.getName().equals("si"))value=new StringBuilder();else if(e==XmlPullParser.START_TAG&&p.getName().equals("t")&&value!=null)value.append(p.nextText());else if(e==XmlPullParser.END_TAG&&p.getName().equals("si")){out.add(value==null?"":value.toString());value=null;}}return out;}
    private static List<List<String>> readSheet(byte[] xml,List<String> shared)throws Exception{List<List<String>> rows=new ArrayList<>();XmlPullParser p=Xml.newPullParser();p.setInput(new ByteArrayInputStream(xml),"UTF-8");List<String> row=null;String type=null;int column=0;for(int e=p.getEventType();e!=XmlPullParser.END_DOCUMENT;e=p.next()){if(e==XmlPullParser.START_TAG&&p.getName().equals("row"))row=new ArrayList<>();else if(e==XmlPullParser.START_TAG&&p.getName().equals("c")){type=p.getAttributeValue(null,"t");column=columnIndex(p.getAttributeValue(null,"r"));while(row!=null&&row.size()<=column)row.add("");}else if(e==XmlPullParser.START_TAG&&(p.getName().equals("v")||p.getName().equals("t"))&&row!=null){String v=p.nextText();if("s".equals(type)){int i=Integer.parseInt(v);v=i<shared.size()?shared.get(i):"";}row.set(column,v);}else if(e==XmlPullParser.END_TAG&&p.getName().equals("row")&&row!=null){rows.add(row);row=null;}}return rows;}
    private static int columnIndex(String ref){if(ref==null)return 0;int n=0;for(int i=0;i<ref.length()&&Character.isLetter(ref.charAt(i));i++)n=n*26+(Character.toUpperCase(ref.charAt(i))-'A'+1);return Math.max(0,n-1);}
    private static JSONObject toDevices(List<List<String>> rows)throws Exception{if(rows.size()<2)throw new Exception("Таблица не содержит строк данных");Map<String,Integer> headers=new HashMap<>();for(int i=0;i<rows.get(0).size();i++)headers.put(normalize(rows.get(0).get(i)),i);int ean=find(headers,"ean","штрихкод","barcode","gtin","кодean"),article=find(headers,"артикул","article","sku","кодтовара"),maker=find(headers,"производитель","бренд","manufacturer","brand"),model=find(headers,"модель","model","наименование","товар","name"),nominal=find(headers,"номинал","nominal","характеристика","rating"),type=find(headers,"тип","type","категория","category"),details=find(headers,"параметры","описание","details","description");if(ean<0)throw new Exception("Не найдена колонка EAN/Штрихкод");JSONObject devices=new JSONObject();for(int r=1;r<rows.size();r++){List<String> row=rows.get(r);String code=code(cell(row,ean));if(code.isEmpty())continue;String extra=cell(row,details);String art=cell(row,article);if(!art.isEmpty())extra="Артикул: "+art+(extra.isEmpty()?"":" · "+extra);JSONObject item=new JSONObject().put("type",cell(row,type)).put("maker",cell(row,maker)).put("model",cell(row,model)).put("nominal",cell(row,nominal)).put("details",extra);devices.put(code,item);}if(devices.length()==0)throw new Exception("Не найдено ни одной записи с EAN");return devices;}
    private static int find(Map<String,Integer> h,String... names){for(String n:names){Integer i=h.get(normalize(n));if(i!=null)return i;}return-1;}
    private static String normalize(String s){return s==null?"":s.toLowerCase(Locale.ROOT).replaceAll("[^a-zа-яё0-9]","");}
    private static String cell(List<String> row,int i){return i<0||i>=row.size()?"":row.get(i).trim();}
    private static String code(String value){String v=value.trim();try{if(v.matches("[-+]?\\d+(\\.\\d+)?[eE][-+]?\\d+"))v=new BigDecimal(v).toPlainString();if(v.endsWith(".0"))v=v.substring(0,v.length()-2);}catch(Exception ignored){}return v.replaceAll("\\s+","");}
}

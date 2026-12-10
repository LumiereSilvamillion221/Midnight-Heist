package com.rookwise.review.nat

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

val TH=mapOf("green" to Triple(Color(0xFFEEEED2),Color(0xFF769656),"Green"),"brown" to Triple(Color(0xFFF0D9B5),Color(0xFFB58863),"Brown"),
 "blue" to Triple(Color(0xFFDEE3E6),Color(0xFF8CA2AD),"Blue"),"purple" to Triple(Color(0xFFEFEFEF),Color(0xFF8877B7),"Purple"),"slate" to Triple(Color(0xFFD7DBE0),Color(0xFF5E6A7A),"Slate"))

private val OP=listOf(
 "e4|King’s Pawn Opening",
 "e4 e5|Open Game",
 "e4 e5 Nf3 Nc6 Bb5|Ruy Lopez",
 "e4 e5 Nf3 Nc6 Bc4|Italian Game",
 "e4 e5 Nf3 Nc6 Bc4 Bc5|Giuoco Piano",
 "e4 e5 Nf3 Nc6 d4|Scotch Game",
 "e4 e5 Nf3 Nc6 Nc3 Nf6|Four Knights Game",
 "e4 e5 Nf3 Nf6|Petrov’s Defense",
 "e4 e5 Nf3 d6|Philidor Defense",
 "e4 e5 f4|King’s Gambit",
 "e4 e5 Bc4|Bishop’s Opening",
 "e4 e5 Nc3|Vienna Game",
 "e4 e5 d4|Center Game",
 "e4 c5|Sicilian Defense",
 "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6|Sicilian: Najdorf",
 "e4 c5 Nf3 Nc6 d4 cxd4 Nxd4|Sicilian: Open",
 "e4 c5 Nf3 e6|Sicilian: French Variation",
 "e4 c5 c3|Sicilian: Alapin",
 "e4 e6|French Defense",
 "e4 e6 d4 d5 Nc3|French: Classical",
 "e4 e6 d4 d5 e5|French: Advance",
 "e4 c6|Caro-Kann Defense",
 "e4 c6 d4 d5 e5|Caro-Kann: Advance",
 "e4 c6 d4 d5 Nc3 dxe4 Nxe4|Caro-Kann: Classical",
 "e4 d5|Scandinavian Defense",
 "e4 d6|Pirc Defense",
 "e4 Nf6|Alekhine Defense",
 "e4 Nf6 e5 Nd5 d4 d6|Alekhine: Modern",
 "e4 g6|Modern Defense",
 "d4|Queen’s Pawn Opening",
 "d4 d5|Closed Game",
 "d4 d5 c4|Queen’s Gambit",
 "d4 d5 c4 e6|Queen’s Gambit Declined",
 "d4 d5 c4 dxc4|Queen’s Gambit Accepted",
 "d4 d5 c4 c6|Slav Defense",
 "d4 d5 Bf4|London System",
 "d4 Nf6 Bf4|London System",
 "d4 d5 Nf3 Nf6 Bf4|London System",
 "d4 d5 Nf3 Nf6 e3|Colle System",
 "d4 Nf6|Indian Defense",
 "d4 Nf6 c4 g6|King’s Indian Defense",
 "d4 Nf6 c4 e6 Nc3 Bb4|Nimzo-Indian Defense",
 "d4 Nf6 c4 e6 Nf3 b6|Queen’s Indian Defense",
 "d4 f5|Dutch Defense",
 "c4|English Opening",
 "Nf3|Réti Opening",
 "f4|Bird’s Opening",
 "b3|Nimzo-Larsen Attack",
 "g3|King’s Fianchetto Opening")

/** Returns (number of book plies, opening name). */
fun opening(sans:List<String>):Pair<Int,String>{
 var book=0;var name="";var nl=0
 for(e in OP){val i=e.indexOf('|');val m=e.substring(0,i).split(' ');val n=e.substring(i+1);var k=0
  while(k<m.size&&k<sans.size&&m[k]==sans[k])k++
  if(k>book)book=k
  if(k==m.size&&k>=nl){name=n;nl=k}}
 return book to name
}

object Cfg{
 private lateinit var sp:SharedPreferences
 var snd by mutableStateOf(true);var vol by mutableIntStateOf(70);var hap by mutableStateOf(true)
 var theme by mutableStateOf("green");var pieces by mutableStateOf("cburnett");var coords by mutableStateOf(true)
 var evalbar by mutableStateOf(true);var arrow by mutableStateOf("bad");var lines by mutableIntStateOf(2);var larrow by mutableStateOf(true);var speed by mutableIntStateOf(900);var engSel by mutableStateOf("sf")
 val builtin=EngCfg("sf","Stockfish 17 (built-in)",null);val engines=mutableStateListOf<EngCfg>()
 fun cur():EngCfg=if(engSel=="sf")builtin else engines.firstOrNull{it.id==engSel}?:builtin
 fun load(c:Context){sp=c.getSharedPreferences("rw",0)
  snd=sp.getBoolean("snd",true);vol=sp.getInt("vol",70);hap=sp.getBoolean("hap",true);theme=sp.getString("theme","green")!!;pieces=sp.getString("pieces","cburnett")!!
  coords=sp.getBoolean("coords",true);evalbar=sp.getBoolean("evalbar",true);arrow=sp.getString("arrow","bad")!!;lines=sp.getInt("lines",2);larrow=sp.getBoolean("larrow",true);speed=sp.getInt("speed",900);engSel=sp.getString("engsel","sf")!!
  builtin.lim=sp.getString("blim","depth")!!;builtin.v=sp.getInt("bval",sp.getInt("depth",12))
  engines.clear();try{val a=JSONArray(sp.getString("eng","[]"));for(i in 0 until a.length()){val o=a.getJSONObject(i);engines.add(EngCfg(o.getString("id"),o.getString("name"),o.getString("path"),o.getString("args"),o.getString("opts"),o.getString("lim"),o.getInt("v")))}}catch(_:Exception){}
  Lib.load(sp)}
 fun save(){sp.edit().putBoolean("snd",snd).putInt("vol",vol).putBoolean("hap",hap).putString("theme",theme).putString("pieces",pieces).putBoolean("coords",coords)
  .putBoolean("evalbar",evalbar).putString("arrow",arrow).putInt("lines",lines).putBoolean("larrow",larrow).putInt("speed",speed).putString("engsel",engSel).putString("blim",builtin.lim).putInt("bval",builtin.v)
  .putString("eng",JSONArray(engines.map{JSONObject().put("id",it.id).put("name",it.name).put("path",it.path).put("args",it.args).put("opts",it.opts).put("lim",it.lim).put("v",it.v)}).toString()).apply()}
 fun prefs()=sp
}

class EngCfg(val id:String,name:String,val path:String?,args:String="",opts:String="",lim:String="depth",v:Int=12){
 var name by mutableStateOf(name);var args by mutableStateOf(args);var opts by mutableStateOf(opts);var lim by mutableStateOf(lim);var v by mutableIntStateOf(v)
}

class Saved(val id:Long,val pgn:String,val title:String,val date:String,val an:String?)

object Lib{
 val items=mutableStateListOf<Saved>()
 fun enc(L:List<List<Line>>)=JSONArray(L.map{p->JSONArray(p.map{l->"${l.cp};${l.mate?:""};${l.pv.joinToString(" ")}"})}).toString()
 fun dec(s:String):List<List<Line>>{val a=JSONArray(s);return List(a.length()){i->val p=a.getJSONArray(i);List(p.length()){j->val t=p.getString(j).split(';');Line(t[0].toInt(),t[1].toIntOrNull(),t[2].split(' ').filter{it.isNotEmpty()})}}}
 fun load(sp:SharedPreferences){items.clear();try{val a=JSONArray(sp.getString("lib","[]"));for(i in 0 until a.length()){val o=a.getJSONObject(i);items.add(Saved(o.getLong("id"),o.getString("pgn"),o.getString("title"),o.getString("date"),o.optString("an").ifEmpty{null}))}}catch(_:Exception){}}
 private fun save(){val a=JSONArray();items.forEach{a.put(JSONObject().put("id",it.id).put("pgn",it.pgn).put("title",it.title).put("date",it.date).put("an",it.an?:""))};Cfg.prefs().edit().putString("lib",a.toString()).apply()}
 fun put(g:Game,L:List<List<Line>>?){
  val old=items.indexOfFirst{it.pgn==g.pgn};val e=Saved(if(old>=0)items[old].id else System.currentTimeMillis(),g.pgn,"${g.white} vs ${g.black}",java.time.LocalDate.now().toString(),L?.let{enc(it)}?:items.getOrNull(old)?.an)
  if(old>=0)items[old]=e else items.add(0,e);while(items.size>25)items.removeAt(items.size-1);save()}
 fun del(id:Long){items.removeAll{it.id==id};save()}
 fun clear(){items.clear();save()}
}

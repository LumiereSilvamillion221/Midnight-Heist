package com.rookwise.review.nat

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.kalab.chess.enginesupport.ChessEngine
import com.kalab.chess.enginesupport.ChessEngineResolver
import java.io.File
import kotlin.math.abs
import kotlin.math.max

fun launch(ctx:Context,c:EngCfg):Process{
 val path=c.path?:File(ctx.applicationInfo.nativeLibraryDir,"libstockfish.so").path
 val f=File(path);f.setExecutable(true,false)
 val cmd=arrayListOf(path);cmd.addAll(c.args.split(Regex("\\s+")).filter{it.isNotEmpty()})
 return ProcessBuilder(cmd).directory(f.parentFile).redirectErrorStream(true).start()
}
fun uciOpts(c:EngCfg,send:(String)->Unit){
 for(ln in c.opts.lines()){val m=Regex("^\\s*([^=]+?)\\s*=\\s*(.+?)\\s*$").find(ln)?:continue;send("setoption name ${m.groupValues[1]} value ${m.groupValues[2]}")}
 send("setoption name MultiPV value ${Cfg.lines}")
}
fun parseInfo(l:String,white:Boolean):Triple<Int,Line,Int>?{
 val t=l.split(' ');val si=t.indexOf("score");val pi=t.indexOf("pv");if(si<0||pi<0)return null
 val mp=t.indexOf("multipv").let{if(it<0)1 else t[it+1].toInt()};val d=t.indexOf("depth").let{if(it<0)0 else t[it+1].toInt()}
 val v=t[si+2].toInt();val sg=if(white)1 else -1;val pv=t.drop(pi+1).take(8)
 return Triple(mp,if(t[si+1]=="cp")Line(v*sg,null,pv) else Line(sg*(if(v>0)1 else -1)*(10000-abs(v)*10),sg*v,pv),d)
}

/** Continuous "go infinite" analysis of one position at a time; scores are from White's point of view. */
class Live(ctx:Context,private val c:EngCfg,private val upd:(String,Map<Int,Line>,Int)->Unit,private val fail:(String)->Unit){
 private val proc=launch(ctx,c);private val wr=proc.outputStream.bufferedWriter();private val rd=proc.inputStream.bufferedReader()
 @Volatile private var alive=true;private var ready=false;private var run=false;private var q:String?=null
 private var fen="";private var lines=HashMap<Int,Line>();private var depth=0;private var lastUi=0L
 private fun send(s:String){try{wr.write(s+"\n");wr.flush()}catch(_:Exception){}}
 private fun waitFor(tok:String){while(true){val l=rd.readLine()?:error("The engine process exited");if(l.startsWith(tok))return}}
 init{
  val th=Thread{try{
   send("uci");waitFor("uciok");uciOpts(c){send(it)};send("isready");waitFor("readyok");send("ucinewgame")
   synchronized(this){ready=true;if(q!=null&&!run)begin()}
   while(true){val l=rd.readLine()?:break;onLine(l)}
   if(alive)fail("The engine process exited")
  }catch(e:Exception){if(alive)fail(e.message?:"Engine failed")}}
  th.isDaemon=true;th.start()
 }
 @Synchronized fun search(f:String){if(!alive||(f==fen&&q==null))return;q=f;if(!ready)return;if(run)send("stop") else begin()}
 private fun begin(){
  val f=q?:return;q=null;fen=f;lines=HashMap();depth=0
  if(parseFen(f).legal().isEmpty()){run=false;upd(f,emptyMap(),0);return}
  run=true;send("position fen $f");send("go infinite");upd(f,emptyMap(),0)
 }
 @Synchronized private fun onLine(l:String){
  if(l.startsWith("info")&&" pv " in l){
   if(!run||"bound" in l)return
   val r=parseInfo(l,fen.split(' ')[1]=="w")?:return
   lines[r.first]=r.second;depth=max(depth,r.third)
   val now=System.currentTimeMillis();if(now-lastUi>150){lastUi=now;upd(fen,HashMap(lines),depth)}
  }else if(l.startsWith("bestmove")){run=false;upd(fen,HashMap(lines),depth);if(q!=null)begin()}
 }
 fun close(){alive=false;send("stop");send("quit");proc.destroy()}
}

fun importFile(ctx:Context,u:Uri,sub:String):Pair<String,File>{
 val name=ctx.contentResolver.query(u,null,null,null,null)?.use{c->val i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(c.moveToFirst()&&i>=0)c.getString(i) else null}?:"engine"
 val d=File(ctx.filesDir,"engines/$sub").apply{mkdirs()};val out=File(d,name.replace(Regex("[^A-Za-z0-9._-]"),"_"))
 ctx.contentResolver.openInputStream(u)!!.use{i->out.outputStream().use{o->i.copyTo(o)}}
 return name to out
}
fun listOex(ctx:Context):List<ChessEngine> = ChessEngineResolver(ctx).resolveEngines()
fun importOex(ctx:Context,e:ChessEngine):File = e.copyToFiles(ctx.contentResolver,File(ctx.filesDir,"engines/oex").apply{mkdirs()})

package com.rookwise.review.nat

import android.content.Context
import java.io.File
import kotlin.math.*

class Line(val cp:Int,val mate:Int?,val pv:List<String>)
fun fmt(l:Line):String=if(l.mate!=null)(if(l.cp>0)"+" else "-")+"M"+abs(l.mate) else (if(l.cp>0)"+" else if(l.cp<0)"−" else "")+String.format(java.util.Locale.US,"%.2f",abs(l.cp/100.0))

/** Talks UCI to the Stockfish binary shipped as libstockfish.so. Scores are returned from White's point of view. */
class Engine(ctx:Context){
 private val proc=ProcessBuilder(File(ctx.applicationInfo.nativeLibraryDir,"libstockfish.so").path).redirectErrorStream(true).start()
 private val rd=proc.inputStream.bufferedReader()
 private val wr=proc.outputStream.bufferedWriter()
 private fun send(s:String){wr.write(s+"\n");wr.flush()}
 private fun until(tok:String){while(true){val l=rd.readLine()?:error("Engine stopped");if(l.startsWith(tok))return}}
 init{send("uci");until("uciok");send("setoption name MultiPV value ${Cfg.lines}");send("setoption name Hash value 32");send("isready");until("readyok")}
 fun eval(fen:String,depth:Int=Cfg.depth):List<Line>{
  send("position fen $fen");send("go depth $depth")
  val white=fen.split(' ')[1]=="w";val best=sortedMapOf<Int,Line>()
  while(true){
   val l=rd.readLine()?:error("Engine stopped")
   if(l.startsWith("bestmove"))break
   if(!l.startsWith("info")||" score " !in l||" pv " !in l||"bound" in l)continue
   val t=l.split(' ');val mp=t.indexOf("multipv").let{if(it<0)1 else t[it+1].toInt()}
   val si=t.indexOf("score");val v=t[si+2].toInt()
   val sg=if(white)1 else -1;val pv=t.drop(t.indexOf("pv")+1).take(8)
   best[mp]=if(t[si+1]=="cp")Line(v*sg,null,pv) else Line(sg*(if(v>0)1 else -1)*(10000-abs(v)*10),sg*v,pv)
  }
  if(best.isEmpty())error("Engine returned no evaluation")
  return best.values.toList()
 }
 fun close(){runCatching{send("quit")};proc.destroy()}
}

fun wpm(cp:Int):Double=50+50*(2/(1+exp(-.00368208*cp))-1)

class MoveReview(val cls:String,val loss:Double,val best:String,val acc:Double)
class Review(val mv:List<MoveReview>,val accW:Double,val accB:Double,val evals:List<Int>,val an:List<List<Line>>,val opening:String)

private val V=intArrayOf(0,1,3,3,5,9,0)
private fun bal(p:Pos,white:Boolean):Int{var s=0;for(x in p.b)if(x!=0)s+=V[typ(x)]*(if(((x shr 3)==0)==white)1 else -1);return s}

fun analyse(e:Engine,p:Pos):List<Line>{
 if(p.legal().isEmpty())return listOf(if(p.inCheck())Line(if(p.wtm)-10000 else 10000,0,emptyList()) else Line(0,null,emptyList()))
 return e.eval(p.fen())
}

fun review(g:Game,L:List<List<Line>>):Review{
 val mv=ArrayList<MoveReview>();var prev=0.0;val(book,oname)=opening(g.sans)
 g.moves.forEachIndexed{i,m->
  val white=g.pos[i].wtm;val c=if(white)1 else -1;val A=L[i];val B=L[i+1]
  val wb=wpm(A[0].cp*c);val wa=wpm(B[0].cp*c);val loss=max(0.0,(wb-wa)/100)
  val isBest=m.uci==A[0].pv.firstOrNull()
  var cls=if(isBest||loss<.005)"best" else if(loss<=.02)"excellent" else if(loss<=.05)"good" else if(loss<=.1)"inaccuracy" else if(loss<=.2)"mistake" else "blunder"
  if(cls=="best"&&A.size>1&&wb-wpm(A[1].cp*c)>=15&&wb<95)cls="great"
  if((cls=="best"||cls=="excellent"||cls=="great")&&wa>=45){
   var q=g.pos[i+1]
   for(u in B[0].pv.take(4)){val nx=q.legal().firstOrNull{it.uci==u}?:break;q=q.make(nx)}
   if(bal(q,white)-bal(g.pos[i],white)<=-2)cls="brilliant"
  }
  if((cls=="inaccuracy"||cls=="mistake")&&prev>=.1)cls="miss"
  if(i<book)cls="book"
  prev=loss
  mv.add(MoveReview(cls,loss,A[0].pv.firstOrNull()?:"",max(0.0,min(100.0,103.1668*exp(-4.354*loss)-3.1669))))
 }
 fun acc(w:Boolean):Double{
  val a=mv.filterIndexed{i,_->g.pos[i].wtm==w}.map{it.acc};if(a.isEmpty())return 0.0
  return (a.average()+a.size/a.sumOf{1/max(it,1.0)})/2
 }
 return Review(mv,acc(true),acc(false),L.map{it[0].cp},L,oname)
}

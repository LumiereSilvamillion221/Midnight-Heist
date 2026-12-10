package com.rookwise.review.nat

const val START="rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
private val KN=arrayOf(intArrayOf(-2,-1),intArrayOf(-2,1),intArrayOf(-1,-2),intArrayOf(-1,2),intArrayOf(1,-2),intArrayOf(1,2),intArrayOf(2,-1),intArrayOf(2,1))
private val DG=arrayOf(intArrayOf(-1,-1),intArrayOf(-1,1),intArrayOf(1,-1),intArrayOf(1,1))
private val OR=arrayOf(intArrayOf(-1,0),intArrayOf(1,0),intArrayOf(0,-1),intArrayOf(0,1))
fun typ(p:Int)=p and 7
fun sqn(s:Int)="${'a'+s%8}${8-s/8}"

class Mv(val from:Int,val to:Int,val promo:Int=0,val flag:Int=0){
 val uci:String get()=sqn(from)+sqn(to)+(if(promo!=0)"??nbrq"[promo].toString() else "")
}

/** Squares 0..63 run a8..h1. Pieces: 1 P,2 N,3 B,4 R,5 Q,6 K; +8 for black. */
class Pos(val b:IntArray,val wtm:Boolean,val castle:Int,val ep:Int,val half:Int,val full:Int){
 fun att(s:Int,by:Int):Boolean{
  val r=s/8;val c=s%8;val hi=by shl 3
  val pr=if(by==0)r+1 else r-1
  if(pr in 0..7){if(c>0&&b[pr*8+c-1]==(1 or hi))return true;if(c<7&&b[pr*8+c+1]==(1 or hi))return true}
  for(d in KN){val rr=r+d[0];val cc=c+d[1];if(rr in 0..7&&cc in 0..7&&b[rr*8+cc]==(2 or hi))return true}
  for(dr in -1..1)for(dc in -1..1){if(dr==0&&dc==0)continue;val rr=r+dr;val cc=c+dc;if(rr in 0..7&&cc in 0..7&&b[rr*8+cc]==(6 or hi))return true}
  for(k in 0..1)for(d in if(k==0)DG else OR){
   var rr=r+d[0];var cc=c+d[1]
   while(rr in 0..7&&cc in 0..7){val p=b[rr*8+cc];if(p!=0){if(p==(5 or hi)||p==((if(k==0)3 else 4) or hi))return true;break};rr+=d[0];cc+=d[1]}
  }
  return false
 }
 fun inCheck():Boolean=att(b.indexOf(if(wtm)6 else 14),if(wtm)1 else 0)
 private fun pseudo():List<Mv>{
  val o=ArrayList<Mv>(48);val me=if(wtm)0 else 1
  fun add(f:Int,t:Int,pr:Boolean){if(pr)for(q in 5 downTo 2)o.add(Mv(f,t,q)) else o.add(Mv(f,t))}
  for(s in 0..63){
   val p=b[s];if(p==0||(p shr 3)!=me)continue;val r=s/8;val c=s%8
   when(typ(p)){
    1->{val dr=if(wtm)-1 else 1;val st=if(wtm)6 else 1;val last=if(wtm)0 else 7;val r1=r+dr
     if(r1 in 0..7){
      if(b[r1*8+c]==0){add(s,r1*8+c,r1==last);if(r==st&&b[(r+2*dr)*8+c]==0)o.add(Mv(s,(r+2*dr)*8+c))}
      for(dc in intArrayOf(-1,1)){val c1=c+dc;if(c1 !in 0..7)continue;val t=r1*8+c1
       if(b[t]!=0&&(b[t] shr 3)!=me)add(s,t,r1==last) else if(t==ep)o.add(Mv(s,t,0,1))}
     }}
    2->for(d in KN){val rr=r+d[0];val cc=c+d[1];if(rr in 0..7&&cc in 0..7){val t=b[rr*8+cc];if(t==0||(t shr 3)!=me)o.add(Mv(s,rr*8+cc))}}
    6->{
     for(dr in -1..1)for(dc in -1..1){if(dr==0&&dc==0)continue;val rr=r+dr;val cc=c+dc;if(rr in 0..7&&cc in 0..7){val t=b[rr*8+cc];if(t==0||(t shr 3)!=me)o.add(Mv(s,rr*8+cc))}}
     val base=if(wtm)56 else 0;val ks=if(wtm)1 else 4;val qs=if(wtm)2 else 8
     if(s==base+4&&!att(s,1-me)){
      if((castle and ks)!=0&&b[base+5]==0&&b[base+6]==0&&!att(base+5,1-me))o.add(Mv(s,base+6,0,2))
      if((castle and qs)!=0&&b[base+3]==0&&b[base+2]==0&&b[base+1]==0&&!att(base+3,1-me))o.add(Mv(s,base+2,0,3))
     }}
    else->for(d in when(typ(p)){3->DG;4->OR;else->DG+OR}){
     var rr=r+d[0];var cc=c+d[1]
     while(rr in 0..7&&cc in 0..7){val t=b[rr*8+cc];if(t==0)o.add(Mv(s,rr*8+cc)) else{if((t shr 3)!=me)o.add(Mv(s,rr*8+cc));break};rr+=d[0];cc+=d[1]}
    }
   }
  }
  return o
 }
 fun legal():List<Mv> =pseudo().filter{m->val n=make(m);!n.att(n.b.indexOf(if(wtm)6 else 14),if(wtm)1 else 0)}
 fun make(m:Mv):Pos{
  val n=b.clone();val p=n[m.from];val t=typ(p);val cap=n[m.to]!=0
  n[m.to]=if(m.promo!=0)(m.promo or (p and 8)) else p;n[m.from]=0
  if(m.flag==1)n[m.to+(if(wtm)8 else -8)]=0
  if(m.flag==2){val r=m.from/8*8;n[r+5]=n[r+7];n[r+7]=0}
  if(m.flag==3){val r=m.from/8*8;n[r+3]=n[r];n[r]=0}
  var cs=castle
  if(t==6)cs=cs and (if(wtm)12 else 3)
  for(sq in intArrayOf(m.from,m.to))when(sq){63->cs=cs and 1.inv();56->cs=cs and 2.inv();7->cs=cs and 4.inv();0->cs=cs and 8.inv()}
  val ep2=if(t==1&&Math.abs(m.to-m.from)==16)(m.from+m.to)/2 else -1
  return Pos(n,!wtm,cs,ep2,if(t==1||cap)0 else half+1,full+(if(wtm)0 else 1))
 }
 fun san(m:Mv,lm:List<Mv> = legal()):String{
  val p=b[m.from];val t=typ(p);val sb=StringBuilder()
  if(m.flag==2)sb.append("O-O") else if(m.flag==3)sb.append("O-O-O") else{
   val cap=b[m.to]!=0||m.flag==1
   if(t==1){if(cap)sb.append('a'+m.from%8).append('x');sb.append(sqn(m.to));if(m.promo!=0)sb.append('=').append("??NBRQ"[m.promo])}
   else{
    sb.append("?PNBRQK"[t])
    val oth=lm.filter{it.to==m.to&&b[it.from]==p&&it.from!=m.from}
    if(oth.isNotEmpty()){
     if(oth.none{it.from%8==m.from%8})sb.append('a'+m.from%8)
     else if(oth.none{it.from/8==m.from/8})sb.append('8'-m.from/8)
     else sb.append(sqn(m.from))
    }
    if(cap)sb.append('x');sb.append(sqn(m.to))
   }
  }
  val n=make(m);if(n.inCheck())sb.append(if(n.legal().isEmpty())'#' else '+')
  return sb.toString()
 }
 fun fen():String{
  val sb=StringBuilder()
  for(r in 0..7){var e=0
   for(c in 0..7){val p=b[r*8+c];if(p==0)e++ else{if(e>0){sb.append(e);e=0};val ch="PNBRQK"[typ(p)-1];sb.append(if(p>=8)ch.lowercaseChar() else ch)}}
   if(e>0)sb.append(e);if(r<7)sb.append('/')}
  val cs=(if(castle and 1!=0)"K" else "")+(if(castle and 2!=0)"Q" else "")+(if(castle and 4!=0)"k" else "")+(if(castle and 8!=0)"q" else "")
  return sb.append(if(wtm)" w " else " b ").append(cs.ifEmpty{"-"}).append(' ').append(if(ep<0)"-" else sqn(ep)).append(' ').append(half).append(' ').append(full).toString()
 }
}

fun parseFen(f:String):Pos{
 val t=f.trim().split(Regex("\\s+"));val b=IntArray(64);var i=0
 for(ch in t[0]){
  if(ch=='/')continue
  if(ch.isDigit())i+=ch-'0' else{val ty="pnbrqk".indexOf(ch.lowercaseChar())+1;b[i++]=if(ch.isUpperCase())ty else ty or 8}
 }
 val cs=t.getOrElse(2){"-"};var c=0
 if('K' in cs)c=c or 1;if('Q' in cs)c=c or 2;if('k' in cs)c=c or 4;if('q' in cs)c=c or 8
 val e=t.getOrElse(3){"-"};val ep=if(e=="-")-1 else (e[0]-'a')+(8-(e[1]-'0'))*8
 return Pos(b,t.getOrElse(1){"w"}=="w",c,ep,t.getOrElse(4){"0"}.toIntOrNull()?:0,t.getOrElse(5){"1"}.toIntOrNull()?:1)
}

class Game(val white:String,val black:String,val result:String,val moves:List<Mv>,val sans:List<String>,val pos:List<Pos>,val ids:List<IntArray>,val pgn:String)

private fun moveIds(prev:IntArray,m:Mv,wtm:Boolean):IntArray{
 val n=prev.clone();val id=n[m.from];n[m.from]=0
 if(m.flag==1)n[m.to+(if(wtm)8 else -8)]=0
 n[m.to]=id
 if(m.flag==2){val r=m.from/8*8;n[r+5]=n[r+7];n[r+7]=0}
 if(m.flag==3){val r=m.from/8*8;n[r+3]=n[r];n[r]=0}
 return n
}

fun parsePgn(src:String):Game{
 val tags=Regex("\\[(\\w+)\\s+\"([^\"]*)\"\\]").findAll(src).associate{it.groupValues[1] to it.groupValues[2]}
 var t=src.replace(Regex("\\[[^\\]]*\\]")," ").replace(Regex("\\{[^}]*\\}")," ").replace(Regex(";[^\\n]*")," ")
 var prev:String
 do{prev=t;t=t.replace(Regex("\\([^()]*\\)")," ")}while(t!=prev)
 t=t.replace(Regex("\\$\\d+")," ").replace(Regex("\\d+\\.+")," ")
 var p=parseFen(tags["FEN"]?:START)
 val ms=ArrayList<Mv>();val sans=ArrayList<String>();val pos=arrayListOf(p)
 val ids=arrayListOf(IntArray(64){if(p.b[it]!=0)it+1 else 0})
 var res=tags["Result"]?:"*"
 for(tok in t.split(Regex("\\s+")).filter{it.isNotEmpty()}){
  if(tok=="1-0"||tok=="0-1"||tok=="1/2-1/2"||tok=="*"){res=tok;continue}
  val want=tok.replace('0','O').trimEnd('+','#','!','?')
  val lm=p.legal()
  val m=lm.firstOrNull{p.san(it,lm).trimEnd('+','#')==want}?:throw IllegalArgumentException("Illegal move \"$tok\" after ${ms.size} plies")
  sans.add(p.san(m,lm));ids.add(moveIds(ids.last(),m,p.wtm));p=p.make(m);ms.add(m);pos.add(p)
 }
 if(ms.isEmpty())throw IllegalArgumentException("No moves found in that text")
 return Game(tags["White"]?:"White",tags["Black"]?:"Black",res,ms,sans,pos,ids,src)
}

fun pvText(p0:Pos,pv:List<String>):String{
 var p=p0;val o=ArrayList<String>();var first=true
 for(u in pv.take(8)){val lm=p.legal();val m=lm.firstOrNull{it.uci==u}?:break;val sn=p.san(m,lm)
  o.add(if(p.wtm)"${p.full}. $sn" else if(first)"${p.full}… $sn" else sn);first=false;p=p.make(m)}
 return o.joinToString(" ")
}

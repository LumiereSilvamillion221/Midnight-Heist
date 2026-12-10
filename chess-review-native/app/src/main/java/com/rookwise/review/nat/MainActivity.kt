package com.rookwise.review.nat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import dev.chrisbanes.haze.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kalab.chess.enginesupport.ChessEngine
import java.io.File
import kotlin.concurrent.thread
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import kotlinx.coroutines.*
import kotlin.math.*

data class Var(val base:Int,val moves:List<Mv>,val sans:List<String>,val pos:List<Pos>,val ids:List<IntArray>,val i:Int)
class LiveView(val fen:String,val lines:Map<Int,Line>,val depth:Int)
object S{
 var game by mutableStateOf<Game?>(null);var ply by mutableIntStateOf(0);var rev by mutableStateOf<Review?>(null)
 var busy by mutableStateOf(false);var prog by mutableFloatStateOf(0f);var err by mutableStateOf<String?>(null);var flip by mutableStateOf(false)
 var v by mutableStateOf<Var?>(null);var am by mutableStateOf(false);var sel by mutableIntStateOf(-1);var promo by mutableStateOf<Pair<Int,Int>?>(null)
 var lv by mutableStateOf<LiveView?>(null);var playing by mutableStateOf(false);var noAnim by mutableStateOf(false)
 fun pos(g:Game):Pos{val x=v;return if(x!=null)x.pos[x.i] else g.pos[ply]}
 fun ids(g:Game):IntArray{val x=v;return if(x!=null)x.ids[x.i] else g.ids[ply]}
 fun last(g:Game):Mv?{val x=v;return if(x!=null)(if(x.i>0)x.moves[x.i-1] else null) else if(ply>0)g.moves[ply-1] else null}
}

val CL=mapOf("brilliant" to Triple("!!",0xFF1BACA6,"Brilliant"),"great" to Triple("!",0xFF5C8BB0,"Great"),"best" to Triple("★",0xFF96BC4B,"Best"),
 "excellent" to Triple("+",0xFF96BC4B,"Excellent"),"good" to Triple("✓",0xFFA3B18A,"Good"),"inaccuracy" to Triple("?!",0xFFF7C631,"Inaccuracy"),
 "mistake" to Triple("?",0xFFE58F2A,"Mistake"),"blunder" to Triple("??",0xFFCA3431,"Blunder"),"miss" to Triple("✗",0xFFFF7769,"Miss"),"book" to Triple("b",0xFFA88865,"Book"))
val LocalHaze=compositionLocalOf<HazeState>{error("no haze")}
val MUTED=Color(0xA6D6E2FC)
const val SAMPLE="[White \"Paul Morphy\"]\n[Black \"Duke of Brunswick & Count Isouard\"]\n\n1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8# 1-0"

@Composable fun Modifier.glass(r:Dp=24.dp):Modifier{val s=RoundedCornerShape(r);val hz=LocalHaze.current
 return clip(s).hazeEffect(hz){blurRadius=22.dp;noiseFactor=0f;tints=listOf(HazeTint(Color(0x1AFFFFFF)))}
  .background(Brush.linearGradient(listOf(Color(0x2BFFFFFF),Color(0x0DFFFFFF),Color(0x17FFFFFF))))
  .border(1.dp,Brush.linearGradient(listOf(Color(0xCCFFFFFF),Color(0x1AFFFFFF),Color(0x08FFFFFF),Color(0x73FFFFFF))),s)}

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);Cfg.load(this);Sfx.init(this);enableEdgeToEdge();setContent{App()}}
}

@Composable fun Aurora(){
 val p by rememberInfiniteTransition(label="aurora").animateFloat(0f,1f,infiniteRepeatable(tween(30000,easing=LinearEasing),RepeatMode.Reverse),label="p")
 Canvas(Modifier.fillMaxSize().hazeSource(LocalHaze.current).background(Color(0xFF0B1326))){
  fun blob(c:Color,cx:Float,cy:Float,r:Float)=drawCircle(Brush.radialGradient(listOf(c,Color.Transparent),Offset(cx,cy),r),r,Offset(cx,cy))
  val w=size.width;val h=size.height
  blob(Color(0xBF19C3B1),w*(.1f+.3f*p),h*(.1f+.1f*p),w*.9f)
  blob(Color(0xB87357FF),w*(.9f-.3f*p),h*(.45f+.1f*p),w*.95f)
  blob(Color(0x8C81B64C),w*(.2f+.2f*p),h*(.95f-.15f*p),w*.9f)
  blob(Color(0x6BFF5FA2),w*(.85f-.1f*p),h*(.9f-.1f*p),w*.6f)
 }
}

@Composable fun GBtn(t:String,pri:Boolean=false,mod:Modifier=Modifier,on:()->Unit){
 val src=remember{MutableInteractionSource()};val pr by src.collectIsPressedAsState()
 val sc by animateFloatAsState(if(pr).94f else 1f,spring(.45f,500f),label="b");val hf=LocalHapticFeedback.current;val sh=RoundedCornerShape(16.dp)
 Box(mod.scale(sc).clip(sh).background(if(pri)Brush.verticalGradient(listOf(Color(0xFFBFF07F),Color(0xFF78C23A))) else Brush.verticalGradient(listOf(Color(0x38FFFFFF),Color(0x12FFFFFF))))
  .border(1.dp,Color(if(pri)0x99FFFFFF else 0x33FFFFFF),sh).clickable(src,null){hf.performHapticFeedback(HapticFeedbackType.LongPress);on()}.padding(horizontal=18.dp,vertical=12.dp),contentAlignment=Alignment.Center){
  Text(t,color=if(pri)Color(0xFF0D1D07) else Color.White,fontWeight=FontWeight.Bold)}
}

@Composable fun EvalBar(l:Line?,flip:Boolean,mod:Modifier){
 val cp=l?.cp?:0;val lw=wpm(cp)>=50;val lead=lw!=flip
 val f by animateFloatAsState((wpm(cp)/100).toFloat(),spring(.55f,120f),label="e")
 val ph by rememberInfiniteTransition(label="w").animateFloat(0f,(2*PI).toFloat(),infiniteRepeatable(tween(2600,easing=LinearEasing)),label="ph")
 Box(mod.clip(RoundedCornerShape(14.dp)).background(Color(0x8C060C1E))){
  Canvas(Modifier.fillMaxSize()){
   val fr=f.coerceIn(0f,1f);val a=2.5.dp.toPx();val surf=if(!flip)size.height*(1-fr) else size.height*fr;val path=Path()
   if(!flip)path.moveTo(0f,size.height) else path.moveTo(0f,0f)
   for(i in 0..24)path.lineTo(size.width*i/24,surf+sin(ph+i*.5f)*a)
   if(!flip)path.lineTo(size.width,size.height) else path.lineTo(size.width,0f)
   path.close();drawPath(path,Brush.horizontalGradient(listOf(Color(0xFFE1ECFF),Color(0xFFF6FAFF),Color(0xFFE1ECFF))))
  }
  if(l!=null)Text(fmt(l).replace("+","").replace("−","-"),Modifier.align(if(lead)Alignment.BottomCenter else Alignment.TopCenter).padding(vertical=4.dp),color=if(lw)Color(0xFF222222) else Color(0xFFEEEEEE),fontSize=9.sp,fontWeight=FontWeight.ExtraBold,maxLines=1)
 }
}

@Composable fun BoardView(pos:Pos,ids:IntArray,last:Mv?,flip:Boolean,loader:ImageLoader,r0:MoveReview?,larrow:String?,sel:Int,dests:Set<Int>,promo:Boolean,inter:Boolean,snap:Boolean,mod:Modifier,
 onSwipe:(Int)->Unit,onTap:(Int)->Unit,onPick:(Int)->Unit,onDrop:(Int,Int)->Unit,onPromo:(Int)->Unit){
 val th=TH[Cfg.theme]?:TH.getValue("green");val tm=rememberTextMeasurer();val bm=r0?.let{CL[it.cls]}
 val bad=setOf("inaccuracy","mistake","miss","blunder")
 val ar=larrow?:r0?.best?.takeIf{it.length>=4&&r0.cls in (if(Cfg.arrow=="all")bad+setOf("excellent","good") else if(Cfg.arrow=="bad")bad else emptySet())}
 val arCol=if(larrow!=null)Color(0xD93B82F6) else Color(0xD981B64C)
 var df by remember{mutableIntStateOf(-1)};var dp by remember{mutableStateOf<Offset?>(null)}
 fun sqAt(o:Offset,w:Float):Int?{val dc=(o.x/w).toInt();val dr=(o.y/w).toInt();if(o.x<0||o.y<0||dc>7||dr>7)return null;return (if(flip)7-dr else dr)*8+(if(flip)7-dc else dc)}
 val mine={s:Int->pos.b[s]!=0&&((pos.b[s] shr 3)==0)==pos.wtm}
 val gm=if(inter)Modifier.pointerInput(pos,flip){detectTapGestures{o->sqAt(o,size.width/8f)?.let(onTap)}}
  .pointerInput(pos,flip){detectDragGestures(
   onDragStart={o->val s=sqAt(o,size.width/8f);if(s!=null&&mine(s)){df=s;dp=o;onPick(s)}},
   onDragEnd={val t=dp?.let{sqAt(it,size.width/8f)};val f=df;df=-1;dp=null;if(f>=0&&t!=null&&t!=f)onDrop(f,t)},
   onDragCancel={df=-1;dp=null},onDrag={ch,_->if(df>=0)dp=ch.position})}
  else Modifier.pointerInput(pos){var acc=0f;detectHorizontalDragGestures(onDragStart={acc=0f},onDragEnd={if(acc<-80)onSwipe(1) else if(acc>80)onSwipe(-1)}){_,d->acc+=d}}
 BoxWithConstraints(mod.clip(RoundedCornerShape(18.dp)).then(gm)){
  val sq=maxWidth/8;val px=constraints.maxWidth/8f
  Canvas(Modifier.fillMaxSize()){
   for(dr in 0..7)for(dc in 0..7){val r=if(flip)7-dr else dr;val c=if(flip)7-dc else dc;val s=r*8+c;val o=Offset(dc*px,dr*px);val light=(r+c)%2==0
    drawRect(if(light)th.first else th.second,o,Size(px,px))
    if((last!=null&&(s==last.from||s==last.to))||s==sel)drawRect(Color(0x998CE8FF),o,Size(px,px))
    if(Cfg.coords){val st=TextStyle(color=if(light)th.second else th.first,fontSize=(px*.2f).toSp(),fontWeight=FontWeight.Bold)
     if(dc==0)drawText(tm.measure("${8-r}",st),topLeft=o+Offset(px*.05f,px*.02f))
     if(dr==7){val t=tm.measure("${'a'+c}",st);drawText(t,topLeft=o+Offset(px*.95f-t.size.width,px*.98f-t.size.height))}}}
  }
  for(s in 0..63){
   val id=ids[s];if(id==0)continue
   key(id){
    val c=s%8;val r=s/8;val tx=(if(flip)7-c else c)*px;val ty=(if(flip)7-r else r)*px
    val o by animateOffsetAsState(Offset(tx,ty),if(snap)snap<Offset>() else spring<Offset>(.75f,420f),label="piece")
    val pc=pos.b[s];val code="${if(pc<8)'w' else 'b'}${"?PNBRQK"[typ(pc)]}"
    AsyncImage("file:///android_asset/pieces/${Cfg.pieces}/$code.svg",null,loader,Modifier.offset{IntOffset(o.x.roundToInt(),o.y.roundToInt())}.size(sq).alpha(if(df==s).3f else 1f).zIndex(if(abs(o.x-tx)+abs(o.y-ty)>1f)1f else 0f))
   }
  }
  val d=dp
  if(df>=0&&d!=null){val pc=pos.b[df];val code="${if(pc<8)'w' else 'b'}${"?PNBRQK"[typ(pc)]}"
   AsyncImage("file:///android_asset/pieces/${Cfg.pieces}/$code.svg",null,loader,Modifier.offset{IntOffset((d.x-px*.575f).roundToInt(),(d.y-px*.575f).roundToInt())}.size(sq*1.15f).zIndex(3f))}
  Canvas(Modifier.fillMaxSize()){
   fun pt(u:String):Offset{val f=u[0]-'a';val r=8-(u[1]-'0');return Offset(((if(flip)7-f else f)+.5f)*px,((if(flip)7-r else r)+.5f)*px)}
   for(s in dests){val r=s/8;val c=s%8;val ctr=Offset(((if(flip)7-c else c)+.5f)*px,((if(flip)7-r else r)+.5f)*px)
    if(pos.b[s]!=0)drawCircle(Color(0x47051028),px*.45f,ctr,style=Stroke(px*.09f)) else drawCircle(Color(0x47051028),px*.15f,ctr)}
   if(ar!=null&&ar.length>=4){val a=pt(ar.substring(0,2));val b=pt(ar.substring(2,4));val dd=(b-a).getDistance().coerceAtLeast(1f);val ux=(b.x-a.x)/dd;val uy=(b.y-a.y)/dd
    val bx=b.x-ux*px*.38f;val by=b.y-uy*px*.38f
    drawLine(arCol,a,Offset(bx,by),px*.17f,StrokeCap.Round)
    val hp=Path();hp.moveTo(b.x,b.y);hp.lineTo(bx-uy*px*.24f,by+ux*px*.24f);hp.lineTo(bx+uy*px*.24f,by-ux*px*.24f);hp.close();drawPath(hp,arCol)}
   if(bm!=null&&last!=null){val c=pt(sqn(last.to));val ctr=Offset(c.x+px*.36f,c.y-px*.36f)
    drawCircle(Color(bm.second),px*.2f,ctr);drawCircle(Color.White.copy(alpha=.75f),px*.2f,ctr,style=Stroke(px*.03f))
    val t=tm.measure(bm.first,TextStyle(color=Color.White,fontSize=(px*.2f).toSp(),fontWeight=FontWeight.ExtraBold))
    drawText(t,topLeft=ctr-Offset(t.size.width/2f,t.size.height/2f))}
   drawRect(Brush.linearGradient(listOf(Color(0x52FFFFFF),Color.Transparent,Color.Transparent,Color(0x1FFFFFFF))),size=size)
  }
  if(promo)Row(Modifier.align(Alignment.Center).fillMaxWidth(.76f).zIndex(6f).clip(RoundedCornerShape(22.dp)).background(Color(0xE6F0F6FF)).padding(5.dp)){
   for(q in listOf(5,2,4,3))AsyncImage("file:///android_asset/pieces/${Cfg.pieces}/${if(pos.wtm)'w' else 'b'}${"?PNBRQK"[q]}.svg",null,loader,Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).clickable{onPromo(q)})}
 }
}

@Composable fun Dock(items:List<Pair<String,()->Unit>>){
 val hf=LocalHapticFeedback.current
 Row(Modifier.fillMaxWidth().glass(26.dp).padding(6.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
  for((l,act) in items){
   val src=remember{MutableInteractionSource()};val pr by src.collectIsPressedAsState()
   val sc by animateFloatAsState(if(pr).88f else 1f,spring(.45f,500f),label="d")
   Box(Modifier.weight(1f).height(48.dp).scale(sc).clip(RoundedCornerShape(20.dp)).clickable(src,null){hf.performHapticFeedback(HapticFeedbackType.TextHandleMove);act()},contentAlignment=Alignment.Center){
    Text(l,fontSize=22.sp,fontWeight=FontWeight.Bold,color=Color.White)}
  }
 }
}

@Composable fun Coach(g:Game,rv:Review?,ply:Int,v:Var?,lvl:Line?){
 AnimatedContent(if(v!=null)-1000-v.i else ply,transitionSpec={(fadeIn(tween(220))+slideInHorizontally(tween(260)){it/8}) togetherWith fadeOut(tween(120))},label="coach"){_->
  val m=if(v==null&&ply>0)rv?.mv?.get(ply-1) else null;val meta=m?.let{CL[it.cls]}
  Row(Modifier.fillMaxWidth().glass().padding(14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.size(40.dp).clip(CircleShape).background(Color(meta?.second?:0x33FFFFFF)),contentAlignment=Alignment.Center){Text(meta?.first?:"•",color=Color.White,fontWeight=FontWeight.ExtraBold)}
   Column{
    if(v!=null){Text(if(v.i>0)"${v.sans[v.i-1]} in your analysis line" else "Start of your analysis line",color=Color.White,fontSize=16.sp)
     if(lvl!=null)Text("Engine evaluation ${fmt(lvl)}",color=MUTED,fontSize=13.sp)}
    else{
     if(ply==0)Text("Starting position",color=Color.White,fontSize=16.sp)
     else Text("${g.sans[ply-1]} is ${if(meta!=null)"a ${meta.third.lowercase()} move" else "played"}",color=Color.White,fontSize=16.sp)
     if(m!=null&&m.cls!="best"&&m.cls!="great"&&m.cls!="brilliant"&&m.cls!="book"&&m.best.isNotEmpty())Text("Engine preferred ${m.best}",color=MUTED,fontSize=13.sp)
     else if(rv==null&&ply>0)Text("Run the review to rate each move",color=MUTED,fontSize=13.sp)}
   }
  }
 }
}

@Composable fun Graph(ev:List<Int>,ply:Int,mod:Modifier,go:(Int)->Unit){
 val n=(ev.size-1).coerceAtLeast(1);val cur by animateFloatAsState(ply.toFloat()/n,spring(1f,300f),label="g")
 Canvas(mod.clip(RoundedCornerShape(16.dp)).background(Color(0x72050A1C))
  .pointerInput(n){detectTapGestures{o->go((o.x/size.width*n).roundToInt().coerceIn(0,n))}}
  .pointerInput(n){detectHorizontalDragGestures{ch,_->go((ch.position.x/size.width*n).roundToInt().coerceIn(0,n))}}){
  val path=Path();path.moveTo(0f,size.height)
  ev.forEachIndexed{i,e->path.lineTo(size.width*i/n,size.height*(1-(wpm(e)/100).toFloat()))}
  path.lineTo(size.width*(ev.size-1)/n,size.height);path.close()
  drawPath(path,Brush.verticalGradient(listOf(Color(0xF2FFFFFF),Color(0x4DA9C8FF))))
  val x=size.width*cur;drawLine(Color(0xFFC9F690),Offset(x,6.dp.toPx()),Offset(x,size.height-6.dp.toPx()),3.dp.toPx(),StrokeCap.Round)
 }
}

@Composable fun Moves(g:Game,rv:Review?,ply:Int,go:(Int)->Unit){
 Column(Modifier.fillMaxWidth().glass().padding(12.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
  Text("Moves",color=MUTED,fontWeight=FontWeight.Bold,fontSize=14.sp,modifier=Modifier.padding(bottom=6.dp))
  for(row in 0 until (g.sans.size+1)/2){
   Row(verticalAlignment=Alignment.CenterVertically){
    Text("${row+1}",color=MUTED,modifier=Modifier.width(30.dp))
    for(k in 0..1){val i=row*2+k;if(i>=g.sans.size){Spacer(Modifier.weight(1f));continue}
     val on=ply==i+1;val bg by animateColorAsState(if(on)Color(0x4DFFFFFF) else Color.Transparent,label="m")
     val meta=rv?.mv?.get(i)?.let{CL[it.cls]}
     Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg).clickable{go(i+1)}.padding(horizontal=8.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
      if(meta!=null)Text(meta.first,color=Color(meta.second),fontWeight=FontWeight.ExtraBold,fontSize=12.sp,modifier=Modifier.padding(end=5.dp))
      Text(g.sans[i],color=Color.White,fontWeight=FontWeight.SemiBold)}
    }
   }
  }
 }
}

val SHEET=Color(0xF21A2444)
fun snd(ctx:Context,san:String){
 if(Cfg.snd)Sfx.play(when{'#' in san->"end";'+' in san->"check";san.startsWith("O-O")->"castle";'=' in san->"promote";'x' in san->"capture";else->"move"},Cfg.vol/100f)
 if(Cfg.hap)ctx.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(if('x' in san)24L else 10L,VibrationEffect.DEFAULT_AMPLITUDE))
}
fun openGame(g:Game,an:List<List<Line>>?){S.game=g;S.ply=0;S.v=null;S.sel=-1;S.promo=null;S.playing=false;S.rev=an?.let{review(g,it)};S.err=null}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ImportSheet(close:()->Unit){
 val ctx=LocalContext.current;var txt by remember{mutableStateOf("")};var msg by remember{mutableStateOf<String?>(null)};val clip=LocalClipboardManager.current
 fun load(t:String,an:String?=null){try{openGame(parsePgn(t),an?.let{Lib.dec(it)});if(Cfg.snd)Sfx.play("tick",Cfg.vol/100f);close()}catch(e:Exception){msg="Could not read that PGN: "+e.message}}
 val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->if(u!=null)try{load(ctx.contentResolver.openInputStream(u)!!.bufferedReader().readText())}catch(e:Exception){msg=e.message}}
 ModalBottomSheet(close,containerColor=SHEET){
  Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal=18.dp).padding(bottom=28.dp).navigationBarsPadding(),verticalArrangement=Arrangement.spacedBy(12.dp)){
   Text("Import a game",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.ExtraBold)
   OutlinedTextField(txt,{txt=it},Modifier.fillMaxWidth(),label={Text("Paste PGN")},minLines=5,maxLines=8)
   if(msg!=null)Text(msg!!,color=Color(0xFFFF8A7C))
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){GBtn("Load",true,Modifier.weight(1f)){load(txt)};GBtn("Paste"){clip.getText()?.text?.let{txt=it}}}
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){GBtn("Open .pgn",false,Modifier.weight(1f)){pick.launch(arrayOf("*/*"))};GBtn("Sample",false,Modifier.weight(1f)){txt=SAMPLE}}
   if(Lib.items.isNotEmpty()){
    Text("Saved games",color=Color(0xFFA9EB70),fontWeight=FontWeight.ExtraBold,fontSize=13.sp)
    for(x in Lib.items.toList())Row(Modifier.fillMaxWidth().clickable{load(x.pgn,x.an)}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
     Column(Modifier.weight(1f)){Text(x.title,color=Color.White,fontWeight=FontWeight.SemiBold);Text(x.date+(if(x.an!=null)" · reviewed" else ""),color=MUTED,fontSize=12.sp)}
     GBtn("✕"){Lib.del(x.id)}}
   }
  }
 }
}

@Composable fun SecT(t:String)=Text(t,color=Color(0xFFA9EB70),fontWeight=FontWeight.ExtraBold,fontSize=13.sp,modifier=Modifier.padding(top=10.dp))
@Composable fun SW(l:String,v:Boolean,on:(Boolean)->Unit){
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(l,color=Color.White,modifier=Modifier.weight(1f))
  Switch(v,{on(it);Cfg.save()},colors=SwitchDefaults.colors(checkedTrackColor=Color(0xFF78C23A),checkedThumbColor=Color.White))}
}
@Composable fun <T> Choice(l:String,opts:List<Pair<T,String>>,cur:T,on:(T)->Unit){
 Column(verticalArrangement=Arrangement.spacedBy(6.dp)){Text(l,color=Color.White)
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
   for((v,n) in opts){val sel=v==cur
    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if(sel)Color(0xFF78C23A) else Color(0x26FFFFFF)).clickable{on(v);Cfg.save()}.padding(horizontal=14.dp,vertical=8.dp)){
     Text(n,color=if(sel)Color(0xFF0D1D07) else Color.White,fontWeight=FontWeight.SemiBold,fontSize=13.sp)}}}}
}

@Composable fun EnginesSection(){
 val ctx=LocalContext.current;var msg by remember{mutableStateOf("")};var oex by remember{mutableStateOf<List<ChessEngine>>(emptyList())};val c=Cfg.cur()
 fun add(name:String,f:File){val e=EngCfg("n"+System.currentTimeMillis(),name.substringBeforeLast('.'),f.path);Cfg.engines.add(e);Cfg.engSel=e.id;Cfg.save();msg="Imported “${e.name}”. It is now the active engine. Run Review game to test it."}
 val pickEng=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->if(u!=null)thread{try{val(n,f)=importFile(ctx,u,"files");f.setExecutable(true,false);add(n,f)}catch(e:Exception){msg="Failed: "+e.message}}}
 val pickNet=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->if(u!=null)thread{try{
  val cur=Cfg.cur();if(cur.path==null){msg="Select or import a native engine first.";return@thread}
  val(n,f)=importFile(ctx,u,"files");if(Regex("(?i).*\\.(pb|gz|onnx|bin)$").matches(n))cur.args=(cur.args+" --weights="+f.path).trim() else cur.opts=(cur.opts+"\nEvalFile="+f.path).trim()
  Cfg.save();msg="Imported $n and added it to this engine’s settings."}catch(e:Exception){msg="Failed: "+e.message}}}
 SecT("Engines")
 for(e in listOf(Cfg.builtin)+Cfg.engines.toList())Row(Modifier.fillMaxWidth().clickable{Cfg.engSel=e.id;Cfg.save()}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
  Column(Modifier.weight(1f)){Text(e.name,color=Color.White,fontWeight=FontWeight.Bold);Text(if(e.path==null)"Runs natively inside the app" else "Native · ${e.path}",color=MUTED,fontSize=12.sp)}
  if(e.id==c.id)Text("✓ Active",color=Color(0xFF8FD14F),fontWeight=FontWeight.Bold)
  if(e.path!=null)GBtn("✕"){Cfg.engines.remove(e);if(Cfg.engSel==e.id)Cfg.engSel="sf";if(e.path.startsWith(File(ctx.filesDir,"engines").path))File(e.path).delete();Cfg.save()}}
 Choice("Limit per position",listOf("depth" to "Depth","nodes" to "Nodes","movetime" to "Time (ms)"),c.lim){c.lim=it}
 var t by remember(c.id){mutableStateOf(c.v.toString())}
 OutlinedTextField(t,{t=it;it.toIntOrNull()?.let{n->c.v=max(1,n);Cfg.save()}},Modifier.fillMaxWidth(),label={Text("Value (higher is slower, stronger)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
 if(c.path!=null){
  OutlinedTextField(c.name,{c.name=it;Cfg.save()},Modifier.fillMaxWidth(),label={Text("Name")},singleLine=true)
  OutlinedTextField(c.args,{c.args=it;Cfg.save()},Modifier.fillMaxWidth(),label={Text("Arguments, e.g. --weights=/path/net.pb.gz")})
  OutlinedTextField(c.opts,{c.opts=it;Cfg.save()},Modifier.fillMaxWidth(),label={Text("UCI options, one per line as Name=Value")},minLines=2)}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){GBtn("Import engine",false,Modifier.weight(1f)){pickEng.launch(arrayOf("*/*"))};GBtn("Network file",false,Modifier.weight(1f)){pickNet.launch(arrayOf("*/*"))}}
 GBtn("Find OEX engines",false,Modifier.fillMaxWidth()){oex=runCatching{listOex(ctx)}.getOrDefault(emptyList());msg=if(oex.isEmpty())"No OEX engine apps found. Install an OEX engine app (for example a Stockfish or Lc0 OEX app) and try again." else ""}
 for(e in oex)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
  Column(Modifier.weight(1f)){Text(e.name,color=Color.White);Text(e.packageName,color=MUTED,fontSize=12.sp)}
  GBtn("Import"){msg="Importing ${e.name}…";thread{try{val f=importOex(ctx,e);f.setExecutable(true,false);add(e.name,f)}catch(x:Exception){msg="Failed: "+x.message}}}}
 if(msg.isNotEmpty())Text(msg,color=MUTED,fontSize=13.sp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun SettingsSheet(close:()->Unit){
 ModalBottomSheet(close,containerColor=SHEET){
  Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal=18.dp).padding(bottom=28.dp).navigationBarsPadding(),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Text("Settings",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.ExtraBold)
   SecT("Sound & feel");SW("Sound effects",Cfg.snd){Cfg.snd=it};Text("Volume ${Cfg.vol}%",color=Color.White)
   Slider(Cfg.vol/100f,{Cfg.vol=(it*20).roundToInt()*5},onValueChangeFinished={Cfg.save();if(Cfg.snd)Sfx.play("tick",Cfg.vol/100f)});SW("Vibration on moves",Cfg.hap){Cfg.hap=it}
   Choice("Auto-play speed",listOf(600 to "Fast",900 to "Normal",1500 to "Slow",2200 to "Very slow"),Cfg.speed){Cfg.speed=it}
   SecT("Board");Choice("Board colors",TH.map{it.key to it.value.third},Cfg.theme){Cfg.theme=it};Choice("Piece set",listOf("cburnett" to "Classic","merida" to "Merida"),Cfg.pieces){Cfg.pieces=it}
   SW("Coordinates",Cfg.coords){Cfg.coords=it};SW("Evaluation bar",Cfg.evalbar){Cfg.evalbar=it};SW("Live analysis best-move arrow",Cfg.larrow){Cfg.larrow=it}
   Choice("Best-move arrow",listOf("bad" to "After mistakes","all" to "After any non-best move","off" to "Off"),Cfg.arrow){Cfg.arrow=it}
   SecT("Review");Choice("Engine lines shown",listOf(1,2,3).map{it to "$it"},Cfg.lines){Cfg.lines=it}
   EnginesSection()
   SecT("Data");GBtn("Delete saved games"){Lib.clear()}
  }
 }
}

@Composable fun App(){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();var sheet by remember{mutableIntStateOf(0)}
 val loader=remember{ImageLoader.Builder(ctx).components{add(SvgDecoder.Factory())}.build()};val hz=remember{HazeState()}
 val g=S.game;val rv=S.rev;val view=LocalView.current;val n=g?.moves?.size?:0
 LaunchedEffect(S.busy){view.keepScreenOn=S.busy}
 LaunchedEffect(S.noAnim){if(S.noAnim){delay(120);S.noAnim=false}}
 val lo=LocalLifecycleOwner.current
 DisposableEffect(lo){val ob=LifecycleEventObserver{_,e->if(e==Lifecycle.Event.ON_STOP)S.am=false};lo.lifecycle.addObserver(ob);onDispose{lo.lifecycle.removeObserver(ob)}}
 var live by remember{mutableStateOf<Live?>(null)}
 DisposableEffect(S.am,Cfg.engSel,Cfg.lines){
  if(!S.am){S.lv=null;onDispose{}}else{
   var l:Live?=null
   try{l=Live(ctx,Cfg.cur(),{f,ls,d->S.lv=LiveView(f,ls,d)},{m->S.err="Live analysis problem: $m";S.am=false})}catch(e:Throwable){S.err="Live analysis problem: ${e.message}";S.am=false}
   live=l;onDispose{l?.close();live=null;S.lv=null}}}
 val fen=if(g!=null)S.pos(g).fen() else ""
 LaunchedEffect(fen,live,S.am){if(S.am&&fen.isNotEmpty())live?.search(fen)}
 fun goTo(p:Int){S.playing=false;S.v=null;S.sel=-1;S.promo=null;S.ply=p.coerceIn(0,n)}
 fun step(d:Int){val game=g?:return;S.sel=-1;S.promo=null;val v=S.v
  if(v!=null){if(d<0){if(v.i>0)S.v=v.copy(i=v.i-1) else S.v=null}else if(v.i<v.moves.size){S.v=v.copy(i=v.i+1);snd(ctx,v.sans[v.i])}}
  else if(d<0)S.ply=max(0,S.ply-1) else if(S.ply<n){S.ply++;snd(ctx,game.sans[S.ply-1])}}
 LaunchedEffect(S.playing){while(S.playing){delay(Cfg.speed.toLong());if(!S.playing)break;if(S.v!=null||S.ply>=n){S.playing=false;break};step(1)}}
 fun playMove(m:Mv){val game=g?:return;S.playing=false;S.sel=-1;S.promo=null
  val v=S.v;val p=S.pos(game);val sn=p.san(m);val same={x:Mv->x.from==m.from&&x.to==m.to&&x.promo==m.promo}
  if(v==null){val nx=game.moves.getOrNull(S.ply);if(nx!=null&&same(nx)){S.ply++;snd(ctx,sn);return}
   S.v=Var(S.ply,listOf(m),listOf(sn),listOf(p,p.make(m)),listOf(game.ids[S.ply],moveIds(game.ids[S.ply],m,p.wtm)),1)}
  else{val nx=v.moves.getOrNull(v.i);if(nx!=null&&same(nx)){S.v=v.copy(i=v.i+1);snd(ctx,sn);return}
   val k=v.i;S.v=Var(v.base,v.moves.take(k)+m,v.sans.take(k)+sn,v.pos.take(k+1)+p.make(m),v.ids.take(k+1)+moveIds(v.ids[k],m,p.wtm),k+1)}
  snd(ctx,sn)}
 fun tryMove(from:Int,to:Int):Boolean{val game=g?:return false;val c=S.pos(game).legal().filter{it.from==from&&it.to==to};if(c.isEmpty())return false
  if(c.size>1){S.promo=from to to;S.sel=-1;return true};playMove(c[0]);return true}
 fun run(){val game=g?:return
  S.busy=true;S.prog=0f;S.err=null
  scope.launch{try{
   val L=withContext(Dispatchers.Default){val e=Engine(ctx);try{val out=ArrayList<List<Line>>()
    game.pos.forEachIndexed{i,p->out.add(analyse(e,p));S.prog=(i+1f)/game.pos.size};out}finally{e.close()}}
   S.rev=review(game,L);Lib.put(game,L);if(Cfg.snd)Sfx.play("done",Cfg.vol/100f)}catch(e:Throwable){S.err=e.message?:"Engine failed to start"}finally{S.busy=false}}}
 CompositionLocalProvider(LocalHaze provides hz){
 MaterialTheme(colorScheme=darkColorScheme()){
  Box(Modifier.fillMaxSize()){
   Aurora()
   Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    Row(Modifier.fillMaxWidth().glass(24.dp).padding(start=16.dp,end=8.dp,top=8.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Row(Modifier.weight(1f)){Text("Rook",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.ExtraBold);Text("wise",color=Color(0xFF8FD14F),fontSize=20.sp,fontWeight=FontWeight.ExtraBold)}
     GBtn("Settings"){sheet=2};GBtn("Import"){sheet=1}
    }
    if(g==null){
     Column(Modifier.fillMaxWidth().glass().padding(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
      Text("Review your games",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.ExtraBold)
      Text("Paste a PGN and Stockfish will rate every move, fully offline.",color=MUTED)
      GBtn("Import a game",true){sheet=1}
     }
    }else{
     val p=S.pos(g);val lv=S.lv;val lvOK=S.am&&lv!=null&&lv.fen==fen&&lv.lines.isNotEmpty()
     val dests=remember(S.sel,fen){if(S.sel>=0)p.legal().filter{it.from==S.sel}.map{it.to}.toSet() else emptySet()}
     val evalL=if(lvOK)lv!!.lines[1] else if(rv!=null&&S.v==null)rv.an[S.ply].firstOrNull() else null
     BoxWithConstraints(Modifier.fillMaxWidth().glass(28.dp).padding(8.dp)){
      val bar=if(Cfg.evalbar)32.dp else 0.dp;val s=maxWidth-bar
      Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
       if(Cfg.evalbar)EvalBar(evalL,S.flip,Modifier.width(24.dp).height(s))
       BoardView(p,S.ids(g),S.last(g),S.flip,loader,if(S.v==null&&S.ply>0)rv?.mv?.get(S.ply-1) else null,if(Cfg.larrow&&lvOK)lv!!.lines[1]?.pv?.firstOrNull() else null,
        S.sel,dests,S.promo!=null,S.am,S.noAnim,Modifier.size(s),{S.playing=false;step(it)},
        {sq->S.promo=null;if(!(S.sel>=0&&tryMove(S.sel,sq))){val pc=p.b[sq];S.sel=if(pc!=0&&((pc shr 3)==0)==p.wtm)sq else -1}},{S.sel=it},
        {f,t->S.noAnim=true;if(!tryMove(f,t))S.noAnim=false},
        {q->val pr=S.promo;S.promo=null;if(pr!=null)p.legal().firstOrNull{it.from==pr.first&&it.to==pr.second&&it.promo==q}?.let{playMove(it)}})
      }
     }
     Dock(listOf("↻" to {S.flip=!S.flip},"«" to {goTo(0)},"‹" to {S.playing=false;step(-1)},(if(S.playing)"❚❚" else "▶") to {
       if(S.playing)S.playing=false else if(S.v==null){if(S.ply>=n)S.ply=0;S.playing=true}},"›" to {S.playing=false;step(1)},"»" to {goTo(n)}))
     GBtn(if(S.am)"Stop live analysis" else "Analyze position · move pieces",S.am,Modifier.fillMaxWidth()){S.am=!S.am;S.sel=-1;S.promo=null}
     Coach(g,rv,S.ply,S.v,evalL)
     if(S.v!=null){val v=S.v!!
      Column(Modifier.fillMaxWidth().glass().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
       Text("Your analysis line",color=MUTED,fontWeight=FontWeight.Bold,fontSize=14.sp)
       Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        v.moves.indices.forEach{i->val p0=v.pos[i];val on=v.i==i+1
         Text((if(p0.wtm)"${p0.full}. " else if(i==0)"${p0.full}… " else "")+v.sans[i],Modifier.clip(RoundedCornerShape(16.dp)).background(if(on)Color(0x59FFFFFF) else Color(0x26FFFFFF)).clickable{S.v=v.copy(i=i+1);S.sel=-1}.padding(horizontal=11.dp,vertical=6.dp),color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp)}}
       GBtn("Back to game"){goTo(v.base)}
      }
     }
     if(S.am)Column(Modifier.fillMaxWidth().glass().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
      Text("Live analysis"+(if(lvOK)" · depth ${lv!!.depth}" else ""),color=MUTED,fontWeight=FontWeight.Bold,fontSize=14.sp)
      if(p.legal().isEmpty())Text(if(p.inCheck())"Checkmate" else "Draw",color=Color.White)
      else if(!lvOK)Text("Starting the engine…",color=MUTED)
      else{
       for(k in lv!!.lines.keys.sorted().take(Cfg.lines)){val l=lv.lines.getValue(k)
        Row(Modifier.fillMaxWidth().clickable{p.legal().firstOrNull{it.uci==l.pv.firstOrNull()}?.let{playMove(it)}},horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.Top){
         Text(fmt(l),Modifier.clip(RoundedCornerShape(9.dp)).background(if(l.cp>=0)Color(0xFFE6EEFF) else Color(0x80050A1C)).padding(horizontal=7.dp,vertical=2.dp),color=if(l.cp>=0)Color(0xFF10203A) else Color.White,fontWeight=FontWeight.ExtraBold,fontSize=12.sp)
         Text(pvText(p,l.pv),color=Color(0xFFDBE5FB),fontSize=14.sp)}}
       Text("Tap a line to play its first move.",color=MUTED,fontSize=12.sp)}
     }
     Column(Modifier.fillMaxWidth().glass().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
      Text("${g.white} vs ${g.black}",color=Color.White,fontWeight=FontWeight.Bold)
      if(rv!=null&&rv.opening.isNotEmpty())Text(rv.opening,color=MUTED,fontSize=13.sp)
      if(S.busy){
       val pg by animateFloatAsState(S.prog,tween(300),label="pg")
       Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color(0x59000000))){Box(Modifier.fillMaxWidth(pg).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFF8FD14F),Color(0xFFC9F690)))))}
       Text("Analyzing ${(pg*100).roundToInt()}%",color=MUTED,fontSize=13.sp)
      }else if(rv==null)GBtn(if(S.err==null)"Review game" else "Try again",true,Modifier.fillMaxWidth()){run()}
      else{
       Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
        for((nm,a) in listOf(g.white to rv.accW,g.black to rv.accB))Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0x1FFFFFFF)).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally){
         Text("${(a*10).roundToInt()/10.0}",color=Color.White,fontSize=26.sp,fontWeight=FontWeight.ExtraBold);Text(nm,color=MUTED,fontSize=12.sp,maxLines=1)}
       }
       Graph(rv.evals,S.ply,Modifier.fillMaxWidth().height(76.dp)){goTo(it)}
      }
      if(S.err!=null)Text(S.err!!,color=Color(0xFFFF8A7C),fontSize=13.sp)
     }
     if(rv!=null){
      if(!S.am&&S.v==null)Column(Modifier.fillMaxWidth().glass().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
       Text("Engine lines",color=MUTED,fontWeight=FontWeight.Bold,fontSize=14.sp)
       for(l in rv.an[S.ply].take(Cfg.lines))Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.Top){
        Text(fmt(l),Modifier.clip(RoundedCornerShape(9.dp)).background(if(l.cp>=0)Color(0xFFE6EEFF) else Color(0x80050A1C)).padding(horizontal=7.dp,vertical=2.dp),color=if(l.cp>=0)Color(0xFF10203A) else Color.White,fontWeight=FontWeight.ExtraBold,fontSize=12.sp)
        Text(pvText(g.pos[S.ply],l.pv),color=Color(0xFFDBE5FB),fontSize=14.sp)}
      }
      val key=rv.mv.indices.filter{rv.mv[it].cls in setOf("brilliant","great","mistake","miss","blunder")}
      if(key.isNotEmpty())Column(Modifier.fillMaxWidth().glass().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
       Text("Key moments",color=MUTED,fontWeight=FontWeight.Bold,fontSize=14.sp)
       Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        for(i in key){val m=CL.getValue(rv.mv[i].cls)
         Row(Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0x26FFFFFF)).clickable{goTo(i+1)}.padding(start=6.dp,end=11.dp,top=5.dp,bottom=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
          Box(Modifier.size(20.dp).clip(CircleShape).background(Color(m.second)),contentAlignment=Alignment.Center){Text(m.first,color=Color.White,fontSize=10.sp,fontWeight=FontWeight.ExtraBold)}
          Text("${i/2+1}${if(i%2==0)"." else "…"} ${g.sans[i]}",color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp)}}}
      }
     }
     Moves(g,rv,if(S.v==null)S.ply else S.v!!.base){goTo(it)}
    }
    Spacer(Modifier.height(8.dp))
   }
   if(sheet==1)ImportSheet{sheet=0}
   if(sheet==2)SettingsSheet{sheet=0}
  }
 }
 }
}

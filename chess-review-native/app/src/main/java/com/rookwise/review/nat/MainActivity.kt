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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import kotlinx.coroutines.*
import kotlin.math.*

object S{
 var game by mutableStateOf<Game?>(null);var ply by mutableIntStateOf(0);var rev by mutableStateOf<Review?>(null)
 var busy by mutableStateOf(false);var prog by mutableFloatStateOf(0f);var err by mutableStateOf<String?>(null);var flip by mutableStateOf(false)
}

val CL=mapOf("brilliant" to Triple("!!",0xFF1BACA6,"Brilliant"),"great" to Triple("!",0xFF5C8BB0,"Great"),"best" to Triple("★",0xFF96BC4B,"Best"),
 "excellent" to Triple("+",0xFF96BC4B,"Excellent"),"good" to Triple("✓",0xFFA3B18A,"Good"),"inaccuracy" to Triple("?!",0xFFF7C631,"Inaccuracy"),
 "mistake" to Triple("?",0xFFE58F2A,"Mistake"),"blunder" to Triple("??",0xFFCA3431,"Blunder"),"miss" to Triple("✗",0xFFFF7769,"Miss"))
val MUTED=Color(0xA6D6E2FC)
const val SAMPLE="[White \"Paul Morphy\"]\n[Black \"Duke of Brunswick & Count Isouard\"]\n\n1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8# 1-0"

fun Modifier.glass(r:Dp=24.dp):Modifier{val s=RoundedCornerShape(r)
 return clip(s).background(Brush.linearGradient(listOf(Color(0x2BFFFFFF),Color(0x0DFFFFFF),Color(0x17FFFFFF))))
  .border(1.dp,Brush.linearGradient(listOf(Color(0xCCFFFFFF),Color(0x1AFFFFFF),Color(0x08FFFFFF),Color(0x73FFFFFF))),s)}

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);enableEdgeToEdge();setContent{App()}}
}

@Composable fun Aurora(){
 val p by rememberInfiniteTransition(label="aurora").animateFloat(0f,1f,infiniteRepeatable(tween(30000,easing=LinearEasing),RepeatMode.Reverse),label="p")
 Canvas(Modifier.fillMaxSize().background(Color(0xFF0B1326))){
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

@Composable fun EvalBar(cp:Int,flip:Boolean,mod:Modifier){
 val f by animateFloatAsState(if(abs(cp)>=90000)(if(cp>0)1f else 0f) else (wpm(cp)/100).toFloat(),spring(.55f,120f),label="e")
 val ph by rememberInfiniteTransition(label="w").animateFloat(0f,(2*PI).toFloat(),infiniteRepeatable(tween(2600,easing=LinearEasing)),label="ph")
 Canvas(mod.clip(RoundedCornerShape(14.dp)).background(Color(0x8C060C1E))){
  val fr=f.coerceIn(0f,1f);val a=2.5.dp.toPx();val surf=if(!flip)size.height*(1-fr) else size.height*fr;val path=Path()
  if(!flip)path.moveTo(0f,size.height) else path.moveTo(0f,0f)
  for(i in 0..24)path.lineTo(size.width*i/24,surf+sin(ph+i*.5f)*a)
  if(!flip){path.lineTo(size.width,size.height)}else path.lineTo(size.width,0f)
  path.close();drawPath(path,Brush.horizontalGradient(listOf(Color(0xFFE1ECFF),Color(0xFFF6FAFF),Color(0xFFE1ECFF))))
 }
}

@Composable fun BoardView(g:Game,ply:Int,flip:Boolean,loader:ImageLoader,mod:Modifier,go:(Int)->Unit){
 val p=g.pos[ply];val ids=g.ids[ply];val last=if(ply>0)g.moves[ply-1] else null
 BoxWithConstraints(mod.clip(RoundedCornerShape(18.dp)).pointerInput(ply){
  var acc=0f;detectHorizontalDragGestures(onDragStart={acc=0f},onDragEnd={if(acc<-80)go(ply+1) else if(acc>80)go(ply-1)}){_,d->acc+=d}}){
  val sq=maxWidth/8;val px=constraints.maxWidth/8f
  Canvas(Modifier.fillMaxSize()){
   for(s in 0..63){val c=s%8;val r=s/8;val o=Offset((if(flip)7-c else c)*px,(if(flip)7-r else r)*px)
    drawRect(if((r+c)%2==0)Color(0xFFEEEED2) else Color(0xFF769656),o,Size(px,px))
    if(last!=null&&(s==last.from||s==last.to))drawRect(Color(0x998CE8FF),o,Size(px,px))}
  }
  for(s in 0..63){
   val id=ids[s];if(id==0)continue
   key(id){
    val c=s%8;val r=s/8;val tx=(if(flip)7-c else c)*px;val ty=(if(flip)7-r else r)*px
    val o by animateOffsetAsState(Offset(tx,ty),spring(.75f,420f),label="piece")
    val pc=p.b[s];val code="${if(pc<8)'w' else 'b'}${"?PNBRQK"[typ(pc)]}"
    AsyncImage("file:///android_asset/pieces/cburnett/$code.svg",null,loader,Modifier.offset{IntOffset(o.x.roundToInt(),o.y.roundToInt())}.size(sq).zIndex(if(abs(o.x-tx)+abs(o.y-ty)>1f)1f else 0f))
   }
  }
  Canvas(Modifier.fillMaxSize()){drawRect(Brush.linearGradient(listOf(Color(0x52FFFFFF),Color.Transparent,Color.Transparent,Color(0x1FFFFFFF))),size=size)}
 }
}

@Composable fun Dock(ply:Int,n:Int,go:(Int)->Unit){
 val hf=LocalHapticFeedback.current
 Row(Modifier.fillMaxWidth().glass(26.dp).padding(6.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
  listOf("«" to 0,"‹" to ply-1,"›" to ply+1,"»" to n,"↻" to -1).forEach{(l,t)->
   val src=remember{MutableInteractionSource()};val pr by src.collectIsPressedAsState()
   val sc by animateFloatAsState(if(pr).88f else 1f,spring(.45f,500f),label="d")
   Box(Modifier.weight(1f).height(48.dp).scale(sc).clip(RoundedCornerShape(20.dp)).clickable(src,null){
    hf.performHapticFeedback(HapticFeedbackType.TextHandleMove);if(t==-1)S.flip=!S.flip else go(t.coerceIn(0,n))},contentAlignment=Alignment.Center){
    Text(l,fontSize=24.sp,fontWeight=FontWeight.Bold,color=Color.White)}
  }
 }
}

@Composable fun Coach(g:Game,rv:Review?,ply:Int){
 AnimatedContent(ply,transitionSpec={(fadeIn(tween(220))+slideInHorizontally(tween(260)){it/8}) togetherWith fadeOut(tween(120))},label="coach"){p->
  val m=if(p>0)rv?.mv?.get(p-1) else null;val meta=m?.let{CL[it.cls]}
  Row(Modifier.fillMaxWidth().glass().padding(14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.size(40.dp).clip(CircleShape).background(Color(meta?.second?:0x33FFFFFF)),contentAlignment=Alignment.Center){
    Text(meta?.first?:"•",color=Color.White,fontWeight=FontWeight.ExtraBold)}
   Column{
    if(p==0)Text("Starting position",color=Color.White,fontSize=16.sp)
    else Text("${g.sans[p-1]} is ${if(meta!=null)"a ${meta.third.lowercase()} move" else "played"}",color=Color.White,fontSize=16.sp)
    if(m!=null&&m.cls!="best"&&m.cls!="great"&&m.cls!="brilliant"&&m.best.isNotEmpty())Text("Engine preferred ${m.best}",color=MUTED,fontSize=13.sp)
    else if(rv==null&&p>0)Text("Run the review to rate each move",color=MUTED,fontSize=13.sp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ImportSheet(close:()->Unit){
 var txt by remember{mutableStateOf("")};var msg by remember{mutableStateOf<String?>(null)};val clip=LocalClipboardManager.current
 fun load(t:String){try{S.game=parsePgn(t);S.ply=0;S.rev=null;S.err=null;close()}catch(e:Exception){msg=e.message}}
 ModalBottomSheet(close,containerColor=Color(0xF21A2444)){
  Column(Modifier.padding(horizontal=18.dp).padding(bottom=28.dp).navigationBarsPadding(),verticalArrangement=Arrangement.spacedBy(12.dp)){
   Text("Import a game",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.ExtraBold)
   OutlinedTextField(txt,{txt=it},Modifier.fillMaxWidth(),label={Text("Paste PGN")},minLines=6,maxLines=10)
   if(msg!=null)Text(msg!!,color=Color(0xFFFF8A7C))
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
    GBtn("Paste"){clip.getText()?.text?.let{txt=it}}
    GBtn("Sample"){txt=SAMPLE}
    GBtn("Load",true,Modifier.weight(1f)){load(txt)}
   }
  }
 }
}

@Composable fun App(){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();var sheet by remember{mutableStateOf(false)}
 val loader=remember{ImageLoader.Builder(ctx).components{add(SvgDecoder.Factory())}.build()}
 val g=S.game;val rv=S.rev
 fun go(p:Int){S.ply=p.coerceIn(0,g?.moves?.size?:0)}
 fun run(){val game=g?:return
  S.busy=true;S.prog=0f;S.err=null
  scope.launch{try{
   val r=withContext(Dispatchers.Default){val e=Engine(ctx);try{val L=ArrayList<List<Line>>()
    game.pos.forEachIndexed{i,p->L.add(analyse(e,p));S.prog=(i+1f)/game.pos.size};review(game,L)}finally{e.close()}}
   S.rev=r}catch(e:Throwable){S.err=e.message?:"Engine failed to start"}finally{S.busy=false}}}
 MaterialTheme(colorScheme=darkColorScheme()){
  Box(Modifier.fillMaxSize()){
   Aurora()
   Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    Row(Modifier.fillMaxWidth().glass(24.dp).padding(start=16.dp,end=8.dp,top=8.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically){
     Row(Modifier.weight(1f)){Text("Rook",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.ExtraBold);Text("wise",color=Color(0xFF8FD14F),fontSize=20.sp,fontWeight=FontWeight.ExtraBold)}
     GBtn("Import"){sheet=true}
    }
    if(g==null){
     Column(Modifier.fillMaxWidth().glass().padding(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
      Text("Review your games",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.ExtraBold)
      Text("Paste a PGN and Stockfish will rate every move, fully offline.",color=MUTED)
      GBtn("Import a game",true){sheet=true}
     }
    }else{
     BoxWithConstraints(Modifier.fillMaxWidth().glass(28.dp).padding(8.dp)){
      val s=maxWidth-24.dp-8.dp
      Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
       EvalBar(rv?.evals?.get(S.ply)?:0,S.flip,Modifier.width(24.dp).height(s))
       BoardView(g,S.ply,S.flip,loader,Modifier.size(s)){go(it)}
      }
     }
     Dock(S.ply,g.moves.size){go(it)}
     Coach(g,rv,S.ply)
     Column(Modifier.fillMaxWidth().glass().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
      Text("${g.white} vs ${g.black}",color=Color.White,fontWeight=FontWeight.Bold)
      if(S.busy){
       val pg by animateFloatAsState(S.prog,tween(300),label="pg")
       Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color(0x59000000))){Box(Modifier.fillMaxWidth(pg).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFF8FD14F),Color(0xFFC9F690)))))}
       Text("Analyzing ${(pg*100).roundToInt()}%",color=MUTED,fontSize=13.sp)
      }else if(rv==null)GBtn(if(S.err==null)"Review game" else "Try again",true,Modifier.fillMaxWidth()){run()}
      else{
       Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
        for((n,a) in listOf(g.white to rv.accW,g.black to rv.accB))Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0x1FFFFFFF)).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally){
         Text("${(a*10).roundToInt()/10.0}",color=Color.White,fontSize=26.sp,fontWeight=FontWeight.ExtraBold);Text(n,color=MUTED,fontSize=12.sp,maxLines=1)}
       }
       Graph(rv.evals,S.ply,Modifier.fillMaxWidth().height(76.dp)){go(it)}
      }
      if(S.err!=null)Text(S.err!!,color=Color(0xFFFF8A7C),fontSize=13.sp)
     }
     Moves(g,rv,S.ply){go(it)}
    }
    Spacer(Modifier.height(8.dp))
   }
   if(sheet)ImportSheet{sheet=false}
  }
 }
}

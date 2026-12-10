package com.rookwise.review.nat

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.*
import kotlin.random.Random

/** Synthesised board sounds (same recipes as the web app), played through SoundPool. */
object Sfx{
 private const val R=22050
 private val ids=HashMap<String,Int>()
 private val pool=SoundPool.Builder().setMaxStreams(4).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
 private fun tap(o:FloatArray,t:Double,f:Double,q:Double,dur:Double,v:Double){
  val w=2*PI*f/R;val al=sin(w)/(2*q);val a0=1+al;val a1=-2*cos(w);val a2=1-al
  var x1=0.0;var x2=0.0;var y1=0.0;var y2=0.0;val rnd=Random(7);val s=(t*R).toInt();val n=(dur*R).toInt()
  for(i in 0 until n){if(s+i>=o.size)break;val x=rnd.nextDouble()*2-1;val y=(al*x-al*x2-a1*y1-a2*y2)/a0;x2=x1;x1=x;y2=y1;y1=y
   o[s+i]+=(y*v*(0.001/v).pow(i.toDouble()/n)*3).toFloat()}
 }
 private fun osc(o:FloatArray,t:Double,f:Double,dur:Double,v:Double,tri:Boolean=false,f2:Double=0.0){
  var ph=0.0;val s=(t*R).toInt();val n=(dur*R).toInt()
  for(i in 0 until n){if(s+i>=o.size)break;val fr=if(f2>0)f*(f2/f).pow(i.toDouble()/n) else f;ph+=2*PI*fr/R
   val x=if(tri)asin(sin(ph))*2/PI else sin(ph);o[s+i]+=(x*v*(0.001/v).pow(i.toDouble()/n)).toFloat()}
 }
 private fun make(n:String):FloatArray{
  val o=FloatArray((R*1.0).toInt());val v=1.0
  when(n){
   "move"->{tap(o,0.0,1100.0,1.2,.07,v*1.1);osc(o,0.0,200.0,.09,v*.5,false,90.0)}
   "capture"->{tap(o,0.0,1500.0,.9,.1,v*1.6);osc(o,0.0,160.0,.14,v*.7,false,60.0);tap(o,.045,900.0,1.0,.07,v*.9)}
   "castle"->{tap(o,0.0,1100.0,1.2,.07,v);osc(o,0.0,200.0,.09,v*.4,false,90.0);tap(o,.12,1000.0,1.2,.07,v);osc(o,.12,180.0,.09,v*.4,false,80.0)}
   "check"->{tap(o,0.0,1100.0,1.2,.07,v);osc(o,.05,880.0,.18,v*.35,true);osc(o,.12,1320.0,.22,v*.3,true)}
   "promote"->listOf(523.0,659.0,784.0,1047.0).forEachIndexed{i,f->osc(o,i*.07,f,.16,v*.3,true)}
   "end"->{tap(o,0.0,1100.0,1.2,.07,v);listOf(784.0,659.0,523.0,392.0).forEachIndexed{i,f->osc(o,.1+i*.12,f,.3,v*.3)}}
   "done"->{osc(o,0.0,880.0,.25,v*.3);osc(o,.12,1175.0,.4,v*.3)}
   "tick"->tap(o,0.0,2400.0,2.0,.02,v*.5)
  }
  return o
 }
 fun init(c:Context){
  for(n in listOf("move","capture","castle","check","promote","end","done","tick")){
   val pcm=make(n);val b=ByteArrayOutputStream();fun w32(x:Int){for(i in 0..3)b.write((x shr (8*i)) and 255)};fun w16(x:Int){b.write(x and 255);b.write((x shr 8) and 255)}
   b.write("RIFF".toByteArray());w32(36+pcm.size*2);b.write("WAVEfmt ".toByteArray());w32(16);w16(1);w16(1);w32(R);w32(R*2);w16(2);w16(16);b.write("data".toByteArray());w32(pcm.size*2)
   for(x in pcm)w16((x.coerceIn(-1f,1f)*30000).toInt())
   val f=File(c.cacheDir,"sfx_$n.wav");f.writeBytes(b.toByteArray());ids[n]=pool.load(f.path,1)}
 }
 fun play(n:String,vol:Float){ids[n]?.let{pool.play(it,vol,vol,1,0,1f)}}
}

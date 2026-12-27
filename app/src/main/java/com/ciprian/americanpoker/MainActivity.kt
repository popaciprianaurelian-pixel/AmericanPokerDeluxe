package com.ciprian.americanpoker

import android.app.Activity
import android.os.Bundle
import android.graphics.*
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

private data class Card(val rank:Int,val suit:Int) {
    val value get()=when(rank){11->"J";12->"Q";13->"K";14->"A";else->rank.toString()}
    val symbol get()=listOf("♠","♥","♦","♣")[suit]
    val red get()=suit==1||suit==2
}
private enum class Phase { READY,DRAW,RESULT,RISK_PICK,RISK_REVEAL }
private data class HandResult(val name:String,val multiplier:Int)
private object PokerRules {
    fun evaluate(cards:List<Card>):HandResult {
        require(cards.size==5)
        val ranks=cards.map{it.rank}.sorted()
        val counts=cards.groupingBy{it.rank}.eachCount().values.sortedDescending()
        val pairRank=cards.groupBy{it.rank}.filterValues{it.size==2}.keys.firstOrNull()
        val flush=cards.all{it.suit==cards[0].suit}
        val straight=ranks.distinct().size==5&&(ranks.last()-ranks.first()==4||ranks==listOf(2,3,4,5,14))
        return when {
            flush&&ranks==listOf(10,11,12,13,14)->HandResult("ROYAL FLUSH",250)
            straight&&flush->HandResult("STRAIGHT FLUSH",50)
            counts[0]==4->HandResult("CAREU",25)
            counts[0]==3&&counts.getOrElse(1){0}==2->HandResult("FULL HOUSE",9)
            flush->HandResult("CULOARE",6)
            straight->HandResult("CHINTĂ",4)
            counts[0]==3->HandResult("TREI DE UN FEL",3)
            counts[0]==2&&counts.getOrElse(1){0}==2->HandResult("DOUĂ PERECHI",2)
            counts[0]==2&&pairRank!=null&&pairRank>=11->HandResult("PERECHE J+",1)
            else->HandResult("FĂRĂ CÂȘTIG",0)
        }
    }
}
class MainActivity:Activity() {
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor=Color.rgb(4,18,14); window.navigationBarColor=Color.rgb(4,18,14)
        setContentView(CasinoView())
    }
    private inner class CasinoView:View(this@MainActivity) {
        private val p=Paint(Paint.ANTI_ALIAS_FLAG)
        private val tone=ToneGenerator(AudioManager.STREAM_MUSIC,55)
        private val gold=Color.rgb(231,190,103); private val ivory=Color.rgb(250,247,237)
        private var credits=1000; private var bet=10
        private var hand=deck().take(5).toMutableList()
        private var held=BooleanArray(5); private var phase=Phase.READY
        private var message="PREGĂTIT PENTRU JOC"; private var pendingWin=0; private var lastWin=0
        private var games=0; private var wins=0; private var riskCard:Card?=null; private var riskCount=0
        private fun deck()=(2..14).flatMap{r->(0..3).map{s->Card(r,s)}}.shuffled()
        private fun panel(c:Canvas,x:Float,y:Float,w:Float,h:Float,color:Int,edge:Int?=null) {
            p.shader=null;p.style=Paint.Style.FILL;p.color=color;p.setShadowLayer(7f,0f,3f,Color.BLACK)
            c.drawRoundRect(RectF(x,y,x+w,y+h),12f,12f,p);p.clearShadowLayer()
            if(edge!=null){p.style=Paint.Style.STROKE;p.strokeWidth=1.5f;p.color=edge;c.drawRoundRect(RectF(x,y,x+w,y+h),12f,12f,p);p.style=Paint.Style.FILL}
        }
        private fun txt(c:Canvas,s:String,x:Float,y:Float,z:Float,color:Int,b:Boolean=false,a:Paint.Align=Paint.Align.CENTER){
            p.shader=null;p.style=Paint.Style.FILL;p.color=color;p.textSize=z;p.textAlign=a
            p.typeface=if(b)Typeface.create("sans-serif-condensed",Typeface.BOLD) else Typeface.DEFAULT
            c.drawText(s,x,y,p)
        }
        private fun btn(c:Canvas,x:Float,y:Float,w:Float,h:Float,s:String,main:Boolean=false){
            p.shader=LinearGradient(x,y,x,y+h,if(main)intArrayOf(Color.rgb(255,226,160),gold,Color.rgb(153,101,36)) else intArrayOf(Color.rgb(36,83,62),Color.rgb(11,42,31)),null,Shader.TileMode.CLAMP)
            p.style=Paint.Style.FILL;p.setShadowLayer(8f,0f,4f,Color.BLACK);c.drawRoundRect(RectF(x,y,x+w,y+h),12f,12f,p);p.clearShadowLayer();p.shader=null
            p.style=Paint.Style.STROKE;p.strokeWidth=1.2f;p.color=gold;c.drawRoundRect(RectF(x,y,x+w,y+h),12f,12f,p);p.style=Paint.Style.FILL
            txt(c,s,x+w/2,y+h/2+5,14f,if(main)Color.rgb(38,30,17) else ivory,true)
        }
        private fun card(c:Canvas,v:Card?,x:Float,y:Float,w:Float,h:Float,keep:Boolean=false){
            val yy=if(keep)y-9 else y;panel(c,x,yy,w,h,ivory,if(keep)gold else Color.LTGRAY)
            if(v==null)return
            val ink=if(v.red)Color.rgb(190,40,47)else Color.rgb(22,31,31)
            txt(c,v.value,x+8,yy+22,18f,ink,true,Paint.Align.LEFT);txt(c,v.symbol,x+8,yy+39,13f,ink,true,Paint.Align.LEFT)
            txt(c,v.symbol,x+w/2,yy+h*.68f,38f,ink,true);txt(c,v.value,x+w-8,yy+h-8,15f,ink,true,Paint.Align.RIGHT)
        }
        override fun onDraw(c:Canvas){
            super.onDraw(c);val sc=min(width/400f,height/800f);val save=c.save()
            c.scale(sc,sc);c.translate((width/sc-400)/2,(height/sc-800)/2)
            p.shader=LinearGradient(0f,0f,400f,800f,intArrayOf(Color.rgb(3,17,13),Color.rgb(8,54,36),Color.rgb(3,17,13)),null,Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,400f,800f,p);p.shader=null
            p.style=Paint.Style.STROKE;p.strokeWidth=2f;p.color=gold;c.drawRoundRect(RectF(7f,7f,393f,793f),22f,22f,p);p.style=Paint.Style.FILL
            txt(c,"✦  ROYAL CLUB  ✦",200f,37f,13f,Color.rgb(255,225,157),true)
            txt(c,"AMERICAN POKER",200f,73f,29f,ivory,true);txt(c,"D E L U X E  •  J A C K S  O R  B E T T E R",200f,96f,9f,gold,true)
            panel(c,18f,112f,364f,62f,Color.rgb(10,42,31),gold)
            txt(c,"CREDITE",91f,134f,10f,gold,true);txt(c,credits.toString(),91f,160f,24f,ivory,true)
            txt(c,"MIZA",309f,134f,10f,gold,true);txt(c,bet.toString(),309f,160f,24f,ivory,true)
            txt(c,"TABEL DE PLĂȚI",200f,199f,12f,Color.rgb(255,225,157),true)
            val pay=listOf("ROYAL 250x","STRAIGHT FLUSH 50x","CAREU 25x","FULL HOUSE 9x","CULOARE 6x","CHINTĂ 4x","TREI 3x","2 PERECHI 2x","PERECHE J+ 1x")
            for(i in pay.indices){val x=18f+(i%3)*122f;val y=211f+(i/3)*22f;panel(c,x,y,116f,18f,Color.rgb(13,49,35));txt(c,pay[i],x+58,y+13,8.5f,ivory,true)}
            panel(c,12f,292f,376f,222f,Color.rgb(6,58,38),gold);txt(c,"ALEGE CĂRȚILE PE CARE LE PĂSTREZI",200f,281f,10f,Color.rgb(255,225,157),true)
            for(i in 0..4){val x=19f+i*74f;card(c,hand[i],x,319f,66f,151f,held[i]&&phase==Phase.DRAW)
                if(phase==Phase.DRAW){panel(c,x+3,478f,60f,22f,if(held[i])gold else Color.rgb(20,73,51));txt(c,if(held[i])"ȚINUTĂ" else "HOLD",x+33,493f,9f,if(held[i])Color.BLACK else ivory,true)}}
            panel(c,18f,530f,364f,49f,Color.rgb(9,37,28),Color.rgb(95,133,98));txt(c,message,200f,551f,13f,ivory,true)
            txt(c,if(lastWin>0)"ULTIMUL CÂȘTIG: $lastWin CREDITE" else "MÂINI: $games  •  CÂȘTIGURI: $wins",200f,569f,10f,gold,true)
            when(phase){
                Phase.READY->{btn(c,18f,600f,76f,49f,"−");btn(c,104f,592f,192f,65f,"ÎMPARTE",true);btn(c,306f,600f,76f,49f,"+")}
                Phase.DRAW->btn(c,75f,592f,250f,65f,"TRAGE CĂRȚILE",true)
                Phase.RESULT->{btn(c,18f,592f,176f,65f,"ÎNCASĂ");btn(c,206f,592f,176f,65f,"RISCĂ / DUBLEAZĂ",true)}
                Phase.RISK_PICK->{txt(c,"ALEGE CULOAREA",200f,592f,12f,gold,true);btn(c,18f,603f,176f,56f,"ROȘU ♥ ♦",true);btn(c,206f,603f,176f,56f,"NEGRU ♠ ♣",true)}
                Phase.RISK_REVEAL->{txt(c,"RISC: $riskCount  •  POT: $pendingWin",200f,594f,11f,gold,true);card(c,riskCard,165f,604f,70f,88f);btn(c,18f,704f,176f,46f,"ÎNCASĂ");btn(c,206f,704f,176f,46f,"MAI RISCĂ",true)}
            }
            if(phase!=Phase.RISK_REVEAL)txt(c,"MIZĂ: 5 – 100 CREDITE",200f,688f,10f,gold,true)
            txt(c,"CREDITE VIRTUALE  •  FĂRĂ BANI REALI",200f,766f,9f,Color.LTGRAY);c.restoreToCount(save)
        }
        private fun startHand(){
            if(credits<bet){message="CREDITE INSUFICIENTE";tone.startTone(ToneGenerator.TONE_PROP_NACK,150);return}
            credits-=bet;hand=deck().take(5).toMutableList();held=BooleanArray(5);pendingWin=0;lastWin=0;riskCount=0;phase=Phase.DRAW
            message="SELECTEAZĂ HOLD, APOI TRAGE";tone.startTone(ToneGenerator.TONE_PROP_BEEP,90)
        }
        private fun drawHand(){
            val rest=deck().filterNot{it in hand};var n=0
            hand=hand.mapIndexed{i,v->if(held[i])v else rest[n++]}.toMutableList()
            val r=PokerRules.evaluate(hand);lastWin=bet*r.multiplier;pendingWin=lastWin;games++;held=BooleanArray(5)
            if(lastWin>0){wins++;message=r.name+"  •  +"+lastWin;phase=Phase.RESULT;tone.startTone(ToneGenerator.TONE_PROP_ACK,220)}
            else{message="NU AI CÂȘTIGAT";phase=Phase.READY;tone.startTone(ToneGenerator.TONE_PROP_NACK,180)}
        }
        private fun collect(){credits+=pendingWin;pendingWin=0;phase=Phase.READY;message="CÂȘTIG ÎNCASAT";tone.startTone(ToneGenerator.TONE_PROP_ACK,140)}
        private fun risk(red:Boolean){
            riskCard=deck().first();riskCount++
            if(riskCard!!.red==red){pendingWin*=2;lastWin=pendingWin;message="CORECT! CÂȘTIG DUBLAT";tone.startTone(ToneGenerator.TONE_PROP_ACK,240)}
            else{pendingWin=0;lastWin=0;message="GREȘIT! POTUL A FOST PIERDUT";tone.startTone(ToneGenerator.TONE_PROP_NACK,350)}
            phase=Phase.RISK_REVEAL
        }
        private fun tap(x:Float,y:Float){
            when(phase){
                Phase.READY->if(y in 590f..665f)when{x<100->bet=(bet-5).coerceAtLeast(5);x>300->bet=(bet+5).coerceAtMost(100);else->startHand()}
                Phase.DRAW->if(y in 300f..510f){val i=((x-19)/74).toInt();if(i in 0..4)held[i]=!held[i]}else if(y in 585f..665f)drawHand()
                Phase.RESULT->if(y in 585f..665f){if(x<200)collect()else{phase=Phase.RISK_PICK;message="ALEGE ROȘU SAU NEGRU"}}
                Phase.RISK_PICK->if(y in 595f..670f)risk(x<200)
                Phase.RISK_REVEAL->if(y in 695f..760f){if(x<200||pendingWin==0)collect()else{phase=Phase.RISK_PICK;message="ÎNCĂ O ȘANSĂ DE DUBLARE"}}
            };invalidate()
        }
        override fun onTouchEvent(e:MotionEvent):Boolean{
            if(e.action==MotionEvent.ACTION_UP){val sc=min(width/400f,height/800f);tap((e.x-(width-400*sc)/2)/sc,(e.y-(height-800*sc)/2)/sc)}
            return true
        }
        override fun onDetachedFromWindow(){tone.release();super.onDetachedFromWindow()}
    }
}

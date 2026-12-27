package com.ciprian.americanpoker

import android.app.Activity
import android.os.Bundle
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View

private data class Card(val rank:Int,val suit:Int) {
    val value get() = when(rank) { 11 -> "J"; 12 -> "Q"; 13 -> "K"; 14 -> "A"; else -> rank.toString() }
    val symbol get() = listOf("♠","♥","♦","♣")[suit]
    val red get() = suit == 1 || suit == 2
}

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7,18,15)
        window.navigationBarColor = android.graphics.Color.rgb(7,18,15)
        setContentView(PokerView())
    }

    private inner class PokerView : View(this@MainActivity) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val gold = android.graphics.Color.rgb(226,190,105)
        private val ivory = android.graphics.Color.rgb(250,247,237)
        private var credits = 1000
        private var bet = 10
        private var hand = newDeck().take(5).toMutableList()
        private var held = BooleanArray(5)
        private var drawPhase = false
        private var message = "Apasă DEAL pentru a începe"
        private var lastWin = 0
        private var games = 0
        private var wins = 0

        private fun newDeck() = (2..14).flatMap { r -> (0..3).map { s -> Card(r,s) } }.shuffled()

        private fun label(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,bold:Boolean=false) {
            p.color=color; p.textSize=size; p.textAlign=Paint.Align.CENTER
            p.typeface=if(bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            c.drawText(s,x,y,p)
        }
        private fun panel(c:Canvas,l:Float,t:Float,r:Float,b:Float,rad:Float,color:Int) {
            p.color=color; c.drawRoundRect(RectF(l,t,r,b),rad,rad,p)
        }

        override fun onDraw(c:Canvas) {
            val w=width.toFloat(); val h=height.toFloat()
            c.drawColor(android.graphics.Color.rgb(7,18,15))
            label(c,"AMERICAN",w/2,h*.075f,29f,gold,true)
            label(c,"P O K E R   D E L U X E",w/2,h*.115f,14f,ivory,true)
            panel(c,w*.06f,h*.15f,w*.94f,h*.245f,20f,android.graphics.Color.rgb(18,48,37))
            label(c,"CREDITE",w*.27f,h*.185f,12f,gold,true)
            label(c,credits.toString(),w*.27f,h*.222f,24f,ivory,true)
            label(c,"MIZA",w*.72f,h*.185f,12f,gold,true)
            label(c,bet.toString(),w*.72f,h*.222f,24f,ivory,true)
            label(c,"JACKS OR BETTER",w/2,h*.30f,17f,gold,true)
            val gap=w*.018f; val cw=(w*.88f-gap*4)/5f; val ch=h*.20f
            for(i in 0..4) {
                val x=w*.06f+i*(cw+gap); val y=h*.36f+(if(held[i]) -10f else 0f)
                panel(c,x,y,x+cw,y+ch,11f,ivory)
                val ink=if(hand[i].red) android.graphics.Color.rgb(190,43,48) else android.graphics.Color.rgb(22,31,34)
                label(c,hand[i].value,x+cw*.25f,y+ch*.30f,21f,ink,true)
                label(c,hand[i].symbol,x+cw*.5f,y+ch*.68f,32f,ink,true)
                if(held[i]) label(c,"ȚINUTĂ",x+cw/2,y+ch+22f,10f,gold,true)
            }
            label(c,message,w/2,h*.64f,16f,ivory,true)
            label(c,if(lastWin>0) "CÂȘTIG: $lastWin credite" else "Selectează cărțile păstrate",w/2,h*.68f,12f,gold)
            val y=h*.75f
            panel(c,w*.07f,y,w*.29f,y+58f,16f,android.graphics.Color.rgb(31,66,52))
            label(c,"−",w*.18f,y+39f,29f,ivory,true)
            panel(c,w*.34f,y,w*.66f,y+58f,16f,gold)
            label(c,if(drawPhase) "TRAGE" else "DEAL",w*.5f,y+38f,18f,android.graphics.Color.rgb(20,35,27),true)
            panel(c,w*.71f,y,w*.93f,y+58f,16f,android.graphics.Color.rgb(31,66,52))
            label(c,"+",w*.82f,y+39f,29f,ivory,true)
            label(c,"PLĂȚI: PERECHE J+ • 2 PERECHI • CHINTĂ",w/2,h*.88f,10f,gold,true)
            label(c,"Mâini: $games    Câștiguri: $wins",w/2,h*.92f,12f,ivory)
            label(c,"Credite virtuale • Fără bani reali",w/2,h*.96f,10f,android.graphics.Color.LTGRAY)
        }

        private fun payout():Pair<String,Int> {
            val counts=hand.groupingBy { it.rank }.eachCount().values.sortedDescending()
            val flush=hand.all { it.suit==hand[0].suit }
            val ranks=hand.map { it.rank }.sorted()
            val straight=ranks.distinct().size==5 && (ranks.last()-ranks.first()==4 || ranks==listOf(2,3,4,5,14))
            return when {
                flush && ranks==listOf(10,11,12,13,14) -> "ROYAL FLUSH" to bet*250
                straight && flush -> "STRAIGHT FLUSH" to bet*50
                counts[0]==4 -> "FOUR OF A KIND" to bet*25
                counts[0]==3 && counts.getOrElse(1){0}==2 -> "FULL HOUSE" to bet*9
                flush -> "FLUSH" to bet*6
                straight -> "STRAIGHT" to bet*4
                counts[0]==3 -> "THREE OF A KIND" to bet*3
                counts[0]==2 && counts.getOrElse(1){0}==2 -> "TWO PAIR" to bet*2
                counts[0]==2 && hand.any { it.rank>=11 } -> "JACKS OR BETTER" to bet
                else -> "FĂRĂ CÂȘTIG" to 0
            }
        }

        private fun play() {
            if(!drawPhase) {
                if(credits<bet) { message="Credite insuficiente"; invalidate(); return }
                credits-=bet; lastWin=0; drawPhase=true
                message="Alege cărțile păstrate, apoi TRAGE"
            } else {
                val remaining=newDeck().filterNot { it in hand }
                var next=0
                hand=hand.mapIndexed { i,card -> if(held[i]) card else remaining[next++] }.toMutableList()
                val result=payout(); lastWin=result.second; credits+=lastWin; games++
                if(lastWin>0) wins++
                message=result.first; held=BooleanArray(5); drawPhase=false
            }
            invalidate()
        }

        override fun onTouchEvent(e:MotionEvent):Boolean {
            if(e.action!=MotionEvent.ACTION_UP) return true
            val x=e.x; val y=e.y; val w=width.toFloat(); val h=height.toFloat()
            if(drawPhase && y in h*.35f..h*.60f) {
                val gap=w*.018f; val cw=(w*.88f-gap*4)/5f
                val i=((x-w*.06f)/(cw+gap)).toInt()
                if(i in 0..4) held[i]=!held[i]
            } else if(y in h*.74f..h*.75f+65f) {
                when { x<w*.31f -> bet=(bet-5).coerceAtLeast(5); x>w*.69f -> bet=(bet+5).coerceAtMost(100); else -> play() }
            }
            invalidate(); return true
        }
    }
}

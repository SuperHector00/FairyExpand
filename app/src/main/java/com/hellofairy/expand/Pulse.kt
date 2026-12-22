package com.hellofairy.expand

import kotlin.math.*

internal data class Pulse(val hue:Int,val value:Int)
internal fun pulse(mode:Int,elapsed:Long,strip:Int,level:Int,speed:Int,color:Int):Pulse {
    require((mode in 0..4 || mode in 20..28 || mode in 39..41) && strip in 0..2 && level in 1..100 && speed in 1..100)
    val cycles=elapsed/(9600.0-60.0*speed)
    val current=if(mode==4)1+(cycles.toLong()/2%3).toInt() else mode
    val phase=cycles%1.0
    val intensity=when(current){
        20->if(phase<.5)1.0 else 0.0
        21->if(phase<.12 || phase in .24.. .36)1.0 else .03
        22->if(phase<.16)phase/.16 else (1-phase)/.84
        23->.53+.28*sin(2*PI*phase)+.13*sin(6*PI*phase)+.06*sin(10*PI*phase)
        24->.65+.35*cos(2*PI*phase)
        39->.84+.16*cos(2*PI*phase)
        40->.58+.22*cos(2*PI*phase)+.12*cos(8*PI*phase)+.08*cos(18*PI*phase)
        41->.15+.85*(1-cos(2*PI*phase))/2
        26->.66+.34*cos(2*PI*phase)
        27->.12+.88*(1-cos(2*PI*phase))/2
        28->listOf(.2,.45,.7,1.0,.7,.45)[(phase*6).toInt()]
        25->1.0
        1->(1-cos(2*PI*phase))/2
        2->max(0.0,cos(2*PI*(phase-strip/3.0))).pow(2)
        3->(1+cos(2*PI*phase+strip*PI))/2
        else->1.0
    }
    val h=when{
        current==26->(color+(48*(1-cos(2*PI*phase))).roundToInt())%360
        current==27->(color+(cycles*60).toInt())%360
        current==28->(color+60*(phase*6).toInt())%360
        current==25->((elapsed/(85-speed*3/4)+color)%360).toInt()
        current==0->((elapsed/(85-speed*3/4)+720-strip*120)%360).toInt()
        current==2->(color+strip*120)%360
        current==3->if(strip==1)(color+180)%360 else color
        else->color
    }
    return Pulse(h,(level*10*intensity).roundToInt().coerceIn(0,level*10))
}

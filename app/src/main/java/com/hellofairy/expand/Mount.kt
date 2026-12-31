package com.hellofairy.expand

import kotlin.math.*

internal val controllers=linkedMapOf("M2-A" to "", "RSL8" to "", "M2-B" to "")
internal fun profileId(address:String)=controllers.entries.first{it.value==address}.key
internal fun ordered(raw:String?)=(raw.orEmpty().split(",").filter{it in controllers}+controllers.keys).distinct()
internal fun localLed(i:Int,reversed:Boolean)=if(reversed)199-i%200 else i%200
internal data class Bulb(val id:Int,val x:Float,val y:Float,val z:Float)
// Una hélice cónica continua. Cada vuelta contiene más luces al acercarse a la base.
internal fun projectTree(angle:Float,baseFirst:Boolean,turns:Int,left:Boolean):List<Bulb> =
    projectMounted(angle,baseFirst,turns,left,Path600(0,0))
internal fun projectMounted(angle:Float,baseFirst:Boolean,turns:Int,left:Boolean,path:Path600):List<Bulb> =
    List(path.ids.size){i->
        val s=(if(baseFirst)path.ids.lastIndex-i else i)/path.ids.lastIndex.toDouble()
        val t=(sqrt(.0064+1.16*s)-.08)
        val theta=t*turns*2*PI*(if(left)-1 else 1)+angle*PI/180
        val radius=.053+.396*t
        val z=cos(theta)
        val depth=radius*z
        Bulb(path.ids[i],(.5+radius*sin(theta)*(1+.14*depth)).toFloat(),(.056+.84*t+.087*depth).toFloat(),z.toFloat())
    }.sortedBy{it.z}
internal fun gridBulbs()=List(600){i->
    val row=i/20
    Bulb(i,((if(row%2==0)i%20 else 19-i%20)+.5f)/20f,(row+.5f)/30f,1f)
}

// Índices físicos en orden de montaje, antes de invertir cada controlador.
internal class Path600(val second:Int,val third:Int){
    init{require(second in 0..60 && third in 0..60)}
    val ids=(0..599).filter{it !in 200 until 200+second && it !in 400 until 400+third}.toIntArray()
    fun seam(t:Int):Int=ids[(if(t<16)200 else 400-second)-8+t%16]
    fun markers():IntArray=IntArray(600){254}.also{out->
        for(j in 0..2){
            val start=j*200+when(j){1->second;2->third;else->0}
            repeat(3){out[start+it]=intArrayOf(0,60,120)[j];out[j*200+199-it]=255}
        }
    }
    fun map(raw:IntArray,sparse:Boolean):IntArray {
        if(ids.size==600)return raw
        val out=IntArray(600){254}
        if(sparse){for(i in raw.indices)if(raw[i]!=254)out[ids[i*ids.size/600]]=raw[i]}
        else for(i in ids.indices)out[ids[i]]=raw[i*600/ids.size]
        return out
    }
    fun fill(t:Int,ink:Int):IntArray{
        val out=IntArray(600){254}
        for(i in ids.indices)if((i<=t%ids.size)==(t<ids.size))out[ids[i]]=ink
        return out
    }
    fun next(t:Int,rate:Int):Int{
        val step=when{rate>=95->5;rate>=84->4;rate>=70->3;rate>=52->2;else->1}
        return minOf(t+step,(t/ids.size+1)*ids.size-1).let{if(it==t)(t+1)%(2*ids.size) else it}
    }
}

internal fun guideFrame(path:Path600,base:Boolean,turns:Int,left:Boolean):IntArray{
    val out=path.markers()
    val bulbs=projectMounted(0f,base,turns,left,path).sortedBy{it.id}
    for(i in 1 until bulbs.lastIndex){
        val b=bulbs[i]
        if(b.z>0 && b.z>bulbs[i-1].z && b.z>=bulbs[i+1].z && out[b.id]==254)out[b.id]=20
    }
    return out
}

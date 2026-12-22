package com.hellofairy.expand

import kotlin.math.*

internal val controllers=linkedMapOf("M2-A" to "", "RSL8" to "", "M2-B" to "")
internal fun profileId(address:String)=controllers.entries.first{it.value==address}.key
internal fun ordered(raw:String?)=(raw.orEmpty().split(",").filter{it in controllers}+controllers.keys).distinct()
internal fun localLed(i:Int,reversed:Boolean)=if(reversed)199-i%200 else i%200
internal data class Bulb(val id:Int,val x:Float,val y:Float,val z:Float)
// Una hélice cónica continua. Cada vuelta contiene más luces al acercarse a la base.
internal fun projectTree(angle:Float,baseFirst:Boolean,turns:Int,left:Boolean):List<Bulb> =
    List(600){i->
        val s=(if(baseFirst)599-i else i)/599.0
        val t=(sqrt(.0064+1.16*s)-.08)
        val theta=t*turns*2*PI*(if(left)-1 else 1)+angle*PI/180
        val radius=.053+.396*t
        val z=cos(theta)
        val depth=radius*z
        Bulb(i,(.5+radius*sin(theta)*(1+.14*depth)).toFloat(),(.056+.84*t+.087*depth).toFloat(),z.toFloat())
    }.sortedBy{it.z}
internal fun gridBulbs()=List(600){i->
    val row=i/20
    Bulb(i,((if(row%2==0)i%20 else 19-i%20)+.5f)/20f,(row+.5f)/30f,1f)
}

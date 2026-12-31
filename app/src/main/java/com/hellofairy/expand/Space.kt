package com.hellofairy.expand

import kotlin.math.*

internal data class Spot(val id:Int,val az:Double,val height:Double){
    fun bulb(rotation:Float):Bulb{
        val a=az+rotation*PI/180
        val r=.053+.396*height
        val z=cos(a)
        return Bulb(id,(.5+r*sin(a)*(1+.14*r*z)).toFloat(),(.056+.84*height+.087*r*z).toFloat(),z.toFloat())
    }
}
internal fun layoutTree(path:Path600,base:Boolean,turns:Int,left:Boolean,overrides:Map<Int,Spot>)=
    path.ids.mapIndexed{i,id->
        val s=(if(base)path.ids.lastIndex-i else i)/path.ids.lastIndex.toDouble()
        val t=sqrt(.0064+1.16*s)-.08
        overrides[id]?:Spot(id,t*turns*2*PI*(if(left)-1 else 1),t)
    }

internal fun codeWord(id:Int):Int{
    val x=id+1
    return x or ((Integer.bitCount(x and 0x155)%2) shl 10) or ((Integer.bitCount(x and 0x2aa)%2) shl 11)
}
internal fun decodeViews(frames:List<ByteArray>,w:Int,h:Int,side:Int):Map<Int,Spot>{
    require(frames.size==24 && frames.all{it.size==w*h})
    val peak=IntArray(600)
    val hits=IntArray(600)
    val out=mutableMapOf<Int,Spot>()
    for(k in 0 until w*h){
        var code=0;var score=255
        for(b in 0..11){
            val d=(frames[2*b][k].toInt() and 255)-(frames[2*b+1][k].toInt() and 255)
            if(abs(d)<26){score=0;break}
            score=min(score,abs(d))
            if(d>0)code=code or (1 shl b)
        }
        val id=(code and 1023)-1
        if(score==0 || id !in 0..599 || codeWord(id)!=code)continue
        val y=((k/w.toDouble()/h-.06)/.88).coerceIn(.0,1.0)
        val dx=(k%w/(w-1.0)-.5)/(.05+.39*y)
        if(abs(dx)>1.10)continue
        hits[id]++
        if(score>peak[id]){
            peak[id]=score
            out[id]=Spot(id,side*PI/2+asin(dx.coerceIn(-1.0,1.0)),y)
        }
    }
    return out.filterKeys{hits[it]>=2}
}
internal fun sector(t:Int,total:Int,n:Int):Int{
    val f=(t.toDouble()/total).coerceIn(0.0,1.0)
    return ((1-(1-f).pow(2))* (n*3)).toInt()%n
}
internal fun spaceColor(mode:Int,t:Int,p:Spot,n:Int=6,winner:Int=0):Int{
    val x=((p.az/(2*PI)%1+1)%1)
    val y=p.height
    val a=t%60/60.0
    fun near(v:Double)=abs(v-round(v))
    return when(mode){
        200->if(near(x-a)<.09)255 else 254
        201->((floor((x-a+1)*6).toInt()%6)*30)
        202->if(near(x-a)<.038)25 else 254
        203->if(near(y-a+.1*sin(x*2*PI))<.13)106 else 254
        204->when{near(x-a-y*2)<.065->150;near(x-a-y*2+.5)<.065->90;else->254}
        205->if(near(x*5+a)<.20)(x*5).toInt()*30 else 254
        206->if(1-y<=a) (5+25*(1-y)).toInt() else 254
        207->if(near(x*10)<.15 && near(y-a+(x*10).roundToInt()*.381)<.14)if(near(y-a+(x*10).roundToInt()*.381)<.04)255 else 110 else 254
        208->(98+40*sin(2*PI*(x*2+y*.6-a))).toInt()
        209->if(near(x-(winner+sector(t,48,n)).toDouble()/n)<.46/n)if(t>=48)30 else 255 else 254
        210->if((codeWord(p.id) shr (t/2) and 1)==1-t%2)255 else 254
        else->if(near(x)<.04)0 else 254
    }
}

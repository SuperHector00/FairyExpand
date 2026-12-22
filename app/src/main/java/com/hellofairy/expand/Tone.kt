package com.hellofairy.expand


import kotlin.math.roundToInt

// Curvas continuas por modelo. El primer y último punto cierran el círculo.
private val input=intArrayOf(0,30,60,75,105,120,150,180,210,240,270,300,315,330,360)
private val m2=intArrayOf(0,45,55,75,105,123,162,176,210,240,286,311,315,330,360)
private val rsl=intArrayOf(0,23,60,75,124,140,145,168,226,240,264,306,310,330,360)
internal fun tone(h:Int, level:Int, other:Boolean, trim:Int, enabled:Boolean):Int {
    require(h in 0..359)
    val mapped=if(level==1 && enabled){
        val output=if(other)rsl else m2
        val i=input.indexOfFirst{it>h}
        val fraction=(h-input[i-1]).toFloat()/(input[i]-input[i-1])
        (output[i-1]+fraction*(output[i]-output[i-1])).roundToInt()
    }else if(enabled && other && level>=10){
        // Compensación suave, sin saltos en los extremos de la rueda.
        val anchor=intArrayOf(0,15,30,60,120,180,240,270,300,360)
        val offset=intArrayOf(0,-2,-3,-1,4,-4,0,-3,0,0)
        val i=anchor.indexOfFirst{it>h}
        val f=(h-anchor[i-1]).toFloat()/(anchor[i]-anchor[i-1])
        h+((offset[i-1]+f*(offset[i]-offset[i-1]))*((level-10)/40f).coerceIn(0f,1f)).roundToInt()
    }else h
    return (mapped+360+if(other)trim else 0)%360
}

// Blancos RGB independientes de la curva de los colores saturados.
// Saturación en milésimas. El tercer controlador muestra un blanco nativo cálido.
internal fun whiteMix(h:Int,s:Int,other:Boolean,cool:Int):Pair<Int,Int>?=when {
    s==0 -> if(other)250 to cool*10 else 0 to 0
    h==36 && s==350 -> if(other)22 to 230 else 30 to 610
    h==214 && s==240 -> if(other)250 to 320 else 214 to 240
    else -> null
}
internal fun pixelTone(code:Int, level:Int, other:Boolean, trim:Int, enabled:Boolean):Int =
    if(code in 0..179)tone(code*2,level,other,trim,enabled)/2 else code

// Solo el turquesa fijo de las M2. Los dibujos indexados no tienen saturación.
internal fun solidSaturation(h:Int,s:Int,level:Int,other:Boolean,enabled:Boolean):Int =
    if(enabled && level==1 && !other && h==180 && s==1000) 840 else s


// Referencia de las dos M2 medida a 57 %. Evitar que el parpadeo cambie el matiz.
internal fun warmWhite(level:Int,other:Boolean):Pair<Int,Int> {
    val x=level.coerceIn(1,100)
    return if(other) (if(x>75)12 else 13) to 1000 else 15 to 1000
}

package com.hellofairy.expand

private val bands=intArrayOf(0,15,30,60,90,120,135,150)
internal fun circuitPixel(index:Int,phase:Int):Int =
    bands[Math.floorMod(index-phase,600)/75]
internal fun circuitFrame(phase:Int)=IntArray(600){circuitPixel(it,phase)}

internal fun circuitPalette(raw:String?):IntArray =
    raw?.split(",")?.mapNotNull{it.toIntOrNull()}?.takeIf{it.size==8 && it.all{v->v in 0..179 || v==255}}?.toIntArray() ?: bands.copyOf()
internal fun circuitFrame(phase:Int,palette:IntArray)=IntArray(600){palette[Math.floorMod(it-phase,600)/75]}

// 6 punto, 7 estela, 8 llenado/vaciado, 9 comprobación de las dos uniones.
internal fun motionLength(mode:Int)=when(mode){35->1198;8->1200;9->32;else->600}
internal fun headAt(mode:Int,phase:Int)=if(mode==9)192+phase%16+200*(phase/16) else phase%600
internal fun motionFrame(mode:Int,phase:Int,color:Int)=motionFrame(mode,phase,color,1)
internal fun motionFrame(mode:Int,phase:Int,color:Int,points:Int):IntArray {
    require(points in 1..8)
    require((mode in 6..9 || mode==18) && phase in 0 until motionLength(mode))
    val head=headAt(mode,phase)
    return IntArray(600){i->
        when(mode){
            18->if(Math.floorMod(head-i,600).let{it%12==0 && it<12*points})color else 254
            7->if(Math.floorMod((head-i)*points,600)<12*points)color else 254
            8->if((i<=head)==(phase<600))color else 254
            9->if(i==head)255 else 254
            else->if(Math.floorMod((head-i)*points,600)<points)color else 254
        }
    }
}

// 24 escalones sin píxeles apagados. El matiz circular cruza 359° → 0° por la vía corta.
internal fun gradientCode(index:Int,phase:Int,p:IntArray):Int {
    val band=Math.floorMod(index-phase,600)/25
    val a=p[band/3]
    val b=p[(band/3+1)%8]
    val t=band%3
    if(a==255 || b==255)return if(t<2)a else b
    val delta=Math.floorMod(b-a+90,180)-90
    return Math.floorMod(a+delta*t/3,180)
}
internal fun advance(mode:Int,phase:Int)=
    (phase+when(mode){30,32,33,10,14,19->2;11,15->5;12,16->595;13,17->598;else->1})%motionLength(mode)

// 40 franjas interpoladas, con cinco matices entre anclas y cierre circular.
internal fun silk(index:Int,phase:Int,p:IntArray):Int {
    val k=Math.floorMod(index-phase,600)/15
    val a=p[k/5]
    val b=p[(k/5+1)%8]
    val t=k%5
    if(a>=180 || b>=180)return if(t<3)a else b
    return Math.floorMod(a+(Math.floorMod(b-a+90,180)-90)*t/5,180)
}

// Recorridos cerrados sobre las tres tiras. La vista y las luces comparten estas funciones.
internal fun waveCode(mode:Int,index:Int,phase:Int,p:IntArray):Int {
    val x=when(mode){
        32->2*minOf(index,600-index)
        33->(index*3)%600
        else->index
    }
    val shift=when(mode){
        30-> -phase
        31-> 2*minOf(phase%600,600-phase%600)
        else->phase
    }
    return silk(x,shift,p)
}
internal fun chase(mode:Int,phase:Int,index:Int,count:Int):Boolean {
    val head=when(mode){
        34->599-phase
        35->minOf(phase,1198-phase)
        else->phase
    }
    val d=Math.floorMod((head-index)*count,600)
    return d<count || (mode==36 && d in 6*count until 7*count)
}

// 137 es coprimo con 600. El destello visita cada LED una vez por ciclo.
internal fun sparkle(mode:Int,index:Int,phase:Int,count:Int,p:IntArray):Int {
    val age=Math.floorMod(phase*3-index*137,600)
    return when{
        age<3*count -> p[1]
        age<6*count -> p[2]
        mode==38 ->254
        else->p[0]
    }
}

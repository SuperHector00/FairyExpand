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

// Convierte la distancia a la fase de una paleta de ocho intervalos ponderados.
internal fun colorMap(weights:List<Int>):IntArray{
    val w=weights.takeIf{it.size==8 && it.all{v->v in 0..30} && it.sum()>0}?:List(8){10}
    val total=w.sum()
    var j=0
    var start=0
    return IntArray(600){i->
        val x=i*total
        while(x>=start+600*w[j]){start+=600*w[j];j++}
        j*75+(x-start)*75/(600*w[j])
    }
}
private val ripple=IntArray(600){i->(19*kotlin.math.sin(i*Math.PI/300)).toInt()}
internal fun mixedCode(mode:Int,i:Int,t:Int,p:IntArray,map:IntArray):Int{
    val x=when(mode){29->i+ripple[Math.floorMod(3*i+t,600)];32->2*minOf(i,600-i);33->i*3;else->i}
    val shift=when(mode){30-> -t;31->2*minOf(t%600,600-t%600);else->t}
    val y=map[Math.floorMod(x-shift,600)]
    return when(mode){
        19,in 29..33->silk(y,0,p)
        in 14..17->gradientCode(y,0,p)
        else->p[y/75]
    }
}

// 2 orígenes × 6 recorridos × 4 ritmos. Los códigos 91–94 son Música.
internal fun spiralRate(mode:Int,t:Int,n:Int,rate:Int):Int {
    val x=t%n*100/n
    val scale=when((mode-43)/12){
        1->25+x
        2->125-x
        3->45+2*kotlin.math.abs((x*5)%100-50)
        else->100
    }
    return (rate*scale/100).coerceIn(1,100)
}

internal fun spiralPixel(mode:Int,t:Int,n:Int,i:Int,baseFirst:Boolean,p:IntArray,mix:IntArray):Int{
    val style=(mode-43)/2%6
    val x=if(((mode-43)%2==0)==baseFirst)i else n-1-i
    val pos=t%n
    val distance=when(style){
        2->2*minOf(x,n-1-x)
        3->n-1-2*minOf(x,n-1-x)
        else->x
    }
    val head=if(t<n)pos else n-1-pos
    val lit=when(style){
        1->if(t<n)x<=pos else x<n-1-pos
        4->{
            // Avance suave y cola por densidad espacial, sin modular el brillo global.
            val h=softHead(head,n)
            val d=kotlin.math.abs(x-h)
            val radius=n/8
            d<radius && (d<6 || (x*137%251)*radius < (radius-d)*251)
        }
        5->head-x in 0 until n/3 && (head-x)%(n/9)<n/18
        else->(distance<=pos)==(t<n)
    }
    if(!lit)return 254
    val band=x*600/n
    return mixedCode(if(style==5)5 else 19,band,0,p,mix)
}

private val easeTable=IntArray(601){i->(300*(1-kotlin.math.cos(i*Math.PI/600))).toInt()}
private fun softHead(head:Int,n:Int)=easeTable[head*600/(n-1)]*(n-1)/600

// Cada gota conserva su tono al cruzar una unión. El ciclo cierra en 600 fases.
internal fun rain(mode:Int,i:Int,t:Int,count:Int,p:IntArray,baseFirst:Boolean):Int{
    val x=if(baseFirst)i else 599-i
    val length=when(mode){97->22;98->3;else->9}
    for(j in 0 until count){
        val up=mode==95 || (mode==98 && j%2==0)
        val head=(t*(1+j%2)+600*j/count+j*11)%600
        val d=Math.floorMod(head-(if(up)x else 599-x),600)
        if(d<length)return p[(j*3+if(d<2)0 else if(d<length/2)1 else 2)%8]
    }
    return 254
}

// Zonas de seda. El fondo conserva el degradado incluso entre los pasos móviles.
internal fun livingSilk(i:Int,t:Int,pattern:Int,p:IntArray,map:IntArray):Int{
    val x=Math.floorMod(i-t,600)
    val y=Math.floorMod(i+t,600)
    val shift=when(pattern){
        2->if(i in 200..399)t else 0
        3->if(i !in 200..399)t else 0
        4->if(i/75%2==0)t else -t
        5->if(x<100)150 else 0
        6->if(y%150<40)75 else 0
        7->if(i<300)t else -t
        8->if(x%200<25 || y%200<25)300 else 0
        else->return mixedCode(29,i,t,p,map)
    }
    return mixedCode(19,i,shift,p,map)
}

// Wide moving fronts keep BLE work bounded. The same function draws the preview.
internal fun tide(i:Int,t:Int,pattern:Int,p:IntArray,map:IntArray):Int{
    val u=Math.floorMod(t,600)
    val bounce=2*minOf(u,600-u)
    val x=when(pattern){
        2->i-bounce
        3->2*minOf(i,600-i)-t
        4->i+if(i<300)t else -t
        5->i*2-t
        6->i-t+ripple[Math.floorMod(2*i+t,600)]*2
        7->i-2*t
        8->i+if(i/150%2==0)bounce else -bounce
        else->i-t
    }
    val v=map[Math.floorMod(x,600)]
    val k=v/75
    val a=p[k]
    val b=p[(k+1)%8]
    if(pattern==7 || v%75<39 || a==255 || b==255)return a
    return Math.floorMod(a+(Math.floorMod(b-a+90,180)-90)/2,180)
}

// The front reverses at the far end. Hue advances through the entire round trip.
internal fun flowSpiral(mode:Int,t:Int,n:Int,i:Int,base:Boolean,p:IntArray,mix:IntArray,moving:Boolean,pattern:Int):Int{
    val mask=spiralPixel(mode,t,n,i,base,p,mix)
    if(!moving)return mask
    if(pattern<=4 && mask==254)return 254
    val x=if(((mode-43)%2==0)==base)i else n-1-i
    val pos=x*600/n
    val spin=t*300/n
    val front=if(t<n)t else 2*n-1-t
    val h=front*600/n
    val wave=ripple[Math.floorMod(pos*2-spin*3,600)]
    val band=when(pattern){
        1->pos-spin
        2->pos-spin+wave*2
        3->pos+spin
        4->2*pos-spin
        5->pos-spin+((100-kotlin.math.abs(pos-h)).coerceAtLeast(0)*2)
        6->pos-spin+wave*2+ripple[Math.floorMod(pos-h,600)]*3
        7->2*pos-spin+ripple[Math.floorMod(pos-h,600)]*3
        else->pos-h+wave
    }
    return silk(mix[Math.floorMod(band,600)],0,p)
}

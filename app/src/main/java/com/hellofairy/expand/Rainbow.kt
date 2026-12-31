package com.hellofairy.expand

internal fun rainbow(offset:Int, level:Int, cycles:Int, hue:Int) : List<Pair<ByteArray,Long>> {
    require(cycles in listOf(1,2,4) && hue in 0..359)
    return picture(offset,level,IntArray(600){(hue+it*360*cycles/600)%360/2})
}
@JvmOverloads
internal fun picture(offset:Int,level:Int,colors:IntArray,motion:Int=0,rate:Int=35) = buildList<Pair<ByteArray,Long>> {
    require(motion in listOf(0,1,2,3,4,5,6,9,10) && rate in 1..100)
    require(offset in listOf(0,200,400) && level in 1..100 && colors.size==600 && colors.all{it in 0..179 || it in 254..255})
    fun packet(op:Int, payload:List<Int>, wait:Long) {
        val frame=byteArrayOf(0xaa.toByte(),op.toByte(),payload.size.toByte())+payload.map{it.toByte()}.toByteArray()
        add((frame+frame.sumOf{it.toInt()}.toByte()) to wait)
    }
    fun mode(action:Int,wait:Long)=packet(0xd0,listOf(motion,level,rate,action),wait)
    mode(3,50)
    mode(0,300)
    for(start in 0 until 200 step 20) {
        val pixels=mutableListOf(1)
        for(i in start until start+20) {

            pixels.addAll(listOf(i/256,i%256,colors[offset+i]))
        }
        packet(0xda,pixels,if(start==180) 1250 else 310)
    }
    mode(4,50)
    mode(1,250)
}

@JvmOverloads
internal fun mappedPicture(offset:Int,level:Int,colors:IntArray,reversed:Boolean,trim:Int,motion:Int=0,rate:Int=35):List<Pair<ByteArray,Long>> {
    require(colors.size==600 && offset in listOf(0,200,400) && trim in -45..45)
    val mapped=colors.copyOf()
    for(i in 0..199){
        val c=colors[offset+if(reversed)199-i else i]
        mapped[offset+i]=if(c in 0..179)(c*2+360+trim)/2%180 else c
    }
    return picture(offset,level,mapped,if(!reversed)motion else when(motion){1,2->3-motion;3,4->7-motion;9,10->19-motion;else->motion},rate)
}

// Cada controlador reproduce una vuelta por sus propios 200 LED.
internal fun localLoop(palette:IntArray,weights:IntArray,trail:Boolean,points:Int):IntArray {
    val colors=palette.indices.filter{palette[it] in 0..179 || palette[it]==255}
    require(colors.isNotEmpty())
    val lengths=colors.map{weights.getOrNull(it)?.coerceIn(1,30)?:10}
    val total=lengths.sum()
    val count=points.coerceIn(1,8)
    return IntArray(600){j->
        val x=j%200
        val position=if(trail)x*count/200*total/count else x*total/200
        var k=0
        var left=position
        while(k<colors.lastIndex && left>=lengths[k])left-=lengths[k++]
        if(trail && x*count%200>=maxOf(6,count*3))254 else palette[colors[k]]
    }
}

package com.hellofairy.expand

// Global path first. Split into three independent picture banks only at transmission.
internal fun offlineFrames(mode:Int,palette:List<Int>,weights:List<Int>,points:Int,multi:Boolean,baseFirst:Boolean,gap2:Int,gap3:Int,rate:Int):IntArray {
    require(mode in 0..8 || mode in 10..41 || mode in 43..90 || mode in 95..99)
    val path=Path600(gap2,gap3)
    val n=path.ids.size
    val p=circuitPalette(palette.joinToString(","))
    val mix=colorMap(weights)
    val ink=palette.firstOrNull{it in 0..179 || it==255}?:0
    val out=IntArray(4800){254}
    for(k in 0..7){
        if(mode==8 || mode in 43..90){
            val t=(2*k+1)*n/8
            val h=if(t<n)t else 2*n-2-t
            path.ids.forEachIndexed{i,id->
                out[600*k+id]=if(mode!=8)flowSpiral(mode,t,n,i,baseFirst,p,mix,multi,points)
                    else if((if(baseFirst)n-1-i else i)<=h)ink else 254
            }
            continue
        }
        val t=Math.floorMod(if(mode in listOf(12,13,16,17))-k else k,8)*motionLength(mode)/(if(mode in listOf(6,7,34,35,36))8*points else 8)
        val raw=when(mode){
            in 6..7,18->motionFrame(mode,t,ink,points)
            in 34..36->IntArray(600){if(chase(mode,t,it,points))ink else 254}
            in 37..38->IntArray(600){sparkle(mode,it,t,points,p)}
            in 95..98->IntArray(600){rain(mode,it,t,points,p,baseFirst)}
            29,99->{
                val phase=if(mode==99)-t else t
                IntArray(600){if(multi)tide(it,phase,points,p,mix) else livingSilk(it,phase,points,p,mix)}
            }
            in 0..4,in 20..28,in 39..41->{
                val period=when(mode){0,25->360L*(85-rate*3/4);27->6L*(9600-rate*60);else->9600L-rate*60}
                val samples=Array(3){pulse(mode,k*period/8,it,100,rate,(ink*2)%360)}
                IntArray(600){i->
                    val sample=samples[i/200]
                    if(i*137%1000>=sample.value)254 else if(mode in 39..41 || ink==255 && mode !in listOf(0,25,27,28))255 else sample.hue/2
                }
            }
            else->IntArray(600){mixedCode(mode,it,t,p,mix)}
        }
        path.map(raw,mode in 6..7 || mode==18 || mode in 34..36 || mode in 95..98).copyInto(out,600*k)
    }
    return out
}
internal fun sequencePackets(b:Int,s:Int,pixels:IntArray)=buildList<Pair<ByteArray,Long>>{
    fun push(op:Int,v:List<Int>,delay:Long=220){
        val frame=byteArrayOf(170.toByte(),op.toByte(),v.size.toByte())+v.map{it.toByte()}.toByteArray()
        add((frame+frame.sumOf{it.toInt()}.toByte()) to delay)
    }
    fun mode(action:Int)=push(0xd0,listOf(0,b,s,action),300)
    mode(7)
    for(j in 1..8){
        push(0xd7,listOf(j,0))
        if(j==1)mode(0)
        for(i in 0..199 step 20){
            val v=mutableListOf(j)
            for(x in i until i+20)v.addAll(listOf(0,x,pixels[(j-1)*200+x]))
            push(0xda,v,if(i==180)360 else 100)
        }
        push(0xd7,listOf(j,2),240)
    }
    mode(4)
    mode(2)
    push(0xdc,listOf(0),1000)
}

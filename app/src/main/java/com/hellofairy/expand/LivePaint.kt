package com.hellofairy.expand

import android.bluetooth.*
import android.os.*
import java.util.UUID

@android.annotation.SuppressLint("MissingPermission")
internal class LivePaint(private val activity:android.content.Context,private val nodes:List<LightNode>,private val level:Int,private val report:(String)->Unit){
    private val main=Handler(Looper.getMainLooper())
    private val prefs=activity.getSharedPreferences("studio",0)
    private val service=UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455")
    private val tx=UUID.fromString("49535343-8841-43f4-a8d4-ecbe34729bb3")
    private val links=mutableListOf<BluetoothGatt>()
    private val pens=mutableMapOf<BluetoothGatt,BluetoothGattCharacteristic>()
    private val busy=mutableSetOf<BluetoothGatt>()
    private val init=ArrayDeque<Pair<List<ByteArray>,Long>>()
    private var waitMs=20L
    private var desired=IntArray(600){254}
    private val pendingIndices=IntArray(200)
    private val reverseOrder=BooleanArray(3){prefs.getBoolean("reverse"+nodes[it].name.takeLast(4),false)}
    private val alternate=BooleanArray(3){nodes[it].name.endsWith("RSL8")}
    private val tones=Array(2){profileIndex->
        val trim=prefs.getInt("trim",0)
        val match=prefs.getBoolean("match",true)
        IntArray(256){pixelTone(it,level,profileIndex==1,trim,match)}
    }
    private val previous=IntArray(600){254}
    private var closed=false
    private var waiting=false
    private var generation=0
    private val timeout=Runnable{if(!closed && busy.isNotEmpty())close("Error de respuesta al pintar")}
    private var settled=false
    private val path=Path600(prefs.getInt("gap2",0),prefs.getInt("gap3",0))
    private var mix=colorMap(emptyList())
    private var failures=0
    private var stable=0
    private val profile=prefs.all.filterKeys{k->k=="trim" || k=="match" || k.startsWith("reverse") || k.startsWith("gap") || k in listOf("wraps","baseFirst","leftHand")}
    fun matches(lights:List<LightNode>,brightness:Int)= !closed && profile==prefs.all.filterKeys{k->k=="trim" || k=="match" || k.startsWith("reverse") || k.startsWith("gap") || k in listOf("wraps","baseFirst","leftHand")} && level==brightness && lights.map{it.address}==nodes.map{it.address}
    fun close(reason:String=""){
        if(!closed && mode!=210 && reason.isNotEmpty() && circuitRate>0 && failures<2){
            failures++;stable=0;main.removeCallbacksAndMessages(null)
            val old=links.toList()
            links.clear();busy.clear();pens.clear();subscribed.clear();init.clear();states.clear()
            old.forEach{runCatching{it.disconnect();it.close()}}
            waiting=false;checking=false;retried=false;previous.fill(254)
            android.util.Log.w("FairyCircuit","Reanudando fase $phase · $reason")
            main.postDelayed({if(!closed)start()},650L*failures)
            return
        }

        if(closed)return
        tone?.release();tone=null
        if(mode==210)TreeMapState.cancel()
        closed=true
        main.removeCallbacksAndMessages(null)
        links.forEach{runCatching{it.disconnect();it.close()}}
        if(reason.isNotEmpty())report(reason)
    }
    private fun dispatch(block:()->Unit){main.post{if(!closed)runCatching(block).onFailure{close("Error de dibujo · "+it.javaClass.simpleName)}}}
    private fun frame(op:Int,vararg p:Int):ByteArray{
        val b=byteArrayOf(170.toByte(),op.toByte(),p.size.toByte())+p.map{it.toByte()}.toByteArray()
        return b+b.sumOf{it.toInt()}.toByte()
    }
    private var mode=5
    private var ink=0
    private var wide=prefs.getBoolean("varied",false)
    private var points=prefs.getInt("points",1).coerceIn(1,8)
    private val subscribed=mutableSetOf<BluetoothGatt>()
    private val states=mutableMapOf<Int,Int>()
    private var checking=false
    private var failed=emptySet<Int>()
    private var retried=false
    private val notifyId=UUID.fromString("49535343-1e4d-4bd9-ba61-23c647249616")
    private var circuitRate=0
    private var savedBands:String?=null
    private var colors=circuitPalette(null)
    private val baseFirst=prefs.getBoolean("baseFirst",true)
    private val filling get()=mode==8 || mode in 43..90
    private val spots by lazy {layoutTree(path,baseFirst,prefs.getInt("wraps",16),prefs.getBoolean("leftHand",false),TreeMapState.points(prefs))}
    private val players=prefs.getInt("players",6).coerceIn(2,12)
    private var chosen=0
    private var tone:android.media.ToneGenerator?=null
    private val spatialFrame=IntArray(600)
    private fun nextFrame():IntArray = when(mode){
        in 200..212->spatialFrame.also{out->
            out.fill(254)
            if(mode==212)out[prefs.getInt("locate",0)]=0
            else for(p in spots)out[p.id]=spaceColor(mode,phase,p,players,chosen)
        }
        in 43..90->{
            loadPalette()
            IntArray(600){254}.also{out->path.ids.forEachIndexed{i,id->out[id]=flowSpiral(mode,phase,path.ids.size,i,baseFirst,colors,mix,wide,points)}}
        }
        8->IntArray(600){254}.also{out->
            val h=if(phase<path.ids.size)phase else 2*path.ids.size-phase-2
            for(j in 0..h)out[path.ids[if(baseFirst)path.ids.lastIndex-j else j]]=ink
        }
        9->IntArray(600){if(it==path.seam(phase))255 else 254}
        42->guideFrame(path,prefs.getBoolean("baseFirst",true),prefs.getInt("wraps",16).coerceIn(6,28),prefs.getBoolean("leftHand",false))
        else->path.map(rawFrame(),mode in 6..7 || mode==18 || mode in 34..36 || mode in 95..98)
    }
    private fun loadPalette(){
        val raw=prefs.getString("runBands",null)
        if(raw!=savedBands){savedBands=raw;colors=circuitPalette(raw?.substringBefore("|"));mix=colorMap(raw?.substringAfter("|","")?.split(",")?.mapNotNull{it.toIntOrNull()}?:emptyList())}
    }
    private fun rawFrame():IntArray {
        if(mode in 34..36)return IntArray(600){if(chase(mode,phase,it,points))ink else 254}
        if(mode in 6..9 || mode==18)return motionFrame(mode,phase,ink,points)
        loadPalette()
        if(mode in 95..98)return IntArray(600){rain(mode,it,phase,points,colors,baseFirst)}
        if(mode==99 || mode==29)return IntArray(600){if(wide)tide(it,if(mode==99)-phase else phase,points,colors,mix) else livingSilk(it,if(mode==99)-phase else phase,points,colors,mix)}
        if(mode in 37..38)return IntArray(600){sparkle(mode,it,phase,points,colors)}
        return IntArray(600){mixedCode(mode,it,phase,colors,mix)}
    }
    private var heartbeat=0L
    private var phase=0
    private var frameStart=0L
    val sentPhase=androidx.compose.runtime.mutableIntStateOf(-1)
    fun adjust(rate:Int,color:Int){
        wide=prefs.getBoolean("varied",false)
        points=prefs.getInt("points",1).coerceIn(1,8)
        ink=color/2
        changeSpeed(rate)
    }
    fun changeSpeed(rate:Int){if(circuitRate>0)circuitRate=rate.coerceIn(1,100)}
    fun startCircuit(rate:Int,effect:Int,hue:Int){
        mode=effect
        if(mode>=200){
            TreeMapState.step=-1
            if(mode==209){
                chosen=kotlin.random.Random.nextInt(players)
                TreeMapState.winner=chosen
                if(prefs.getBoolean("click",false))tone=runCatching{android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC,32)}.getOrNull()
            }
        }
        ink=hue/2
        circuitRate=rate.coerceIn(1,100)
        desired=nextFrame()
        start()
    }
    fun update(data:IntArray){
        require(data.size==600)
        desired=IntArray(600){254}.also{a->path.ids.forEach{a[it]=data[it]}}
        settled=false
        val n=++generation
        main.postDelayed({if(n==generation)close()},90000)
        pump()
    }
    private fun receive(g:BluetoothGatt,b:ByteArray)=dispatch{
        if(b.size>=12 && b[0]==170.toByte() && b[1].toInt()==1 && b.size==(b[2].toInt() and 255)+4 && b.dropLast(1).sumOf{it.toInt()}.toByte()==b.last()){
            val i=links.indexOf(g)
            if(i>=0){
                states[i]=if(b[7].toInt()==2)b[8].toInt() and 255 else -1
                android.util.Log.i("FairyBrush",nodes[i].name+" modo "+states[i])
            }
        }
    }
    private fun prepare(){
        states.clear()
        checking=true
                    // Las M2 ignoran el pincel si siguen en color fijo. Salir primero de HSV.
                    fun stage(ms:Long, packet:(Int)->ByteArray){init.add(List(3,packet) to ms)}
                    stage(450){i->frame(32,i,3,1,i*200/256,i*200%256,2,88)}
                    // Solo recuperar una M2 que no entró en dibujo. Escena monocroma a valor cero.
                    val fromMusic=prefs.getBoolean("musicActive",false)
                    if(fromMusic && !retried)stage(420){frame(3,2,3,0,0)}
                    if(retried)stage(800){i->if(i in failed && !nodes[i].name.endsWith("RSL8"))frame(3,2,3,0,0) else frame(1)}
                    stage(100){frame(0xd0,0,level,35,3)}
                    stage(300){frame(0xd0,0,level,35,0)}
                    stage(100){frame(0xd7,1,1)}
                    stage(300){frame(0xd6,254)}
                    stage(500){frame(1)}
    }
    fun start(){
        val cb=object:BluetoothGattCallback(){
            override fun onConnectionStateChange(g:BluetoothGatt,status:Int,state:Int)=dispatch{
                if(g !in links)return@dispatch
                if(status!=0 || state!=BluetoothProfile.STATE_CONNECTED || !g.discoverServices())close("Error al conectar el pincel")
            }
            override fun onServicesDiscovered(g:BluetoothGatt,status:Int)=dispatch{
                if(g !in links)return@dispatch
                val c=g.getService(service)?.getCharacteristic(tx)
                if(c==null || status!=0)return@dispatch close("Error de servicio de dibujo")
                if(pens.put(g,c)!=null)return@dispatch
                val rx=g.getService(service)?.getCharacteristic(notifyId)
                val d=rx?.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                if(d==null || !g.setCharacteristicNotification(rx,true))return@dispatch close("Error de lectura del pincel")
                @Suppress("DEPRECATION")
                d.value=BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                if(!g.writeDescriptor(d))close("Error al iniciar lectura de dibujo")
            }
            override fun onDescriptorWrite(g:BluetoothGatt,d:BluetoothGattDescriptor,status:Int)=dispatch{
                if(g !in links)return@dispatch
                if(status!=0)return@dispatch close("Error de suscripción del pincel")
                if(subscribed.add(g) && subscribed.size==3){
                    if(circuitRate>0)links.forEach{it.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)}
                    prepare();pump()
                }
            }
            @Deprecated("Android 12")
            override fun onCharacteristicChanged(g:BluetoothGatt,c:BluetoothGattCharacteristic)=receive(g,c.value.copyOf())
            override fun onCharacteristicChanged(g:BluetoothGatt,c:BluetoothGattCharacteristic,b:ByteArray)=receive(g,b.copyOf())
            override fun onCharacteristicWrite(g:BluetoothGatt,c:BluetoothGattCharacteristic,status:Int)=dispatch{
                if(g !in links)return@dispatch
                if(status!=0)return@dispatch close("Error al pintar · $status")
                if(busy.remove(g) && busy.isEmpty()){
                    main.removeCallbacks(timeout)
                    waiting=true
                    main.postDelayed({waiting=false;pump()},waitMs)
                }
            }
        }
        main.postDelayed({if(subscribed.size!=3)close("Error al conectar las tres luces")},12000)
        dispatch{
            val adapter=activity.getSystemService(BluetoothManager::class.java).adapter
            nodes.forEach{links.add(adapter.getRemoteDevice(it.address).connectGatt(activity,false,cb,BluetoothDevice.TRANSPORT_LE))}
        }
    }
    @Suppress("DEPRECATION")
    private fun pump(){
        if(closed || waiting || busy.isNotEmpty() || subscribed.size!=3)return
        if(checking && init.isEmpty()){
            val missing=nodes.indices.filter{states[it]!=(if(nodes[it].name.endsWith("RSL8"))101 else 99)}
            if(missing.isNotEmpty() && !retried){failed=missing.toSet();retried=true;prepare()}
            else{
                checking=false
                if(missing.isEmpty() && prefs.getBoolean("musicActive",false))prefs.edit().putBoolean("musicActive",false).apply()
                if(missing.isNotEmpty())return close("Error de dibujo en "+missing.joinToString{nodes[it].name.takeLast(4)})
            }
        }
        val frames=mutableMapOf<Int,ByteArray>()
        waitMs=when{mode==29 || mode==99 || mode==19 || mode in 10..17 || mode in 30..33->9L;filling->12L;else->20L}
        if(init.isNotEmpty()){
            val (packets,delay)=init.removeFirst()
            waitMs=delay
            packets.forEachIndexed{i,p->frames[i]=p}
        }
        else for(i in 0..2){
            val offset=i*200
            val reverse=reverseOrder[i]
            val other=alternate[i]
            var count=0
            val moving=mode in 95..98 || mode in 6..9 || mode==18 || mode in 34..38
            // Primero encender, después borrar. Cada paquete admite cinco cambios.
            for(index in offset until offset+200){
                if(desired[index]!=previous[index] && (!moving || desired[index]!=254)){
                    pendingIndices[count++]=index
                    if(count==5 && circuitRate>0)break
                }
            }
            if(moving && count<5){
                for(index in offset until offset+200){
                    if(desired[index]==254 && previous[index]!=254)pendingIndices[count++]=index
                    if(count==5)break
                }
            }
            if(count==0)continue
            val size=if(circuitRate==0 && count<=16)1 else minOf(count,5)
            val bytes=IntArray(size*3)
            for(k in 0 until size){
                val index=pendingIndices[k]
                val local=localLed(index,reverse)
                val address=if(other)local else offset+local
                val code=desired[index]
                bytes[k*3]=address/256
                bytes[k*3+1]=address%256
                bytes[k*3+2]=tones[if(other)1 else 0][code]
                previous[index]=code
            }
            frames[i]=if(size==1)frame(0xd1,*bytes) else frame(0xda,1,*bytes)
        }
        if(frames.isEmpty()){
            if(circuitRate>0){
                if(++stable>=30)failures=0
                if(mode>=200){
                    val old=TreeMapState.step
                    TreeMapState.step=phase
                    if(mode==209){
                        if(phase==48){tone?.startTone(android.media.ToneGenerator.TONE_PROP_ACK,280);return}
                        if(old<0 || sector(old,48,players)!=sector(phase,48,players))tone?.startTone(android.media.ToneGenerator.TONE_PROP_BEEP,45)
                    }
                    if(mode>=211)return
                    waiting=true
                    val delay=when(mode){210->440L;209->35L+phase*phase/17;else->(300-3*circuitRate).coerceAtLeast(20).toLong()}
                    main.postDelayed({
                        if(!closed){
                            if(mode==210){
                                if(!runCatching{TreeMapState.capture(prefs,phase)}.getOrDefault(false)){
                                    TreeMapState.result="Lectura interrumpida";close("Error de cámara");return@postDelayed
                                }
                                if(phase==23){
                                    desired=IntArray(600){254}
                                    circuitRate=0
                                    waiting=false;pump()
                                    return@postDelayed
                                }
                            }
                            phase=if(mode==209 || mode==210)phase+1 else (phase+1)%60
                            desired=nextFrame()
                            waiting=false;pump()
                        }
                    },delay)
                    return
                }
                if(mode==42){sentPhase.intValue=0;return}
                val rate=if(mode in 43..90)spiralRate(mode,phase,path.ids.size,circuitRate) else circuitRate
                val paced=mode in 34..36 || mode==18 || mode==6 || mode==7
                val elapsed=SystemClock.uptimeMillis()-frameStart
                val pause=when{
                    mode==9 -> 310L
                    mode==29 || mode==99 || mode==19 || mode in 10..17 || mode in 30..33 -> (12L+(100-rate)*(100-rate)/26L-elapsed).coerceAtLeast(1L)
                    filling -> (5L+(100-rate)*(100-rate)/22L-elapsed).coerceAtLeast(1L)
                    mode in 37..38 -> (255-2*rate).toLong()
                    paced -> (265L-2*rate-elapsed).coerceAtLeast(1L)
                    else -> (105-rate).toLong()
                }
                sentPhase.intValue=phase
                if(phase%75==0)android.util.Log.i("FairyCircuit","Fase enviada $phase")
                waiting=true
                main.postDelayed({
                    if(!closed){
                        frameStart=SystemClock.uptimeMillis()
                        phase=when{
                            filling->path.next(phase,rate)
                            mode==29 || mode==99->(phase+if(rate>=88)3 else if(rate>=60)2 else 1)%600
                            else->advance(mode,phase)
                        }
                        desired=nextFrame()
                        waiting=false
                        pump()
                    }
                },if((activity as? MainActivity)?.background==true)maxOf(pause,34L-elapsed) else pause)
                return
            }
            if(mode==210){close("Lectura finalizada");return}
            if(!settled){settled=true;android.util.Log.i("FairyBrush","Trazo enviado")}
            return
        }
        if(filling && !checking && SystemClock.uptimeMillis()-heartbeat>=4000){
            heartbeat=SystemClock.uptimeMillis()
            for(i in 0..2)if(i !in frames)frames[i]=frame(1)
        }
        main.removeCallbacks(timeout)
        main.postDelayed(timeout,3000)
        frames.forEach{(i,b)->
            val g=links[i]
            val c=pens.getValue(g)
            val type=if(c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE!=0)BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            busy.add(g)
            val ok=if(Build.VERSION.SDK_INT>=33)g.writeCharacteristic(c,b,type)==BluetoothStatusCodes.SUCCESS else {c.writeType=type;c.value=b;g.writeCharacteristic(c)}
            if(!ok)return close("Error de escritura · "+nodes[i].name)
            if(circuitRate==0)android.util.Log.i("FairyPaint",nodes[i].name+" "+b.joinToString(""){"%02X".format(it)})
        }
    }
}

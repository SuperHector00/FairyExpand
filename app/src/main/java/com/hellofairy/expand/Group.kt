package com.hellofairy.expand

import android.bluetooth.*
import android.os.*
import java.util.UUID

@android.annotation.SuppressLint("MissingPermission")
internal class Group(private val activity:MainActivity, private val nodes:List<LightNode>,
                    private var scene:Int, private val brightness:Int, private val speed:Int,
                    private val expand:Boolean, private var extra:IntArray, private val done:(String)->Unit) {
    private val senders=java.util.concurrent.Executors.newFixedThreadPool(3)
    private val main=Handler(Looper.getMainLooper())
    private val links=mutableListOf<BluetoothGatt>()
    private val discovering=mutableSetOf<BluetoothGatt>()
    private val discoveryRetry=mutableSetOf<BluetoothGatt>()
    private val subscribing=mutableSetOf<BluetoothGatt>()
    private val ready=mutableSetOf<BluetoothGatt>()
    private val busy=mutableSetOf<BluetoothGatt>()
    private val echo=mutableSetOf<Int>()
    private val off=mutableSetOf<Int>()
    private val dark=mutableSetOf<Int>()
    private val states=mutableMapOf<Int,Int>()
    private var closed=false
    private var phase=0
    private var idle=false
    fun parked()=idle && !closed
    private fun isColor(packet:IntArray)=packet.size==8 && packet[0]==3 && packet[1]==1
    fun reuse(lights:List<LightNode>,packet:IntArray):Boolean {
        if(!parked() || !isColor(packet) || lights.map{it.address}!=nodes.map{it.address})return false
        main.removeCallbacksAndMessages(null)
        idle=false
        replies.clear()
        states.clear()
        extra=packet.copyOf()
        main.postDelayed({stop("Tiempo agotado al enviar color")},5000)
        send(3)
        return true
    }
    private val audit=extra.firstOrNull()==600
    private val schedule=extra.firstOrNull()==540
    private val timers=mutableMapOf<Int,ByteArray>()
    private val timerPrefs by lazy{activity.getSharedPreferences("studio",0)}
    private fun timerKey(i:Int)="daily."+nodes[i].address
    private fun daily(slot:Int,on:Int,off:Int,active:Boolean):IntArray{
        val time=if(slot==1)on else off
        return intArrayOf(255,time/60,time%60,slot*16+8+(if(active)2 else 0)+(if(slot==1)1 else 0))
    }
    private fun matchesTimers(row:ByteArray,on:Int,off:Int,active:Boolean):Boolean{
        return (1..2).all{slot->row.toList().chunked(4).any{part->
            part.mapIndexed{j,v->v.toInt() and (if(j==3)127 else 255)}==daily(slot,on,off,active).toList()
        }}
    }
    private fun checkDaily(n:Int):Boolean{
        if(timers.size!=nodes.size){stop("Horario · lectura incompleta. Revisa las tres luces.");return false}
        val on=extra[1];val offTime=extra[2];val active=extra[3]==1
        if(n==31){
            for((i,row) in timers){
                val used=row.toList().chunked(4).any{(it[3].toInt() and 10)==10}
                val old=timerPrefs.getString(timerKey(i),null)?.split(",")?.mapNotNull{it.toIntOrNull()}
                if(extra[3]==2)continue
                if(used && !(old?.size==3 && matchesTimers(row,old[0],old[1],old[2]==1)) && !matchesTimers(row,on,offTime,active)){
                    stop("Horario · ya hay una programación. No se cambió.");return false
                }
            }
            if(extra[3]==0 && timers.values.none{row->row.toList().chunked(4).any{(it[3].toInt() and 10)==10}}){
                stop("Horario · no hay horas activas en este banco");return false
            }
            if(extra[3]==2){
                val count=timers.values.count{matchesTimers(it,on,offTime,true)}
                stop("Horario · $count de 3 con estas horas activas");return false
            }
            timers.clear()
            return true
        }
        val verified=timers.filterValues{matchesTimers(it,on,offTime,active)}
        verified.keys.forEach{timerPrefs.edit().putString(timerKey(it),"$on,$offTime,"+extra[3]).apply()}
        stop("Horario · "+(if(active)"activo" else "desactivado")+" en "+verified.size+" de 3 según lectura")
        return false
    }
    private val movie=extra.size==4801 && extra.first()==530
    private val drawing=movie || extra.size==601 && extra.first() in listOf(500,503,504,506,509,510)
    private fun colors():IntArray {
        if(audit)return scenePalette(scene)
        if(extra.firstOrNull() in listOf(700,701))return extra.drop(1).toIntArray()
        return activity.getSharedPreferences("studio",0).getString("colors$scene",null)?.split(",")?.mapNotNull{it.toIntOrNull()}?.toIntArray()?:scenePalette(scene)
    }
    private val custom=extra.isNotEmpty() && extra.first() !in listOf(700,701) && !audit && !drawing
    private val pictures by lazy {
        val prefs=activity.getSharedPreferences("studio",0)
        nodes.map { node ->
            val index=nodes.indexOf(node)
            // LINE usa RIGHTLOOP y LEFTLOOP, no desplazamiento simple.
            val motion=when(extra.first()){503->1;504->2;else->extra.first()-500}
            val pixels=extra.copyOfRange(1,601)
            val other=node.name.endsWith("RSL8")
            val trim=prefs.getInt("trim",0)
            val match=prefs.getBoolean("match",true)
            if(movie){
                val reverse=prefs.getBoolean("reverse"+node.name.takeLast(4),false)
                val shift=prefs.getInt("sequencePhase."+node.name.takeLast(4),0).coerceIn(-4,4)
                val bank=IntArray(1600){i->
                    val x=if(reverse)199-i%200 else i%200
                    pixelTone(extra[1+Math.floorMod(i/200+shift,8)*600+index*200+x],brightness,other,trim,match)
                }
                return@map sequencePackets(brightness,65+speed*30/100,bank)
            }
            for(j in index*200 until (index+1)*200)pixels[j]=pixelTone(pixels[j],brightness,other,trim,match)
            mappedPicture(index*200,brightness,pixels,prefs.getBoolean("reverse"+node.name.takeLast(4),false),0,motion,if(motion==0)35 else speed)
        }
    }
    private val replies=mutableSetOf<Int>()
    private var verified=0
    private var retried=false
    private val service=UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455")
    private val tx=UUID.fromString("49535343-8841-43f4-a8d4-ecbe34729bb3")
    private val rx=UUID.fromString("49535343-1e4d-4bd9-ba61-23c647249616")
    private fun log(s:String){android.util.Log.i("FairyGroup",s)}
    fun stop(message:String="Envío interrumpido"){
        if(closed)return
        val notify=!idle
        closed=true
        idle=false
        senders.shutdownNow()
        main.removeCallbacksAndMessages(null)
        links.forEach { runCatching { it.disconnect(); it.close() } }
        log(message)
        if(notify)done(message)
    }
    private fun dispatch(block:()->Unit){main.post{if(!closed)runCatching(block).onFailure{stop("Error BLE · "+it.javaClass.simpleName)}}}
    private fun frame(op:Int,vararg data:Int):ByteArray {
        val b=byteArrayOf(170.toByte(),op.toByte(),data.size.toByte())+data.map{it.toByte()}.toByteArray()
        return b+b.sumOf{it.toInt()}.toByte()
    }
    private fun position(i:Int):ByteArray=frame(32,i,nodes.size,if(expand)1 else 0,i*200/256,i*200%256,nodes.size*200/256,nodes.size*200%256)
    private fun receive(g:BluetoothGatt,b:ByteArray)=dispatch {
        val i=links.indexOf(g)
        if(i<0 || b.size<4 || b[0]!=170.toByte() || (b[2].toInt() and 255)!=b.size-4 || b.dropLast(1).sumOf{it.toInt()}.toByte()!=b.last())return@dispatch
        log(nodes[i].name+" RX "+b.joinToString(" "){"%02X".format(it)})
        if(schedule && phase in listOf(30,34) && b[1].toInt()==6 && b.size==20)timers[i]=b.copyOfRange(3,19)
        if(phase==3 && custom && b[1]==extra.first().toByte()) replies.add(i)
        if(b.contentEquals(position(i)))echo.add(i)
        if((phase==4 || phase==25) && b.size>=12 && b[1].toInt()==1){
            if(b[7].toInt()==2 && b[9].toInt()==0 && b[10].toInt()==0)dark.add(i) else dark.remove(i)
            if(b[6].toInt()!=1){off.add(i);states.remove(i)}
            else {
                off.remove(i)
                if(b[7].toInt()==2)states[i]=b[8].toInt() and 255
            }
        }
    }
    @Suppress("DEPRECATION")
    private fun customFrame(i:Int):ByteArray {
        val a=extra.copyOf()
        if(a.size==8 && a[0]==3 && a[1]==1)applyTone(a,nodes[i].name,activity.getSharedPreferences("studio",0))
        return frame(a[0],*a.drop(1).toIntArray())
    }
    @Suppress("DEPRECATION")
    private fun send(n:Int){
        if(closed)return
        if((n==26 || n==5 && !custom && !audit && retried) && off.isNotEmpty())
            return stop("Error · apagada: "+off.joinToString{nodes[it].name.takeLast(4)})
        if(n==26){
            val bad=nodes.indices.filter{states[it]!=(if(nodes[it].name.endsWith("RSL8"))101 else 99) || it in dark}
            if(movie && bad.isNotEmpty() && !retried){
                retried=true
                main.postDelayed({send(25)},450)
                return
            }
            if(bad.isNotEmpty())return stop("Error · dibujo sin confirmar en "+bad.joinToString{nodes[it].name.takeLast(4)})
        }
        if(movie && n==26){
            val last=intArrayOf(501,scene,brightness,speed,0)+extra
            activity.getSharedPreferences("studio",0).edit().putString("lastSequence",last.joinToString(",")).apply()
            return stop("Animación · modo DIY leído en las tres")
        }
        if(movie && n in 101..197 && (n-101)%12==0)activity.sequenceProgress(1+(n-101)/12)
        if(n==26)return stop("DIY · lectura "+states.size+"/"+nodes.size+" · "+nodes.indices.joinToString(" · "){nodes[it].name.takeLast(4)+" "+(states[it]?.toString()?:"sin lectura")})
        if(n==5){
            val missing=nodes.indices.filterNot{it in echo}.joinToString {nodes[it].name.takeLast(4)}
            val count=states.count{(i,id)->id==scene && i !in dark}
            if(custom && isColor(extra) && replies.size==nodes.size){
                main.removeCallbacksAndMessages(null)
                idle=true
                main.postDelayed({stop("Fin de sesión de color")},12000)
                done("Color enviado")
                return
            }
            if(custom)return stop("Respuestas al comando: "+replies.size+"/${nodes.size} · ecos de posición "+echo.size+"/${nodes.size}")
            if(audit){
                log("CHECK "+scene+" "+nodes.indices.joinToString(" "){nodes[it].name.takeLast(4)+"="+(states[it]?:-1)})
                if(count==3)verified++
                if(scene>1){scene--;states.clear();send(3);return}
                return stop("Lectura coincidente en $verified/80 escenas · comprueba la continuidad visual")
            }
            if(count!=nodes.size && !retried){
                retried=true
                states.clear()
                dark.clear()
                echo.clear()
                log("Reintento de escena $scene por lectura incompleta")
                send(0)
                return
            }
            if(count!=nodes.size)return stop("Error · escena $scene leída en $count de ${nodes.size} luces")
            if(nodes.size==3 && extra.firstOrNull()==700){
                val last=intArrayOf(501,scene,brightness,speed,if(expand)1 else 0)+extra
                activity.getSharedPreferences("studio",0).edit().putString("lastController",last.joinToString(",")).apply()
            }
            return stop("Escena $scene confirmada en $count/${nodes.size} · "+(if(missing.isEmpty())"eco de grupo completo" else "sin eco de grupo en $missing")+" · continuidad sin verificar")
        }
        if(schedule && (n==31 || n==35) && !checkDaily(n))return
        if(schedule && n==34)timers.clear()
        phase=n
        val packets=links.indices.map { i ->
            val b=when(n){
                30,34->frame(6)
                31->{
                    val now=System.currentTimeMillis()
                    val sec=(now/1000).toInt()
                    val zone=java.util.TimeZone.getDefault().getOffset(now)/60000
                    frame(5,sec ushr 24,sec ushr 16,sec ushr 8,sec,if(zone<0)0 else 1,kotlin.math.abs(zone)/256,kotlin.math.abs(zone)%256)
                }
                32,33->frame(6,*daily(n-31,extra[1],extra[2],extra[3]==1))
                0->frame(2,1)
                1->position(i)
                2->frame(12,speed)
                3->if(custom)customFrame(i) else {
                    // No dejar el motor a brillo cero si el controlador ignora la paleta.
                    val v=brightness*10
                    frame(3,2,scene,v/256,v%256,0,speed,0,255)
                }
                6->{
                    val prefs=activity.getSharedPreferences("studio",0)
                    val p=colors().map{pixelTone(it,brightness,nodes[i].name.endsWith("RSL8"),prefs.getInt("trim",0),!audit && prefs.getBoolean("match",true))}.toIntArray()
                    frame(3,2,scene,brightness*10/256,brightness*10%256,0,speed,1,p.size,*p)
                }
                10->frame(3,2,1,brightness*10/256,brightness*10%256)
                in 100..200->pictures[i][n-100].first
                in 11..24->pictures[i][n-11].first
                else->frame(1)
            }
            b
        }
        val characteristics=links.map{it.getService(service).getCharacteristic(tx)}
        val times=LongArray(nodes.size)
        val gate=java.util.concurrent.CountDownLatch(1)
        val remaining=java.util.concurrent.atomic.AtomicInteger(nodes.size)
        busy.addAll(links)
        links.forEachIndexed { i,g ->
            val b=packets[i]
            val c=characteristics[i]
            val type=if(c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE!=0) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            senders.execute {
                val ok=runCatching {
                    gate.await()
                    times[i]=SystemClock.elapsedRealtimeNanos()
                    if(Build.VERSION.SDK_INT>=33)g.writeCharacteristic(c,b,type)==BluetoothStatusCodes.SUCCESS
                    else {c.writeType=type;c.value=b;g.writeCharacteristic(c)}
                }.getOrDefault(false)
                if(!ok)dispatch{stop("Error de escritura en "+nodes[i].name)}
                if(remaining.decrementAndGet()==0){
                    val elapsed=SystemClock.elapsedRealtimeNanos()
                    log("Fase $n · inicio Δ "+(times.max()-times.min())/1000+" µs · ${nodes.size} solicitudes en "+(elapsed-times.min())/1000+" µs")
                    if(n==3 || n==6 || n==1 || n in 10..25 || n in 198..200)packets.forEachIndexed{j,p->log(nodes[j].name+" TX "+p.joinToString(""){"%02X".format(it)})}
                }
            }
        }
        gate.countDown()
    }
    @Suppress("DEPRECATION")
    fun start(){
        main.postDelayed({stop("Tiempo agotado. Revisa las tres conexiones.")},if(audit)180000L else if(movie)90000L else 24000L)
        val cb=object:BluetoothGattCallback(){
            override fun onConnectionStateChange(g:BluetoothGatt,status:Int,state:Int)=dispatch{
                if(status!=0 || state!=BluetoothProfile.STATE_CONNECTED || !(if(drawing)g.requestMtu(128) else g.discoverServices()))stop("No se pudo mantener el grupo")
            }
            override fun onMtuChanged(g:BluetoothGatt,mtu:Int,status:Int)=dispatch{
                if(drawing && discovering.add(g) && (status!=0 || mtu<68 || !g.discoverServices()))stop("No se pudo preparar el dibujo")
            }
            override fun onServicesDiscovered(g:BluetoothGatt,status:Int)=dispatch{
                if(!subscribing.add(g))return@dispatch
                val s=g.getService(service)
                val c=s?.getCharacteristic(rx)
                val d=c?.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                if(status!=0 || d==null || s.getCharacteristic(tx)==null || !g.setCharacteristicNotification(c,true)){
                    if(!discoveryRetry.add(g))return@dispatch stop("Error de servicio · "+nodes[links.indexOf(g)].name)
                    main.postDelayed({dispatch{
                        subscribing.remove(g)
                        if(!g.discoverServices())stop("Error al volver a buscar el servicio de luces")
                    }},550)
                    return@dispatch
                }
                d.value=BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                fun subscribe(remaining:Int){
                    if(closed || g in ready)return
                    if(!g.writeDescriptor(d)){
                        if(remaining==0)stop("No se pudo activar la lectura")
                        else main.postDelayed({dispatch{subscribe(remaining-1)}},180)
                    }
                }
                subscribe(3)
            }
            override fun onDescriptorWrite(g:BluetoothGatt,d:BluetoothGattDescriptor,status:Int)=dispatch{
                if(status!=0)return@dispatch stop("Error de notificaciones")
                if(ready.add(g) && ready.size==nodes.size)send(if(schedule)30 else if(!custom && !audit)0 else if(custom && extra.first() in listOf(2,17,3,12))3 else 1)
            }
            override fun onCharacteristicWrite(g:BluetoothGatt,c:BluetoothGattCharacteristic,status:Int)=dispatch{
                if(status!=0)return@dispatch stop("Error BLE $status")
                if(busy.remove(g) && busy.isEmpty()){
                    val next=when{
                        phase==10 && movie->100
                        phase>=100->if(phase-100==pictures[0].lastIndex)25 else phase+1
                        phase==1 && drawing->10
                        drawing->phase+1
                        phase==1 && custom && extra.first()!=25->3
                        phase==3 && !custom && colors().isNotEmpty()->6
                        phase==6->4
                        else->phase+1
                    }
                    val wait=when(phase){
                        0->350L
                        10->900L
                        in 100..200->pictures[0][phase-100].second
                        in 11..24->pictures[0][phase-11].second
                        25->1000L
                        1->450L
                        2->160L
                        3->if(isColor(extra))170L else if(next==6)150L else 350L
                        6->350L
                        else->if(isColor(extra))290L else if(audit)550L else 720L
                    }
                    main.postDelayed({dispatch{send(next)}},wait)
                }
            }
            @Deprecated("Android 12")
            override fun onCharacteristicChanged(g:BluetoothGatt,c:BluetoothGattCharacteristic)=receive(g,c.value.copyOf())
            override fun onCharacteristicChanged(g:BluetoothGatt,c:BluetoothGattCharacteristic,b:ByteArray)=receive(g,b.copyOf())
        }
        dispatch {
            val adapter=activity.getSystemService(BluetoothManager::class.java).adapter
            nodes.forEach {links.add(adapter.getRemoteDevice(it.address).connectGatt(activity,false,cb,BluetoothDevice.TRANSPORT_LE))}
        }
    }
}


internal fun applyTone(a:IntArray,name:String,prefs:android.content.SharedPreferences){
    val other=name.endsWith("RSL8")
    val level=(a[6]*256+a[7])/10
    val match=prefs.getBoolean("match",true)
    val hue=a[2]*256+a[3]
    val sat=a[4]*256+a[5]
    val white=if(hue==36 && sat==350 && match)warmWhite(level,other) else if(level==1 && match)whiteMix(hue,sat,other,prefs.getInt("cool",23)) else null
    if(white!=null){
        a[2]=white.first/256
        a[3]=white.first%256
        a[4]=white.second/256
        a[5]=white.second%256
    }else if(sat>0){
        val saturation=solidSaturation(hue,sat,level,other,match)
        a[4]=saturation/256
        a[5]=saturation%256
        val h=tone(hue,level,other,prefs.getInt("trim",0),match)
        a[2]=h/256
        a[3]=h%256
    }else if(other){
        val cool=prefs.getInt("cool",0)*10
        if(cool>0){a[2]=0;a[3]=220;a[4]=cool/256;a[5]=cool%256}
    }
}

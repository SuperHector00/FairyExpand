package com.hellofairy.expand

import android.bluetooth.*
import android.os.*
import java.util.UUID

@android.annotation.SuppressLint("MissingPermission")
internal class Flow(private val activity:android.content.Context, val mode:Int,private var level:Int,private var speed:Int,private var color:Int,private val report:(String)->Unit) {
    private val handler=Handler(Looper.getMainLooper())
    private val links=mutableListOf<BluetoothGatt>()
    private val writers=mutableMapOf<BluetoothGatt,BluetoothGattCharacteristic>()
    private val busy=mutableSetOf<BluetoothGatt>()
    private val senders=java.util.concurrent.Executors.newFixedThreadPool(3)
    @Volatile private var closed=false
    private var varied=activity.getSharedPreferences("studio",0).getBoolean("varied",false)
    private val correction=activity.getSharedPreferences("studio",0).getInt("trim",0)
    private val match=activity.getSharedPreferences("studio",0).getBoolean("match",true)
    private var start=0L
    private var frames=0
    private val previous=arrayOfNulls<ByteArray>(3)
    private var refreshed=0L
    fun adjust(limit:Int,rate:Int,hue:Int){
        val now=SystemClock.elapsedRealtime()
        if(start>0L && mode!=0 && mode!=25)start=now-(now-start)*(9600-60*rate)/(9600-60*speed)
        level=limit
        speed=rate
        color=hue
        varied=activity.getSharedPreferences("studio",0).getBoolean("varied",false)
        previous.fill(null)
    }
    fun stop(message:String="Flujo detenido · se conserva el último color") {
        if(closed) return
        closed=true
        senders.shutdownNow()
        handler.removeCallbacksAndMessages(null)
        links.forEach { runCatching { it.disconnect(); it.close() } }
        android.util.Log.i("FairyProbe","Flujo: $frames cuadros de tres escrituras completados · $message")
        report(message)
    }
    fun play(nodes:List<LightNode>) {
        val adapter=activity.getSystemService(BluetoothManager::class.java).adapter
        val callback=object:BluetoothGattCallback(){
            override fun onConnectionStateChange(g:BluetoothGatt,status:Int,state:Int){
                handler.post {
                    if(!closed && (status!=0 || state!=2 || !runCatching{g.discoverServices()}.getOrDefault(false))) stop("Enlace interrumpido. Vuelve a iniciar el flujo.")
                }
            }
            override fun onServicesDiscovered(g:BluetoothGatt,status:Int){
                handler.post {
                    if(closed) return@post
                    val c=g.getService(UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455"))?.getCharacteristic(UUID.fromString("49535343-8841-43f4-a8d4-ecbe34729bb3"))
                    if(status!=0 || c==null) return@post stop("Servicio de luz no disponible")
                    writers[g]=c
                    if(writers.size==3 && start==0L){
                        start=SystemClock.elapsedRealtime()
                        android.util.Log.i("FairyProbe","Flujo: tres enlaces simultáneos")
                        tick()
                    }
                }
            }
            override fun onCharacteristicWrite(g:BluetoothGatt,c:BluetoothGattCharacteristic,status:Int){
                handler.post {
                    if(!closed && status!=0) stop("Error al enviar color")
                    else if(busy.remove(g) && busy.isEmpty()) frames++
                }
            }
        }
        handler.postDelayed({if(start==0L) stop("No se conectaron las tres luces")},16000)
        runCatching {
            nodes.forEach { links.add(adapter.getRemoteDevice(it.address).connectGatt(activity,false,callback,BluetoothDevice.TRANSPORT_LE)) }
        }.onFailure { stop("Revisa Bluetooth y los permisos") }
    }
    private fun nodesBlue(i:Int)=links[i].device.address==controllers["RSL8"]
    private var last=0L
    @Suppress("DEPRECATION")
    private fun tick(){
        if(closed) return
        val now=SystemClock.elapsedRealtime()
        if(busy.isEmpty()){
            last=now
            val gate=java.util.concurrent.CountDownLatch(1)
            links.forEachIndexed { i,g ->
                val sample=pulse(mode,now-start,i,level,speed,color)
                val candle=if(mode==23 && color==36 && match)warmWhite((sample.value/10).coerceAtLeast(1),nodesBlue(i)) else null
                val h=if(mode in 39..41)214 else candle?.first ?: tone(if(mode!=0 && mode<25 && !varied)color else sample.hue,(sample.value/10).coerceAtLeast(1),nodesBlue(i),correction,match)
                val v=sample.value
                val s=if(mode in 39..41)when(mode){39->0;40->240;else->115} else candle?.second ?: if(mode>=25 || mode==0 || varied)1000 else solidSaturation(color,1000,level,nodesBlue(i),match)
                val raw=byteArrayOf(0xaa.toByte(),3,7,1,(h/256).toByte(),h.toByte(),(s/256).toByte(),s.toByte(),(v/256).toByte(),v.toByte())
                val bytes=raw+raw.sumOf{it.toInt()}.toByte()
                if(now-refreshed<2000L && previous[i]?.contentEquals(bytes)==true)return@forEachIndexed
                previous[i]=bytes
                val c=writers.getValue(g)
                val type=if(c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE!=0) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                busy.add(g)
                senders.execute {
                val sent=runCatching {
                    gate.await()
                    if(closed)return@execute
                    if(Build.VERSION.SDK_INT>=33) g.writeCharacteristic(c,bytes,type)==BluetoothStatusCodes.SUCCESS
                    else { c.writeType=type;c.value=bytes;g.writeCharacteristic(c) }
                }.getOrDefault(false)
                if(!sent)handler.post{stop("No se pudo enviar el color")}
                }
            }
            if(now-refreshed>=2000L)refreshed=now
            gate.countDown()
        } else if(now-last>2400) return stop("Una luz dejó de responder")
        val elapsed=SystemClock.elapsedRealtime()-start
        handler.postDelayed({tick()},120L-elapsed%120L)
    }
}

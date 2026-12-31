package com.hellofairy.expand

import android.Manifest
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.UUID
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.rounded.*
import androidx.compose.animation.core.spring
import kotlin.math.*
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.lifecycle.repeatOnLifecycle

private val Iris = Color(0xFFC8B2FF)
private val Blue = Color(0xFF7FA9FF)
private val Gold = Color(0xFFFFD987)

data class LightNode(
    val address: String,
    val name: String,
    val rssi: Int,
    val ledCount: Int = 200,
)

class MainActivity : ComponentActivity() {
    internal var background=false
        private set
    private var streaming=false
    private fun beginPlayback(){
        LightPlayback.owner=java.lang.ref.WeakReference(this)
        streaming=runCatching{
            startForegroundService(android.content.Intent(this,LightPlayback::class.java))!=null
        }.getOrDefault(false)
    }
    private fun finishPlayback(){
        if(streaming && LightPlayback.owner.get()===this){
            streaming=false
            LightPlayback.owner.clear()
            stopService(android.content.Intent(this,LightPlayback::class.java))
        }
    }
    internal fun stopActive(){endPaint();flow?.stop();finishPlayback()}
    override fun onStart(){super.onStart();background=false}
    private var live:LivePaint?=null
    private var effect=5
    private var circuit by mutableStateOf(false)
    private fun endPaint(){
        live?.close()
        live=null
        if(circuit){
            finishPlayback()
            circuit=false
            configuring=false
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            statusText="Circuito detenido"
        }
    }
    private var group:Group?=null
    private var flow by mutableStateOf<Flow?>(null)
    private lateinit var ble: FairyBleController
    private var route by mutableStateOf(controllers.keys.toList())
    private var lights by mutableStateOf<List<LightNode>>(emptyList())
    private var scanning by mutableStateOf(false)
    private var configuring by mutableStateOf(false)
    private var statusText by mutableStateOf("Busca tus controladores Hello Fairy")
    private var diagnostics by mutableStateOf<List<String>>(emptyList())

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            statusText = if (hasBlePermissions()) { ble.scan(); "Buscando luces…" }
            else "Concede permiso de dispositivos cercanos para buscar luces."
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controllers.keys.forEach{controllers[it]=getSharedPreferences("studio",0).getString("device.$it","").orEmpty()}
        route=ordered(getPreferences(0).getString("order",null))
        if (hasBlePermissions()) window.decorView.post { if(!isDestroyed) ble.scan() }
        ble = FairyBleController(this) { event ->
            runOnUiThread {
                when (event) {
                    is FairyEvent.Found -> {
                        val foundAt = lights.indexOfFirst { it.address == event.light.address }
                        lights = if (foundAt < 0) lights + event.light
                        else lights.toMutableList().also { it[foundAt] = event.light }
                        val order=route
                        lights = lights.sortedBy { order.indexOf(it.name.takeLast(4)) }
                    }
                    is FairyEvent.Scanning -> scanning = event.active
                    is FairyEvent.Status -> statusText = event.text
                    is FairyEvent.Log -> { android.util.Log.i("FairyProbe",event.text); diagnostics = (diagnostics + event.text).takeLast(20) }
                    is FairyEvent.Configuring -> configuring = event.active
                }
            }
        }
        if (!hasBlePermissions()) requestBlePermissions()
        setContent {
            FairyTheme {
                FairyScreen(
                    lights, scanning, configuring, statusText, diagnostics,
                    onSend = submit@{ target, cmd ->
                        val members=lights.filter{target=="Todas" || it.name.takeLast(4) in target.split(",")}
                        if(group?.parked()==true){
                            if(cmd.size==13 && cmd[0]==501 && group?.reuse(members,cmd.copyOfRange(5,13))==true){
                                configuring=true
                                return@submit
                            }
                            group?.stop()
                            group=null
                        }
                        val isArt=cmd.size==606 && cmd[5] in 500..501
                        if(isArt && cmd[5]==501)endPaint()
                        if(!isArt)endPaint()
                        if(!hasBlePermissions()) requestBlePermissions()
                        else if(isArt && lights.size==3 && !configuring && !scanning){
                            if(live?.matches(lights,cmd[2])!=true){
                                endPaint()
                                live=LivePaint(this,lights.toList(),cmd[2]){statusText=it}
                                live?.start()
                            }
                            statusText="Enviando trazo…"
                            live?.update(cmd.copyOfRange(6,606))
                        }
                        else if(cmd.firstOrNull()==501 && (if(target=="Todas")lights.size==3 else target.split(",").all{k->lights.any{it.name.endsWith(k)}}) && !configuring && !scanning){
                            configuring=true
                            statusText=if(cmd.getOrNull(5)==600)"Verificando 80 escenas · sal para detener" else "Preparando los tres controladores…"
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            if(cmd.getOrNull(5)==601){
                                auditRunning=true
                                auditStep(80,cmd[2],cmd[4]==1,0,0)
                                return@submit
                            }
                            sendGroup(lights.filter{target=="Todas" || it.name.takeLast(4) in target.split(",")},cmd[1],cmd[2],cmd[3],cmd[4]==1,cmd.drop(5).toIntArray()){msg->
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                statusText=msg
                                if(group?.parked()!=true)group=null
                                configuring=false
                            }
                        } else if(cmd.firstOrNull()!=501) ble.configureExpand(lights.filter { target=="Todas" || it.name.takeLast(4) in target.split(",") },cmd) },
                    onScan = { if(group?.parked()==true){group?.stop();group=null};endPaint(); if (hasBlePermissions()) { lights=emptyList(); ble.scan() } else requestBlePermissions() },
                    onMove = ::moveLight, route=route,
                    circuitProgress=if(circuit)live?.sentPhase else null,
                    changeSpeed={live?.changeSpeed(it)},
                    activeMode = if(circuit)effect else flow?.mode?:-1,
                    toggle = toggle@{ mode,limit,rate,color ->
                        if(group?.parked()==true){group?.stop();group=null}
                        if(mode>=0 && flow?.mode==mode){
                            flow?.adjust(limit,rate,color)
                            return@toggle
                        }
                        if(mode<200 && circuit && mode==effect && live?.matches(lights,limit)==true){
                            live?.adjust(rate,color)
                            return@toggle
                        }
                        endPaint()
                        flow?.stop()
                        if(mode<0)Unit
                        else if(!hasBlePermissions()) requestBlePermissions()
                        else if(lights.size==3 && !configuring && !scanning){
                            configuring=true
                            val continuous=mode !in listOf(9,42) && mode !in 209..212
                            if(continuous)beginPlayback()
                            statusText=if(continuous && !streaming)"Solo en primer plano" else "Reproduciendo"
                            if(mode in 5..19 || mode in 29..38 || mode in 42..90 || mode in 95..99 || mode in 200..212){
                                effect=mode
                                circuit=true
                                live=LivePaint(this,lights.toList(),limit){msg->endPaint();statusText=msg}
                                live?.startCircuit(rate,mode,color)
                            }else flow=Flow(this,mode,limit,rate,color){ msg ->
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                finishPlayback()
                                flow=null
                                configuring=false
                                statusText=msg
                            }
                            flow?.play(lights.toList())
                        }
                    },
                    onConfigure = {
                        if(group?.parked()==true){group?.stop();group=null}
                        endPaint()
                        if (lights.size != 3) statusText = "Encuentra las tres luces antes de configurar Expandir."
                        else ble.configureExpand(lights)
                    },
                )
            }
        }
    }

    private var retryPending=false
    internal fun sequenceProgress(step:Int){statusText="Guardando paso $step de 8 · mantén la app abierta"}
    private fun sendGroup(nodes:List<LightNode>,id:Int,brightness:Int,rate:Int,expanded:Boolean,extra:IntArray,finished:(String)->Unit){
        val retryable=extra.firstOrNull() in listOf(530,700,701,503,504,506,509,510)
        fun attempt(second:Boolean){
            val session=Group(this,nodes,id,brightness,rate,expanded,extra){message->
                if(!second && retryable && (extra.firstOrNull()==530 && message.startsWith("Error") || message=="No se pudo mantener el grupo" || message.startsWith("Error de servicio") || message.startsWith("Error de escritura"))){
                    group=null
                    statusText="Reconectando una vez…"
                    retryPending=true
                    auditHandler.postDelayed({
                        if(retryPending){
                            retryPending=false
                            attempt(true)
                        }
                    },900L)
                }else finished(message)
            }
            group=session
            session.start()
        }
        attempt(false)
    }
    private var auditRunning=false
    private val auditHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private fun finishAudit(message:String){
        auditRunning=false
        auditHandler.removeCallbacksAndMessages(null)
        configuring=false
        statusText=message
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    private fun auditStep(id:Int,brightness:Int,expanded:Boolean,ok:Int,failures:Int){
        if(!auditRunning)return
        if(id<1 || failures>=3){
            finishAudit("Escenas leídas en las tres · $ok/80")
            return
        }
        statusText="Probando $id · ${sceneNames[id]} · sal para detener"
        val prefs=getSharedPreferences("studio",0)
        val palette=prefs.getString("colors$id",null)?.split(",")?.mapNotNull{it.toIntOrNull()}?:styledPalette(id)
        sendGroup(lights.toList(),id,brightness,45,expanded,intArrayOf(701)+palette.toIntArray()){msg->
            group=null
            if(auditRunning){
                val matched=msg.startsWith("Escena $id confirmada en 3/3")
                android.util.Log.i("FairyAudit","FREE $id $matched")
                auditHandler.postDelayed({auditStep(id-1,brightness,expanded,if(matched)ok+1 else ok,if(matched)0 else failures+1)},2100)
            }
        }
    }
    override fun onStop(){
        if(retryPending){
            retryPending=false
            finishAudit("Envío interrumpido")
        }else if(auditRunning)finishAudit("Prueba detenida")
        background=true
        if(!streaming || isFinishing)stopActive()
        group?.stop()
        super.onStop()
    }
    override fun onDestroy() { stopActive();ble.release(); super.onDestroy() }
    private fun moveLight(index: Int, delta: Int) {
        if (configuring || scanning) return
        val target = index + delta
        if (target !in route.indices) return
        if(group?.parked()==true){group?.stop();group=null}
        route=route.toMutableList().also{it.add(target,it.removeAt(index))}
        lights=lights.sortedBy{route.indexOf(it.name.takeLast(4))}
        getPreferences(0).edit().putString("order",route.joinToString(",")).apply()
    }

    private fun hasBlePermissions(): Boolean {
        val needed = listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        return needed.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    }

    private fun requestBlePermissions() {
        val needed = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        permissionRequest.launch(needed)
    }
}

private class FairyBleController(
    private val activity: MainActivity,
    private val emit: (FairyEvent) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val manager = activity.getSystemService(BluetoothManager::class.java)
    private val scanner get() = manager.adapter?.bluetoothLeScanner
    private val probes=mutableSetOf<BluetoothGatt>()
    private var scanCallback: ScanCallback? = null
    private var queue: List<LightNode> = emptyList()
    private var queueIndex = 0
    private var front = 0
    private var total = 0
    private var currentGatt: BluetoothGatt? = null
    private var writeFinished = false
    private var token = 0

    @SuppressLint("MissingPermission")
    fun scan() {
        if(manager.adapter?.isEnabled!=true){
            emit(FairyEvent.Scanning(false))
            emit(FairyEvent.Status("Activa Bluetooth en el teléfono y pulsa Buscar."))
            return
        }
        val leScanner = scanner
        if (leScanner == null) {
            emit(FairyEvent.Status("Bluetooth está apagado o no está disponible."))
            return
        }
        stopScan()
        emit(FairyEvent.Scanning(true))
        emit(FairyEvent.Status("Buscando Hello Fairy durante 10 segundos…"))
        val seen=mutableSetOf<String>()
        val known=controllers.values.filter{android.bluetooth.BluetoothAdapter.checkBluetoothAddress(it)}.toSet()
        if(known.size!=3){stopScan();emit(FairyEvent.Status("Configura las tiras en Luces"));return}
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (scanCallback !== this || result.device.address !in known) return
                if (!seen.add(result.device.address)) return
                emit(FairyEvent.Found(LightNode(result.device.address, "Hello Fairy-"+profileId(result.device.address), result.rssi)))
                if(seen.size==known.size){stopScan(); emit(FairyEvent.Status("Tres tiras detectadas"))}
            }

            override fun onScanFailed(errorCode: Int) {
                emit(FairyEvent.Scanning(false))
                emit(FairyEvent.Status("No se pudo iniciar Bluetooth LE (código " + errorCode + ")."))
            }
        }
        scanCallback = callback
        try {
            leScanner.startScan(callback)
            main.postDelayed({
                if(scanCallback!==callback)return@postDelayed
                for(address in known-seen){
                    val cb=object:BluetoothGattCallback(){
                        override fun onConnectionStateChange(g:BluetoothGatt,status:Int,state:Int){
                            main.post{
                                if(g !in probes)return@post
                                if(status!=0 || state!=BluetoothProfile.STATE_CONNECTED || !runCatching{g.discoverServices()}.getOrDefault(false)){
                                    probes.remove(g);g.close()
                                }
                            }
                        }
                        override fun onServicesDiscovered(g:BluetoothGatt,status:Int){
                            main.post{
                                if(!probes.remove(g))return@post
                                val ok=status==0 && g.getService(UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455"))?.getCharacteristic(UUID.fromString("49535343-8841-43f4-a8d4-ecbe34729bb3"))!=null
                                g.disconnect();g.close()
                                if(ok && scanCallback===callback && seen.add(address)){
                                    emit(FairyEvent.Found(LightNode(address,"Hello Fairy-"+profileId(address),0)))
                                    if(seen.size==known.size)stopScan()
                                }
                            }
                        }
                    }
                    runCatching{manager.adapter.getRemoteDevice(address).connectGatt(activity,false,cb,BluetoothDevice.TRANSPORT_LE)}.getOrNull()?.let{probes.add(it)}
                }
            },3000)
            main.postDelayed({ if(scanCallback === callback){stopScan(); emit(FairyEvent.Status("Búsqueda terminada"))} }, 10_000)
        } catch (error: SecurityException) {
            emit(FairyEvent.Scanning(false))
            emit(FairyEvent.Status("Falta el permiso Bluetooth: " + (error.message ?: "denegado")))
        }
    }

    @SuppressLint("MissingPermission")
    private val echoes = java.util.concurrent.ConcurrentHashMap<String,String>()
    private val readings=mutableMapOf<String,String>()
    private var action = intArrayOf()
    fun release() { token++; main.removeCallbacksAndMessages(null); stopScan(); closeGatt() }
    fun configureExpand(lights: List<LightNode>, cmd:IntArray=intArrayOf()) {
        if(lights.isEmpty()) return
        echoes.clear(); readings.clear()
        action=cmd
        stopScan()
        closeGatt()
        token++
        queue = lights.toList()
        queueIndex = 0
        front = 0
        total = lights.sumOf { it.ledCount }
        writeFinished = false
        emit(FairyEvent.Configuring(true))
        emit(FairyEvent.Status("Preparando " + lights.size + " segmentos · " + total + " LEDs"))
        connectNext(token)
    }

    @SuppressLint("MissingPermission")
    private fun connectNext(activeToken: Int) {
        if (activeToken != token) return
        if (queueIndex >= queue.size) {
            emit(FairyEvent.Configuring(false))
            emit(FairyEvent.Status(if(action.isEmpty()) queue.joinToString(" · "){it.name.takeLast(4)+" "+(echoes[it.address]?:"sin eco")}+"\nComprueba las uniones visualmente." else if(action.firstOrNull() in listOf(1,500)) queue.joinToString(" · "){it.name.takeLast(4)+" "+(readings[it.address]?:"sin lectura")} else "Envío BLE terminado · "+queue.size+" luces"))
            emit(FairyEvent.Log("Envío terminado · " + queue.size + " segmentos · " + total + " LEDs"))
            return
        }
        val light = queue[queueIndex]
        val ledOffset = front
        writeFinished = false
        emit(FairyEvent.Status("Conectando " + (queueIndex + 1) + "/" + queue.size + ": " + light.name))
        try {
            val step=queueIndex
            main.postDelayed({ if(activeToken==token && step==queueIndex && !writeFinished) fail(activeToken,light,"Tiempo agotado") },20000)
            val device = manager.adapter.getRemoteDevice(light.address)
            currentGatt = device.connectGatt(activity, false, object : BluetoothGattCallback() {
                override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                    if (activeToken != token || currentGatt !== gatt) {
                        gatt.close()
                        return
                    }
                    if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                        emit(FairyEvent.Status("Conectado a " + light.name + ". Leyendo servicio BLE…"))
                        if(action.firstOrNull()==500){
                            if(!gatt.requestMtu(100)) fail(activeToken,light,"No se pudo negociar MTU")
                        } else gatt.discoverServices()
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED && !writeFinished) {
                        fail(activeToken, light, "Se desconectó antes de escribir (estado " + status + ").")
                    }
                }

                private val steps=ArrayDeque<Pair<ByteArray,Long>>()
                private var delay=0L
                override fun onMtuChanged(gatt:BluetoothGatt,mtu:Int,status:Int){
                    if(currentGatt!==gatt || activeToken!=token || action.firstOrNull()!=500) return
                    if(status!=0 || mtu<68) fail(activeToken,light,"MTU insuficiente para DIY ($mtu)")
                    else gatt.discoverServices()
                }
                override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                    if (activeToken != token || currentGatt !== gatt || writeFinished) return
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        fail(activeToken, light, "No se pudieron leer los servicios GATT.")
                        return
                    }
                    val characteristic = gatt.getService(SERVICE)?.getCharacteristic(WRITE)
                    if (characteristic == null) {
                        fail(activeToken, light, "No aparece la característica de escritura Hello Fairy.")
                        return
                    }
                    val packet = if(action.firstOrNull()==500) {
                        val prefs=activity.getSharedPreferences("studio",0)
                        val reverse=prefs.getBoolean("reverse"+light.name.takeLast(4),false)
                        val trim=if(light.name.endsWith("RSL8")) prefs.getInt("trim",0) else 0
                        // Las M2 permanecen en HSV si el dibujo se envía desde color fijo.
                        if(!light.name.endsWith("RSL8")){
                            val value=action[1]*10
                            val pre=byteArrayOf(0xaa.toByte(),3,4,2,1,(value/256).toByte(),value.toByte())
                            steps.add((pre+pre.sumOf{it.toInt()}.toByte()) to 900L)
                        }
                        steps.addAll(if(action.size==604) mappedPicture(ledOffset,action[1],action.copyOfRange(4,604),reverse,trim) else rainbow(ledOffset,action[1],action[2],action[3]))
                        steps.add(byteArrayOf(0xaa.toByte(),1,0,0xab.toByte()) to 500L)
                        val first=steps.removeFirst()
                        delay=first.second
                        first.first
                    } else if (action.isEmpty()) expandPacket(queueIndex, queue.size, ledOffset, total) else {
                        val a=action.copyOf()
                        if(a.size==8 && a[0]==3 && a[1]==1)applyTone(a,light.name,activity.getSharedPreferences("studio",0))
                        if(a[0]==99) { a[0]=3; a[3]=queueIndex*120 }
                        val bytes=byteArrayOf(0xAA.toByte(),a[0].toByte(),(a.size-1).toByte())+a.drop(1).map{it.toByte()}.toByteArray()
                        bytes+bytes.sumOf{it.toInt()}.toByte()
                    }
                    val rx=gatt.getService(SERVICE)?.getCharacteristic(UUID.fromString("49535343-1e4d-4bd9-ba61-23c647249616"))
                    val d=rx?.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                    pending=packet
                    if(rx!=null && d!=null && gatt.setCharacteristicNotification(rx,true)){
                        @Suppress("DEPRECATION")
                        d.value=android.bluetooth.BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        if(gatt.writeDescriptor(d)) return
                    }
                    send(gatt,characteristic,packet)
                }
                private lateinit var pending:ByteArray
                private var triedShort=false
                override fun onDescriptorWrite(gatt:BluetoothGatt,d:android.bluetooth.BluetoothGattDescriptor,status:Int){
                    if(activeToken==token && currentGatt===gatt && !writeFinished) send(gatt,gatt.getService(SERVICE).getCharacteristic(WRITE),pending)
                }
                @Deprecated("Android 12 callback")
                override fun onCharacteristicChanged(gatt:BluetoothGatt,c:BluetoothGattCharacteristic){
                    @Suppress("DEPRECATION")
                    record(gatt,c.value)
                }
                override fun onCharacteristicChanged(gatt:BluetoothGatt,c:BluetoothGattCharacteristic,value:ByteArray){record(gatt,value)}
                private fun record(gatt:BluetoothGatt,b:ByteArray){
                    if(currentGatt!==gatt || activeToken!=token) return
                    val valid=b.size>=4 && b[0]==0xAA.toByte() && (b[2].toInt() and 255)==b.size-4 && b.dropLast(1).sumOf{it.toInt()}.toByte()==b.last()
                    if(valid && action.isEmpty() && b.contentEquals(pending)) echoes[light.address]=if(b.size==7) "eco corto" else "eco largo"
                    val info=if(valid && b.size>=12 && b[1].toInt()==1 && b[7].toInt()==2) "Escena "+(b[8].toInt() and 255) else "RX"
                    if(valid && b[1].toInt()==1 && b.size>=12) readings[light.address]=if(info=="RX") "modo "+(b[7].toInt() and 255) else info
                    emit(FairyEvent.Log(light.name+" · "+info+" "+b.hex()))
                }
                
                private fun send(gatt:BluetoothGatt, characteristic:BluetoothGattCharacteristic, packet:ByteArray) {
                    val writeType =
                        if (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0)
                            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                        else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    emit(FairyEvent.Log(light.name + " · offset " + ledOffset + " · " + packet.hex()))
                    val acceptedByAndroid = if (Build.VERSION.SDK_INT >= 33) {
                        gatt.writeCharacteristic(characteristic, packet, writeType) == BluetoothStatusCodes.SUCCESS
                    } else {
                        @Suppress("DEPRECATION")
                        run {
                            characteristic.writeType = writeType
                            characteristic.value = packet
                            gatt.writeCharacteristic(characteristic)
                        }
                    }
                    if (!acceptedByAndroid) fail(activeToken, light, "Android rechazó la escritura BLE.")
                }

                override fun onCharacteristicWrite(
                    gatt: BluetoothGatt,
                    characteristic: BluetoothGattCharacteristic,
                    status: Int,
                ) {
                    if (activeToken != token || currentGatt !== gatt || writeFinished) return
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        fail(activeToken, light, "Escritura BLE falló (estado " + status + ").")
                        return
                    }
                    if(steps.isNotEmpty()){
                        main.postDelayed({
                            if(currentGatt===gatt && activeToken==token && !writeFinished){
                                val next=steps.removeFirst()
                                delay=next.second
                                send(gatt,characteristic,next.first)
                            }
                        },delay)
                        return
                    }
                    if(action.isEmpty() && !triedShort){
                        triedShort=true
                        main.postDelayed({
                            if(activeToken==token && currentGatt===gatt && !writeFinished){
                                if(echoes.containsKey(light.address)) finishWrite(gatt)
                                else {
                                    pending=expandPacket(queueIndex,queue.size,ledOffset,total,true)
                                    emit(FairyEvent.Log(light.name+" · probando trama corta"))
                                    send(gatt,characteristic,pending)
                                }
                            }
                        },1500)
                        return
                    }
                    finishWrite(gatt)
                }
                private fun finishWrite(gatt:BluetoothGatt){
                    writeFinished = true
                    emit(FairyEvent.Log(light.name + " · escritura BLE aceptada por Android"))
                    emit(FairyEvent.Status("Comando escrito en " + light.name + "."))
                    main.postDelayed({
                        if (activeToken == token) {
                            try { gatt.disconnect(); gatt.close() } catch (_:SecurityException) {}
                            currentGatt = null
                            front += light.ledCount
                            queueIndex++
                            connectNext(activeToken)
                        }
                    }, 1200)
                }
            }, BluetoothDevice.TRANSPORT_LE)
        } catch (error: Exception) {
            fail(activeToken, light, "No se pudo conectar: " + (error.message ?: error.javaClass.simpleName))
        }
    }

    private fun fail(activeToken: Int, light: LightNode, detail: String) {
        if (activeToken != token || writeFinished) return
        writeFinished = true
        token++
        emit(FairyEvent.Log(light.name + " · " + detail))
        emit(FairyEvent.Status(detail))
        closeGatt()
        main.postDelayed({
            if (activeToken+1 == token) {
                emit(FairyEvent.Configuring(false))
                emit(FairyEvent.Status("Cadena incompleta. Revisa el diagnóstico y vuelve a intentar."))
            }
        }, 250)
    }

    private fun stopScan() {
        scanCallback?.let {
            try {
                scanner?.stopScan(it)
            } catch (_: SecurityException) { }
        }
        probes.forEach{try{it.disconnect();it.close()}catch(_:SecurityException){}}
        probes.clear()
        scanCallback = null
        emit(FairyEvent.Scanning(false))
    }

    private fun closeGatt() {
        try {
            currentGatt?.disconnect()
            currentGatt?.close()
        } catch (_: SecurityException) { }
        currentGatt = null
    }

    companion object {
        private val SERVICE = UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455")
        private val WRITE = UUID.fromString("49535343-8841-43f4-a8d4-ecbe34729bb3")

        // Official app 3.6.10 uses SplicingSerialNumberCmd (command 0x20).
        // Packet framing: AA, command, payload length, payload, additive checksum.
        fun expandPacket(index: Int, count: Int, offset: Int, total: Int, short:Boolean=false): ByteArray {
            val payload = if(short) byteArrayOf(index.toByte(),count.toByte(),1) else byteArrayOf(
                index.toByte(), count.toByte(), 1,
                (offset ushr 8).toByte(), offset.toByte(),
                (total ushr 8).toByte(), total.toByte(),
            )
            val head = byteArrayOf(0xAA.toByte(), 0x20, payload.size.toByte())
            val check = (head.sumOf { it.toInt() and 0xFF } +
                payload.sumOf { it.toInt() and 0xFF }) and 0xFF
            return head + payload + check.toByte()
        }
    }
}

private sealed interface FairyEvent {
    data class Found(val light: LightNode) : FairyEvent
    data class Scanning(val active: Boolean) : FairyEvent
    data class Status(val text: String) : FairyEvent
    data class Log(val text: String) : FairyEvent
    data class Configuring(val active: Boolean) : FairyEvent
}

private val LocalAccentHue=staticCompositionLocalOf<MutableIntState>{error("Tema ausente")}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FairyTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(secondaryContainer=Color(0xff433263),onSecondaryContainer=Iris,surfaceContainer=Color(0xff191625),primary = Iris, secondary = Blue, tertiary = Gold, background = Color(0xFF0E0D16), surface = Color(0xFF191722), surfaceVariant = Color(0xFF262334))
    } else {
        lightColorScheme(secondaryContainer=Color(0xffeaddff),onSecondaryContainer=Color(0xff44276f),surfaceContainer=Color(0xfff1edf9),primary = Color(0xFF65449F), secondary = Color(0xFF4568A7), tertiary = Color(0xFF8A5F00), background = Color(0xFFF5F7F9), surfaceVariant = Color(0xFFE9EEF2))
    }
    val hue=remember{mutableIntStateOf(265)}
    val dark=isSystemInDarkTheme()
    val key=hue.intValue.toFloat()
    val accent by animateColorAsState(Color.hsv(key,if(dark).34f else .76f,if(dark)1f else .48f),spring(.84f,220f),label="Acento")
    val surface by animateColorAsState(Color.hsv(key,if(dark).45f else .15f,if(dark).32f else .98f),label="Selección")
    CompositionLocalProvider(LocalAccentHue provides hue){
        MaterialExpressiveTheme(motionScheme=MotionScheme.expressive(),colorScheme=colors.copy(primary=accent,secondary=accent,primaryContainer=surface,onPrimaryContainer=if(dark)Color.White else Color(0xff15131e),secondaryContainer=surface,onSecondaryContainer=if(dark)Color.White else Color(0xff15131e),onPrimary=if(dark)Color(0xff14121c) else Color.White),content=content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FairyScreen(
    lights: List<LightNode>,
    scanning: Boolean,
    configuring: Boolean,
    status: String,
    logs: List<String>,
    onScan: () -> Unit,
    onMove: (Int, Int) -> Unit, route:List<String>,
    circuitProgress:State<Int>?,changeSpeed:(Int)->Unit,
    activeMode:Int, toggle:(Int,Int,Int,Int)->Unit,
    onConfigure: () -> Unit,
    onSend: (String,IntArray) -> Unit,
) {

    val playing=activeMode>=0
    val ready=!scanning && !configuring

    var pending by remember { mutableStateOf<Pair<String,IntArray>?>(null) }
    val send:(String,IntArray)->Unit={id,packet->pending=id to packet}
    LaunchedEffect(pending,ready,playing){
        val p=pending ?:return@LaunchedEffect
        if(playing){toggle(-1,1,1,0);return@LaunchedEffect}
        if(ready){
            kotlinx.coroutines.delay(if(p.second.getOrNull(5)==500)35L else 200L)
            pending=null
            onSend(p.first,p.second)
        }
    }
    val tabs=listOf("Escenas","Color","Dibujo","Luces","Más")
    val icons=listOf(Icons.Rounded.AutoAwesome,Icons.Rounded.Palette,Icons.Rounded.Brush,Icons.Rounded.Lightbulb,Icons.Rounded.GridView)
    val pager=rememberPagerState(pageCount={tabs.size})
    val page=pager.currentPage
    val scope=rememberCoroutineScope()
    fun navigate(i:Int){scope.launch{pager.animateScrollToPage(i,animationSpec=spring(.83f,470f))}}
    
    val accentHue=LocalAccentHue.current
    val feedback=LocalHapticFeedback.current
    val prefs=androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("studio",0)
    var gap2 by remember{mutableIntStateOf(prefs.getInt("gap2",0))}
    var gap3 by remember{mutableIntStateOf(prefs.getInt("gap3",0))}

    var target by remember { mutableStateOf(prefs.getString("active","Todas")?:"Todas") }
    LaunchedEffect(target){prefs.edit().putString("active",target).apply()}
    var scene by remember { mutableIntStateOf(prefs.getInt("scene",1).coerceIn(1,80)) }
    var level by remember { mutableIntStateOf(prefs.getInt("level",1)) }
    var space by remember{mutableIntStateOf(-1)}
    if(space>=0)SpacePanel(space,activeMode,lights.size==3 && (playing || ready),route,{m->

        target="Todas"
        toggle(m,if(m==210)minOf(level,32) else level,prefs.getInt("spaceSpeed",72),0)
    },{space=-1})
    fun guide(mode:Int){target="Todas";toggle(mode,level,35,0)}
    var trim by remember { mutableIntStateOf(prefs.getInt("trim",0)) }
    var saturation by remember { mutableIntStateOf(prefs.getInt("lastSat",35)) }
    var hue by remember { mutableIntStateOf(prefs.getInt("lastHue",36)) }
    var speed by remember { mutableIntStateOf(35) }
    val grouped=target=="Todas" || ',' in target
    val available=if(target=="Todas")lights.size==3 else target.split(",").all{key->lights.any{it.name.endsWith(key)}}
    val ok=ready && available

    var expand by remember { mutableStateOf(prefs.getBoolean("expand",true)) }
    LaunchedEffect(level){prefs.edit().putInt("level",level).apply()}
    val v=level*10
            var favorites by remember { mutableStateOf(prefs.getString("fav","").orEmpty().split(",").mapNotNull{it.toIntOrNull()}.toSet()) }
            var interval by remember { mutableIntStateOf(30) }
            var sensitivity by remember { mutableIntStateOf(60) }



    val sceneScroll=androidx.compose.foundation.lazy.rememberLazyListState()

    val clock=remember{mutableLongStateOf(0)}
    var panel by remember {mutableStateOf<List<Look>>(emptyList())}
    val sheetClock=remember{mutableLongStateOf(0)}
    val sheetList=androidx.compose.foundation.lazy.rememberLazyListState()
    val sheetOpen by remember{derivedStateOf{panel.isNotEmpty()}}
    val lifecycle=androidx.activity.compose.LocalActivity.current as MainActivity
    LaunchedEffect(page,lifecycle,sheetOpen,space){
        if(space>=0)return@LaunchedEffect
        if(page==0 || sheetOpen)lifecycle.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED){
            val list=if(sheetOpen)sheetList else sceneScroll
            val timer=if(sheetOpen)sheetClock else clock
            while(true){
                if(!list.isScrollInProgress && !pager.isScrollInProgress)timer.longValue=android.os.SystemClock.elapsedRealtime()
                kotlinx.coroutines.delay(if(list.isScrollInProgress || pager.isScrollInProgress)65L else 33L)
            }
        }
    }
    val pointHue=remember{prefs.getInt("pointHue",180)}
    var pulseHue by remember{mutableIntStateOf(prefs.getInt("pulseHue",180))}
    var music by remember{mutableIntStateOf(-1)}
    var section by remember {mutableIntStateOf(0)}
    var layout by remember {mutableIntStateOf(prefs.getInt("layout",0))}
    var tools by remember {mutableStateOf(false)}
    var paused by remember {mutableStateOf(false)}

            fun command(packet:IntArray){
                if(grouped)send(target,intArrayOf(501,scene,level,speed,if(expand)1 else 0)+packet)
                else send(target,packet)
            }


    fun play(id:Int=scene){
        scene=id
        paused=false
        prefs.edit().putInt("scene",id).apply()
        if(grouped)command(intArrayOf()) else send(target,intArrayOf(3,2,id,level*10/256,level*10%256))
    }
    fun paint(){
        accentHue.intValue=hue
        prefs.edit().putInt("lastHue",hue).putInt("lastSat",saturation).apply()
        val value=level*10
        if(available)command(intArrayOf(3,1,hue/256,hue%256,saturation*10/256,saturation*10%256,value/256,value%256))
    }
    val canvas=remember {mutableStateOf(prefs.getString("art","").orEmpty().split(",").mapNotNull{it.toIntOrNull()}.takeIf{it.size==600 && it.all{c->c in 0..179 || c in 254..255}}?.toIntArray()?:IntArray(600){254})}
    fun adjust(){
        if(page==2 && lights.size==3 && canvas.value.any{it!=254}){
            send("Todas",intArrayOf(501,1,level,35,1,500)+canvas.value)
        }else if(page!=2 && available){if(page==1)paint() else play()}
    }
    var saved by remember {mutableStateOf(prefs.getStringSet("myLooks",emptySet()).orEmpty().mapNotNull{decodeLook(it)}.sortedBy{it.title})}
    var chosen by remember{mutableStateOf(emptyMap<String,Look>())}
    var isCopy by remember{mutableStateOf(false)}
    var heading by remember {mutableStateOf("")}
    var beforeMusic by remember{mutableStateOf<Look?>(null)}
    var runningLook by remember {mutableStateOf<Look?>(null)}
    var deferredLook by remember {mutableStateOf<Look?>(null)}
    fun original(id:Int)=Look(sceneNames[id],100+id,45,prefs.getString("colors$id",null)?.split(",")?.mapNotNull{it.toIntOrNull()}?:styledPalette(id))
    var power by remember{mutableStateOf(true)}
    LaunchedEffect(status){
        if(status.startsWith("Escena ") && status.contains("confirmada") || status.startsWith("DIY · lectura 3/3"))power=true
    }
    val restore=remember(status,ready){prefs.getString("lastController",null)?.split(",")?.mapNotNull{it.toIntOrNull()}?.toIntArray()}

    val lastSequence=remember(ready){prefs.getString("lastSequence",null)?.split(",")?.mapNotNull{it.toIntOrNull()}?.toIntArray()}
    fun storeAnimation(cmd:IntArray){
        deferredLook=null
        runningLook=null
        music=-1
        target="Todas"
        panel=emptyList()

        send("Todas",cmd)
    }
    fun localVersion(l:Look,fixed:Boolean=false){
        val rate=l.rate.coerceIn(1,100)
        if(l.mode==10 && fixed){
            val path=Path600(prefs.getInt("gap2",0),prefs.getInt("gap3",0))
            val p=circuitPalette(l.colors.joinToString(","))
            val mix=colorMap(l.weights)
            val still=path.map(IntArray(600){mixedCode(10,it,0,p,mix)},false)
            storeAnimation(intArrayOf(501,1,level,rate,0,500)+still)
            return
        }
        val frames=offlineFrames(l.mode,l.colors,l.weights,l.points,l.multi,prefs.getBoolean("baseFirst",true),prefs.getInt("gap2",0),prefs.getInt("gap3",0),rate)
        storeAnimation(intArrayOf(501,l.mode,level,rate,0,530)+frames)
    }
    fun launchLook(l:Look){
        accentHue.intValue=when{l.mode in 91..94->308;l.colors.distinct().size>=7->Math.floorMod(213+l.mode*31,360);else->l.colors.firstOrNull{it in 0..179}?.times(2)?:214}
        deferredLook=null
        if(l.mode<91 || l.mode in 95..99){
            pending=null
            if(!playing && !ready){deferredLook=l;return}
        }
        if(l.mode in 39..41)accentHue.intValue=214
        if(l.mode !in 91..94)speed=l.rate
        if(l.mode in 91..94){
            if((runningLook?.mode?:0) !in 91..94)beforeMusic=runningLook
        }else beforeMusic=null
        runningLook=l
        music=-1
        if(l.mode in 91..94){
            prefs.edit().putBoolean("musicActive",true).apply()
            music=l.mode-91
            sensitivity=l.rate
            command(intArrayOf(3,3,(music+1)*16+1,sensitivity,v/256,v%256,0,0,3,232))
        }else if(l.mode>=100){
            val id=l.mode-100
            scene=id
            paused=false
            prefs.edit().putInt("scene",id).apply()
            send(target,intArrayOf(501,id,level,l.rate,if(expand && grouped)1 else 0,700)+l.colors.toIntArray())
        }else{
            target="Todas"
            prefs.edit().putInt("points",l.points).putBoolean("varied",l.multi).putString("runBands",l.colors.joinToString(",")+"|"+l.weights.joinToString(",")).apply()
            toggle(l.mode,level,l.rate,(l.colors.firstOrNull()?:90)*2)
        }
    }
    LaunchedEffect(ready,deferredLook,lights.size){
        if(ready){if(lights.size==3)deferredLook?.let{launchLook(it)} else deferredLook=null}
    }
    fun openLooks(title:String,choices:List<Look>,copy:Boolean=false){isCopy=copy;heading=title;panel=choices
        val first=choices.first()
        if((first.mode>=100 || first.mode in 91..94) && available || lights.size==3){
            if(!playing || runningLook!=first)launchLook(first)
        }
    }
    if(panel.isNotEmpty())LookSheet(heading,panel,sheetClock,sheetList,layout,level,grouped,available,lights.size==3,favorites,
        {id->favorites=if(id in favorites)favorites-id else favorites+id;prefs.edit().putString("fav",favorites.joinToString(",")).apply()},
        {chosen=chosen+(heading to it);launchLook(it)},
        {level=it},
        if(isCopy)({val gone=panel.first();saved=saved-gone;prefs.edit().putStringSet("myLooks",saved.map{it.encode()}.toSet()).apply();panel=emptyList()})else null,
        {copy->saved=(saved+copy).distinct().sortedBy{it.title};prefs.edit().putStringSet("myLooks",saved.map{it.encode()}.toSet()).apply();section=1;panel=emptyList()},
        {current->
            val sound=chosen["Música"]?:Look("Ritmo",92,60,emptyList())
            panel=emptyList()
            runningLook=current
            launchLook(sound)
        },::localVersion,status,(ready || playing) && pending==null,{panel=emptyList()})
    var names by remember{mutableStateOf(prefs.all.filterKeys{it.startsWith("name.")}.mapValues{it.value.toString()})}
    fun name(key:String)=names["name.$key"]?:when(key){"Todas"->"Mis luces";"RSL8"->"Rodolfo";"M2-A"->"Cometa";"M2-B"->"Estrella";else->"Luz "+key}
    var groups by remember{mutableStateOf(prefs.getStringSet("groups",emptySet()).orEmpty().toSet())}
    var edit by remember{mutableStateOf("")}
    var picker by remember{mutableStateOf(false)}

    if(edit.isNotEmpty()){
        var draft by remember(edit){mutableStateOf(if(edit=="+")"" else name(edit))}
        var members by remember(edit){mutableStateOf(emptySet<String>())}
        ModalBottomSheet(onDismissRequest={edit=""}){
            Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                Text(if(edit=="+")"Crear grupo" else "Cambiar nombre",style=MaterialTheme.typography.headlineSmall)
                OutlinedTextField(draft,{draft=it.take(25)},singleLine=true,label={Text("Nombre")},modifier=Modifier.fillMaxWidth())
                if(edit=="+")lights.forEach{n->
                    val k=n.name.takeLast(4)
                    Surface({members=if(k in members)members-k else members+k},shape=RoundedCornerShape(16.dp)){
                        ListItem(headlineContent={Text(name(k))},trailingContent={Checkbox(k in members,null)})
                    }
                }
                Button({
                    val k=if(edit=="+")members.sorted().joinToString(",") else edit
                    if(edit=="+"){groups=groups+k;target=k}
                    names=names+("name.$k" to draft.trim())
                    prefs.edit().putString("name.$k",draft.trim()).putStringSet("groups",groups).apply()
                    edit=""
                },enabled=draft.isNotBlank() && (edit!="+" || members.size>=2),modifier=Modifier.fillMaxWidth()){Text("Guardar")}
                if(edit in groups)TextButton({
                    if(target==edit)target="Todas"
                    groups=groups-edit
                    prefs.edit().putStringSet("groups",groups).remove("name.$edit").apply()
                    names=names-("name.$edit")
                    edit=""
                }){Text("Quitar grupo")}

            }
        }
    }
    if(picker)ModalBottomSheet(onDismissRequest={picker=false}){
        Column(Modifier.fillMaxWidth().padding(16.dp)){
            (listOf("Todas")+groups+lights.map{it.name.takeLast(4)}).forEach{k->
                Surface({target=k;picker=false},shape=RoundedCornerShape(16.dp)){
                    ListItem(headlineContent={Text(name(k))},leadingContent={Icon(if(k=="Todas" || ',' in k)Icons.Rounded.Hub else Icons.Rounded.Lightbulb,null)},trailingContent={if(target==k)Icon(Icons.Rounded.Check,null)})
                }
            }
            TextButton({picker=false;edit="+"},enabled=lights.size>=2){Icon(Icons.Rounded.Add,null);Text("Crear grupo")}
        }
    }
    Scaffold(bottomBar={ NavigationBar {
        tabs.forEachIndexed { i,title ->
            val pop by androidx.compose.animation.core.animateFloatAsState(if(page==i)1.12f else .94f,spring(.56f,490f),label="Destino")
            NavigationBarItem(selected=i==page,onClick={navigate(i);feedback.performHapticFeedback(HapticFeedbackType.LongPress)},icon={Icon(icons[i],null,Modifier.graphicsLayer{scaleX=pop;scaleY=pop})},label={Text(title)})
        }

    }},topBar={TopAppBar(title={
        if(page>=2)Text(tabs[page],fontWeight=FontWeight.SemiBold)
        else Surface({picker=true},shape=CircleShape){
            Row(Modifier.padding(horizontal=8.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                Text(name(target),maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f,false),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                Icon(Icons.Rounded.ExpandMore,"Elegir luces")
            }
        }
    },actions={
        if(SoundState.playing>=0)TextButton({space=3}){Text("♫")}
        if((configuring && !playing) || pending!=null || scanning)CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp)

        if(playing)IconButton({toggle(-1,1,1,0)}){Icon(Icons.Rounded.Stop,"Detener efecto",tint=MaterialTheme.colorScheme.primary)}
        if(page==3 || !available)IconButton(onScan,enabled=ready){Icon(Icons.Rounded.BluetoothSearching,"Buscar luces")}
        else if(page!=2)IconButton({power=!power;command(intArrayOf(2,if(power)1 else 0))},enabled=available){Icon(Icons.Rounded.PowerSettingsNew,if(power)"Apagar" else "Encender",tint=if(power)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)}
    })}){ inset ->
    val verticalDrag by remember{derivedStateOf{sceneScroll.isScrollInProgress}}
    HorizontalPager(pager,Modifier.fillMaxSize().padding(inset),pageSpacing=10.dp,userScrollEnabled=page!=2 && (page!=0 || !verticalDrag)){page->
    val list=if(page==0)sceneScroll else androidx.compose.foundation.lazy.rememberLazyListState()
    Column(Modifier.fillMaxSize().graphicsLayer{
        val distance=kotlin.math.abs((pager.currentPage-page)+pager.currentPageOffsetFraction).coerceIn(0f,1f)
        scaleX=1f-.035f*distance;scaleY=scaleX;alpha=1f-.28f*distance
    }){
    if(page==0){
        val tabsOrder=listOf(0,3,1)
        val slide=androidx.compose.animation.core.animateFloatAsState(tabsOrder.indexOf(section).coerceAtLeast(0).toFloat(),spring(.73f,430f),label="Filtro")
        Box(Modifier.padding(horizontal=16.dp,vertical=4.dp).fillMaxWidth().height(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)){
            Box(Modifier.fillMaxHeight().fillMaxWidth(1f/3f).graphicsLayer{translationX=slide.value*size.width}.clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            Row(Modifier.fillMaxSize()){
                tabsOrder.forEachIndexed{idx,i->
                    val fg by animateColorAsState(if(section==i)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,label="Filtro")
                    Surface({if(section!=i){feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove);section=i;scope.launch{sceneScroll.scrollToItem(0)}}},Modifier.weight(1f).fillMaxHeight(),color=Color.Transparent,shape=CircleShape){
                        Box(contentAlignment=Alignment.Center){Text(listOf("Efectos","Colores","Guardados")[idx],color=fg,style=MaterialTheme.typography.labelLarge,maxLines=1)}
                    }
                }
            }
        }
    }
        if(page==0 && (status.startsWith("Guardando paso") || status.startsWith("Animación ·") || status.startsWith("Escena ") || status.startsWith("Envío interrumpido"))){
            Text(if(status.startsWith("Escena "))status.substringBefore(" · ") else status,Modifier.padding(horizontal=18.dp),style=MaterialTheme.typography.bodySmall)
        }
        if(page==0 && music>=0)beforeMusic?.let{previous->
            FilledTonalButton({launchLook(previous)},Modifier.fillMaxWidth().padding(horizontal=16.dp),enabled=available && ready && pending==null){
                Text("Volver a "+previous.title,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
    if(page==2){
        Drawing(hue,level,lights.size==3,send,canvas,route,::name,{level=it},gap2,gap3,activeMode==42,{guide(it)}){hue=it;accentHue.intValue=it}
    }else LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=list,contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){


        if((page==3 && tools) || status.startsWith("Activa Bluetooth") || status.contains("Error") || status.contains("agotado") || status.contains("No se pudo"))item{StatusCard(status,!ready)}
        if(!available && !scanning && page!=3 && page!=2)item{TextButton({navigate(3)}){Text("Revisar conexión")}}
        if(page==0 && section==0 && !playing && (runningLook?.mode?:0) in 101..180)item{
            FilledTonalButton({paused=!paused;command(intArrayOf(17,if(paused)1 else 0))},Modifier.fillMaxWidth(),enabled=available){
                Icon(if(paused)Icons.Rounded.PlayArrow else Icons.Rounded.Pause,null)
                Text(if(paused)"Continuar" else "Pausa")
            }
        }
        if(page==4){
            listOf(1,3,0,2).forEach{i->item(key="tool$i"){
                val label=listOf("Espacio","Ruleta","Mapa del árbol","Audio")[i]
                val icon=listOf(Icons.Rounded.Explore,Icons.Rounded.Casino,Icons.Rounded.Map,Icons.Rounded.MusicNote)[i]
                val touch=remember{androidx.compose.foundation.interaction.MutableInteractionSource()}
                val pressed by touch.collectIsPressedAsState()
                val pop=androidx.compose.animation.core.animateFloatAsState(if(pressed).95f else 1f,spring(.62f,450f),label="Herramienta")
                Surface({feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove);space=i},
                    Modifier.fillMaxWidth().graphicsLayer{scaleX=pop.value;scaleY=scaleX},interactionSource=touch,shape=RoundedCornerShape(26.dp)){
                    Row(Modifier.background(Brush.linearGradient(listOf(Color(cardColors[i+2]),Color(0xff151624)))).padding(21.dp),verticalAlignment=Alignment.CenterVertically){
                        Icon(icon,null,Modifier.size(38.dp),tint=listOf(Color(0xff92c5ff),Gold,Iris,Color(0xffffabc8))[i])
                        Text(label,Modifier.weight(1f).padding(start=18.dp),color=Color.White,style=MaterialTheme.typography.titleLarge)
                        Icon(Icons.Rounded.ChevronRight,null,tint=Color.White)
                    }
                }
            }}
        }
        if(page==3)item{FilledTonalButton({space=2},Modifier.fillMaxWidth()){Text("Calibrar el árbol")}}
        if(page==3)item{
            val context=androidx.compose.ui.platform.LocalContext.current
            var show by remember{mutableStateOf(false)}
            var start by remember{mutableIntStateOf(prefs.getInt("dailyStart",1020))}
            var end by remember{mutableIntStateOf(prefs.getInt("dailyEnd",0))}
            fun time(x:Int)="%02d:%02d".format(x/60,x%60)
            fun pick(x:Int,change:(Int)->Unit){
                android.app.TimePickerDialog(context,{_,h,m->change(h*60+m)},x/60,x%60,true).show()
            }
            fun applyDaily(action:Int){
                prefs.edit().putInt("dailyStart",start).putInt("dailyEnd",end).apply()
                send("Todas",intArrayOf(501,1,level,35,0,540,start,end,action))
            }
            OutlinedButton({show=!show},Modifier.fillMaxWidth()){Text("Horario diario")}
            androidx.compose.animation.AnimatedVisibility(show){
                Column(Modifier.fillMaxWidth().padding(10.dp)){
                    Text("Reemplaza las horas inactivas 2 y 3.",style=MaterialTheme.typography.bodySmall)
                    Row{
                        TextButton({pick(start){start=it}},Modifier.weight(1f)){Text("Encender "+time(start))}
                        TextButton({pick(end){end=it}},Modifier.weight(1f)){Text("Apagar "+time(end))}
                    }
                    val can=ready && lights.size==3 && pending==null && start!=end
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                        TextButton({applyDaily(2)},enabled=can){Text("Leer")}
                        TextButton({applyDaily(0)},enabled=can){Text("Desactivar")}
                        Button({applyDaily(1)},enabled=can){Text("Programar")}
                    }
                    if(status.startsWith("Horario"))Text(status,style=MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if(page==3)item{Transfer(route,ready)}
        if(page==0 && section==0){
            val bands=circuitPalette(null).toList()
            val sky=listOf(90,105,120,135,150,135,105,75)
            val fire=listOf(0,8,15,22,30,22,15,8)
            fun stars(name:String,base:Int,hot:Int,fade:Int,n:Int,rate:Int,dark:Boolean=false)=Look(name,if(dark)38 else 37,rate,listOf(base,hot,fade,base,base,base,base,base),points=n)
            val ice=listOf(255,105,120,255,110,120,255,100)
            val pearl=List(8){255}
            val dawn=listOf(158,175,14,32,62,87,112,138)
            val auroras=listOf(
                Look("Seda · bajar y volver",46,84,bands,true,1),
                Look("Aurora lenta",46,70,dawn,true,2),
                Look("Seda siempre encendida",46,85,bands,true,5),
                Look("Ondas sin apagar",46,82,dawn,true,6),
                Look("Doble arcoíris",46,91,bands,true,7),
                Look("Marea de regreso",46,88,dawn,true,8),
                Look("Cometa de seda",52,94,bands,true,3),
                Look("Tres olas",54,96,dawn,true,4),
                Look("Bruma acelerada",58,90,bands,true,2),
                Look("Amanecer pulsante",82,95,dawn,true,6),
                Look("Reflejos polares",46,82,ice,true,5),
                Look("Aurora de fuego",46,83,fire,true,6))
            val choices=listOf(
                "Aurora en espiral" to (auroras+spectra.mapIndexed{i,(name,p)->Look(name,46,72+i*2,p,true,1+i%8)}),
                "Arcoíris de seda" to spectra.mapIndexed{i,(name,p)->Look(name,if(i%3==2)99 else 29,52+3*i,p,false,1)},
                "Banderas" to flags,
                "Fantasía polar" to listOf(
                    Look("Cielo eléctrico",29,81,spectra[4].second,true,6),
                    Look("Gotas de cristal",97,88,spectra[2].second,points=6),
                    Look("Luz de bengala",38,77,listOf(0,25,10,0,0,0,0,0),points=8),
                    Look("Reflejo de luna",32,82,spectra[8].second),
                    Look("Pulsos de coral",1,64,listOf(7)),
                    Look("Cometa caribeño",52,93,spectra[9].second,true,2),
                    Look("Órbita de cobre",46,85,spectra[11].second,true,7),
                    Look("Oleaje de cuarzo",31,77,spectra[1].second),
                    Look("Eclipse gemelo",29,76,spectra[10].second,true,3),
                    Look("Lluvia cruzada",98,85,spectra[6].second,points=8)),
                "Clásicos" to (listOf(1,19)+(1..80).filter{it!=1 && it!=19}).map{original(it)},
                "Espirales" to (auroras.take(4)+listOf(
                    Look("Punta · ida y vuelta",46,90,bands),
                    Look("Arcoíris progresivo",44,90,bands),
                    Look("Aurora de jade",45,85,listOf(56,73,90,108,127,112,89,68)),
                    Look("Doble arcoíris",55,97,listOf(0,35,85,135,0,35,85,135)),
                    Look("Arcoíris pulsante",79,97,bands),
                    Look("Cometa multicolor",51,93,bands),
                    Look("Bruma de luna",52,72,listOf(120,108,95,255,100,110,125,140)),
                    Look("Seda de coral",52,83,listOf(170,0,8,18,30,18,8,0)),
                    Look("Boreal",51,65,listOf(75,85,90,105,115,130,140,150)),
                    Look("Aurora descendente",46,90,sky),
                    Look("Lluvia de seda",44,92,bands),
                    Look("Fuego acelerado",55,98,fire),
                    Look("Marea de regreso",45,85,sky),
                    Look("Pétalos al centro",47,86,listOf(140,150,160,170,0,170,160,140)),
                    Look("Supernova",61,96,bands),
                    Look("Cometa polar",51,95,listOf(120,110,105,255,105,110,115,120)),
                    Look("Cascada de neón",54,96,bands),
                    Look("Latido carmesí",79,94,fire),
                    Look("Tres pulsos",89,100,sky),
                    Look("Atardecer lento",70,88,fire),
                    Look("Despegue",64,100,bands))),
                "Ondas continuas" to listOf(
                    Look("Arcoíris lento",29,57,bands,true,1),Look("Aurora de ida y vuelta",29,75,dawn,true,2),Look("Doble seda",29,82,bands,true,5),
                    Look("Arcoíris viajero",29,98,bands,true,1),
                    Look("Oleaje de regreso",99,94,bands,true,2),
                    Look("Espejo boreal",29,95,sky,true,3),
                    Look("Corrientes opuestas",29,96,bands,true,4),
                    Look("Doble ola",99,98,bands,true,5),
                    Look("Aurora ondulante",29,96,sky,true,6),
                    Look("Carrera de colores",29,100,bands,true,7),
                    Look("Cuatro mareas",99,90,bands,true,8),
                    Look("Fuego y oro",29,96,fire,true,6),
                    Look("Océano helado",99,88,ice,true,1)),
                "Auroras" to listOf(
                    Look("Seda lenta",29,56,bands),Look("Degradado inverso",99,72,dawn),
                    Look("Arcoíris ondulante",29,92,bands),
                    Look("Cortinas de jade",29,84,listOf(60,68,80,105,122,98,87,75),points=4),
                    Look("Cielo de Islandia",99,72,sky,points=7),
                    Look("Crepúsculo",29,81,listOf(120,136,150,163,0,12,22,10),points=5),
                    Look("Velo boreal",99,82,listOf(115,110,90,70,92,110,125,146),points=6)),
                "Lluvia" to listOf(
                    Look("Gotas al cielo",95,83,ice,points=5),
                    Look("Llovizna azul",96,72,ice,points=7),
                    Look("Nieve al revés",95,64,pearl,points=6),
                    Look("Hilos de plata",97,80,pearl,points=4),
                    Look("Cruce de estrellas",98,90,ice,points=8),
                    Look("Lluvia arcoíris",95,84,bands,points=5),
                    Look("Gotas de aurora",97,72,dawn,points=7),
                    Look("Lluvia de confeti",96,96,bands,points=8),
                    Look("Ríos de neón",97,88,bands,points=6),
                    Look("Luciérnagas",98,62,fire,points=5),
                    Look("Chispas de cobre",95,98,fire,points=7),
                    Look("Una gota",96,81,ice,points=1)),
                "Seda viva" to listOf(
                    Look("Arcoíris pausado",29,60,dawn),Look("Seda de ida y vuelta",31,72,bands),
                    Look("Arcoíris de seda",29,90,bands),
                    Look("Regreso de seda",99,90,bands),
                    Look("Doble arcoíris",29,97,listOf(0,35,85,135,0,35,85,135)),
                    Look("Marea polar",99,72,ice),
                    Look("Aurora líquida",29,88,sky),
                    Look("Noche violeta",99,80,listOf(115,125,145,160,145,130,120,110)),
                    Look("Lava lenta",29,35,fire),
                    Look("Corazón en movimiento",29,87,bands,points=2),
                    Look("Extremos vivos",99,80,sky,points=3),
                    Look("Trenza de colores",29,93,bands,points=4),
                    Look("Ventana de luz",29,94,bands,points=5),
                    Look("Oleaje de hielo",99,84,ice,points=6),
                    Look("Dos corrientes",29,98,bands,points=7),
                    Look("Cruce de cometas",29,90,bands,points=8),
                    Look("Órbita de cobre",99,87,fire,points=5),
                    Look("Trenza polar",99,80,ice,points=4),
                    Look("Jardín de jade",29,82,listOf(45,60,75,90,100,80,67,55))),
                "Espiral clásica" to listOf(Look("Bajar y volver",8,75,listOf(90)),Look("Paseo",8,12,listOf(20)),Look("Amanecer",8,52,listOf(15)),Look("Rápida",8,86,listOf(150)),Look("Turbo",8,100,listOf(120))),
                "Arcoíris" to listOf(Look("Giro de seda",19,64,bands),Look("Seda lenta",19,12,bands),Look("Seda veloz",19,98,bands),Look("Seda inversa",30,76,bands),Look("Ida y vuelta",31,82,bands),Look("Espejo",32,68,bands),Look("Tres vueltas",33,77,bands),original(19),original(1),Look("Doble hélice",19,70,listOf(0,45,90,135,0,45,90,135)),Look("Vuelta polar",19,56,listOf(90,105,120,135,150,120,105,90)),Look("Cielo de fuego",19,68,listOf(0,15,30,15,0,165,150,165)),Look("Ciclo cromático",25,45,listOf(0)),Look("Degradado lento",14,25,bands),Look("Degradado rápido",15,72,bands),Look("Sentido inverso",16,55,bands),Look("Regreso suave",17,30,bands),Look("Aurora",14,20,sky),Look("Atardecer",15,65,fire),Look("Neón",17,82,listOf(150,120,90,60,90,120,150,135))),
                "Destellos" to listOf(stars("Noche azul",120,255,99,5,62),stars("Azul profundo",115,93,105,8,84),stars("Azul entre estrellas",120,110,130,6,72,true),stars("Nieve lenta",112,255,102,2,18),stars("Diamantes",122,255,94,8,96),stars("Cielo violeta",132,155,118,7,65),stars("Esmeraldas",64,89,76,6,55),stars("Oro y cobre",9,29,19,5,46),stars("Luciérnagas doradas",14,25,10,3,35,true),stars("Rosa eléctrico",151,255,166,6,79),stars("Confeti polar",115,150,86,8,70)),
                "Pulso y parpadeo" to listOf(Look("Respirar",1,45,listOf(150)),Look("Parpadeo",20,70,listOf(0)),Look("Doble latido",21,63,listOf(0)),Look("Destello suave",22,60,listOf(30)),Look("Vela cálida",23,75,listOf(18)),Look("Marea",24,34,listOf(120)),Look("Vaivén de color",26,55,listOf(120)),Look("Respirar en arcoíris",27,65,listOf(0)),Look("Seis escalones",28,44,listOf(15))),
                "Movimiento" to listOf(Look("Punto",6,55,listOf(pointHue/2)),Look("Contracorriente",34,77,listOf(90),points=3),Look("Rebote",35,92,listOf(15)),Look("Dúos viajeros",36,72,listOf(150),points=3),Look("Cinco de regreso",34,93,listOf(60),points=5),Look("Cinco en fila",18,79,listOf(0),points=5),Look("Dos puntos",6,62,listOf(15),points=2),Look("Cinco repartidos",6,78,listOf(0),points=5),Look("Constelación",6,84,listOf(120),points=8),Look("Estela",7,48,listOf(90)),Look("Cometas",7,76,listOf(150),points=3),Look("Luciérnagas",7,32,listOf(30),points=6),Look("Tres faros",6,45,listOf(30),points=3),Look("Estelas gemelas",7,68,listOf(120),points=2),Look("Bajar y volver",8,88,listOf(60))),
                "Paisajes" to listOf(Look("Océano lunar",30,42,listOf(88,96,105,121,130,118,108,92)),Look("Cerezo",31,54,listOf(152,160,170,0,9,0,172,160)),Look("Bosque de menta",32,55,listOf(52,66,76,82,90,81,69,58)),Look("Solsticio",19,34,listOf(0,6,12,19,26,18,12,7)),Look("Vía láctea",33,80,listOf(110,127,144,160,140,116,96,102)),Look("Laguna",19,60,listOf(68,78,86,92,101,90,84,72))),
                "Entre tiras" to listOf(Look("Ola",2,48,listOf(120)),Look("Alternar",3,55,listOf(0)),Look("Mezcla",4,60,listOf(150)),Look("Giro multicolor",0,55,emptyList()),Look("Ola multicolor",2,60,listOf(0),true),Look("Contraste",3,70,listOf(120),true),Look("Oleaje lento",2,14,listOf(94)),Look("Cambio de guardia",3,92,listOf(21)),Look("Carrusel",4,84,listOf(139),true)),
                "Franjas de color" to listOf(Look("Ocho franjas",5,52,fire),Look("Arcoíris por bloques",10,60,bands),Look("Avance de 5",11,68,bands),Look("Regreso de 2",13,56,bands),Look("Regreso de 5",12,70,bands),Look("Aurora",5,40,sky),Look("Océano",10,48,sky),Look("Brasas",12,78,fire))
            )
            (choices+collections.map{(name,ids)->name to ids.map{adapted[it]?:original(it)}}).forEachIndexed{i,(title,options)->item(key="featured$i"){
                val pick=chosen[title]?.takeIf{c->options.any{it.title==c.title}}?:options.first()
                val presets=remember(title){collectionMix(title)}
                val current=chosen[title]?.takeIf{c->presets.any{it.title==c.title}}?:pick
                LookCard(title,options.size+presets.size,current,clock,i,if(current.mode>=100)available else lights.size==3,{launchLook(current)}){openLooks(title,listOf(current)+(options+presets).filterNot{it.title==current.title})}
            }}
        }
        if(page==0 && section==3){
            val tones=listOf("Rojos" to 0,"Naranjas" to 15,"Amarillos" to 30,"Verdes" to 60,"Turquesas" to 90,"Azules" to 120,"Morados" to 135,"Rosas" to 150)
            tones.forEachIndexed{i,(title,c)->item(key="color$c"){
                val options=remember(c){listOf("Respirar" to 1,"Parpadeo" to 20,"Doble latido" to 21,"Destello suave" to 22,"Vela" to 23,"Marea" to 24,"Ola" to 2,"Alternar" to 3,"Vaivén" to 26,"Respirar en colores" to 27,"Escalones" to 28,"Rebote" to 35,"En reversa" to 34,"En parejas" to 36,"Estela" to 7,"Llenar y vaciar" to 8).map{(n,m)->Look(n,m,if(m==20)76 else 50,listOf(c))}}
                val pick=chosen[title]?:options[i%6]
                LookCard(title,options.size,pick,clock,i,lights.size==3,{launchLook(pick)}){openLooks(title,listOf(pick)+options.filterNot{it.mode==pick.mode})}
            }}
        }
        if(page==0 && section==1){
            if(section==1){
                if(saved.isEmpty() && favorites.isEmpty())item{Text("Personaliza una variante o marca una escena con ♥.")}
                items(saved.size,key={ "saved:"+saved[it].encode() }){i->
                    val look=saved[i]
                    LookCard(look.title,1,look,clock,i,if(look.mode in 91..94 || look.mode>=100)available else lights.size==3,{launchLook(look)}){openLooks(look.title,listOf(look),true)}
                }
            }
            item{
                if(favorites.isNotEmpty()){
                var showShapes by remember {mutableStateOf(false)}
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("Guardadas",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                    TextButton({showShapes=!showShapes}){
                        Text(listOf("Pino","Guirnalda","Palmera","Valla","Fotos","Corona","Arcoíris")[layout])
                        Icon(Icons.Rounded.ExpandMore,"Vista previa")
                    }
                }
                androidx.compose.animation.AnimatedVisibility(showShapes){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    listOf(R.drawable.line_tree_pine,R.drawable.line_activity,R.drawable.line_tree_palm,R.drawable.line_fence,R.drawable.line_images,R.drawable.line_circle_dot,R.drawable.line_rainbow).forEachIndexed{i,glyph->
                        Surface(onClick={showShapes=false;layout=i;prefs.edit().putInt("layout",i).apply()},shape=CircleShape,color=if(layout==i)MaterialTheme.colorScheme.primaryContainer else Color.Transparent){
                            Icon(androidx.compose.ui.res.painterResource(glyph),listOf("Pino","Guirnalda","Palmera","Valla","Fotos","Corona","Arcoíris")[i],Modifier.padding(9.dp).size(21.dp),tint=if(layout==i)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            }
            }
            if(section==1)item{
                if(favorites.size<2)Spacer(Modifier.height(0.dp))
                else{
                Text("Intervalo · $interval s")
                ControlSlider(interval.toFloat(),{interval=it.toInt()},valueRange=5f..120f,enabled=ready)
                Button({command(intArrayOf(25,1,interval)+favorites.toIntArray())},enabled=ok && favorites.size in 2..14){Text("Bucle · 2 a 14 favoritos")}

                    TextButton({command(intArrayOf(25,0,interval))},enabled=ok){Text("Detener bucle")}
                }
            }
            val variants=favorites.filter{it in 1..80}.map{original(it)}
            if(variants.isNotEmpty())item(key="liked"){
                val pick=chosen["Favoritas"]?.takeIf{it.mode-100 in favorites}?:variants.first()
                LookCard("Favoritas",variants.size,pick,clock,4,available,{launchLook(pick)}){openLooks("Favoritas",listOf(pick)+variants.filterNot{it.mode==pick.mode})}
            }
        }

        if(page==1)item{
            Card(shape=RoundedCornerShape(26.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
            Column(Modifier.fillMaxWidth().padding(16.dp).animateContentSize(spring(dampingRatio=0.83f)),verticalArrangement=Arrangement.spacedBy(5.dp)){

            if(page==1){
                var wide by remember{mutableStateOf(prefs.getBoolean("wideWheel",false))}
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center){
                    listOf("Esencial","Ampliada").forEachIndexed{i,title->
                        Surface({wide=i==1;prefs.edit().putBoolean("wideWheel",wide).apply()},shape=CircleShape,color=if(wide==(i==1))MaterialTheme.colorScheme.secondaryContainer else Color.Transparent){
                            Text(title,Modifier.padding(horizontal=18.dp,vertical=9.dp),style=MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Wheel(hue,saturation,wide){hue=it;saturation=100;paint()}
                Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    listOf(36 to 35,0 to 0,214 to 24).forEachIndexed{i,(h,s)->
                        val selected=hue==h && saturation==s
                        Surface({hue=h;saturation=s;paint()},enabled=available,modifier=Modifier.weight(1f),shape=RoundedCornerShape(18.dp),color=if(selected)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant){
                            Column(Modifier.padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
                                Box(Modifier.size(26.dp).clip(CircleShape).background(Color.hsv(h.toFloat(),s/100f,1f)),contentAlignment=Alignment.Center){if(selected)Icon(Icons.Rounded.Check,null,Modifier.size(16.dp),tint=Color.Black)}
                                Text(listOf("Cálido","Neutro","Frío")[i],style=MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
            Text("Brillo · $level %",style=MaterialTheme.typography.labelLarge)
            ControlSlider(level.toFloat(),{level=it.toInt()},valueRange=1f..100f,onValueChangeFinished={adjust()})
            if(page==1){
                var fine by remember{mutableStateOf(false)}
                TextButton({fine=!fine}){Icon(Icons.Rounded.Tune,null);Spacer(Modifier.width(8.dp));Text("Ajuste fino")}
                if(fine){
                    Text("Tono")
                    ControlSlider(hue.toFloat(),{hue=it.toInt()},valueRange=0f..359f,onValueChangeFinished={paint()})
                    Text("Saturación")
                    ControlSlider(saturation.toFloat(),{saturation=it.toInt()},valueRange=0f..100f,onValueChangeFinished={paint()})
            val rgb=android.graphics.Color.HSVToColor(floatArrayOf(hue.toFloat(),saturation/100f,level/100f))
            val channels=listOf(android.graphics.Color.red(rgb),android.graphics.Color.green(rgb),android.graphics.Color.blue(rgb))
            var editRgb by remember {mutableStateOf(false)}
            TextButton({editRgb=!editRgb}){Text("RGB · "+channels.joinToString(" / "))}
            if(editRgb)channels.forEachIndexed{ index,value ->
                Text(listOf("Rojo","Verde","Azul")[index]+" · "+value)
                ControlSlider(value.toFloat(),{newValue->
                    val c=channels.toMutableList()
                    c[index]=newValue.toInt()
                    val hsv=FloatArray(3)
                    android.graphics.Color.RGBToHSV(c[0],c[1],c[2],hsv)
                    hue=hsv[0].toInt().coerceIn(0,359)
                    saturation=(hsv[1]*100+0.5f).toInt()
                    level=(hsv[2]*100+0.5f).toInt().coerceIn(1,100)
                },valueRange=0f..255f,onValueChangeFinished={paint()})
            }

            }
            }
            }}
        }
        if(page==0 && section==0)item{
            val options=listOf("Energía","Ritmo","Ondas","Espectro").flatMapIndexed{i,n->listOf(Look(n,91+i,60,emptyList()),Look("$n · suave",91+i,28,emptyList()),Look("$n · sensible",91+i,90,emptyList()))}
            val pick=chosen["Música"]?:options[music.coerceIn(0,3)*3]
            LookCard("Música",options.size,pick,clock,3,available,{launchLook(pick)}){openLooks("Música",listOf(pick)+options.filterNot{it.title==pick.title})}
        }

        if(page==3){
            item{
                var setup by remember{mutableStateOf(false)}
                OutlinedButton({setup=true},Modifier.fillMaxWidth(),enabled=ready){Text("Configurar direcciones Bluetooth")}
                if(setup){
                    var data by remember{mutableStateOf(controllers.toMap())}
                    val valid=data.values.toSet().size==3 && data.values.all{android.bluetooth.BluetoothAdapter.checkBluetoothAddress(it)}
                    AlertDialog(onDismissRequest={setup=false},title={Text("Tus tres tiras")},text={
                        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){
                            item{Text("Introduce las direcciones BLE de tus controladores. Usa RSL8 para el modelo diferente.")}
                            items(3){i->
                                val id=controllers.keys.elementAt(i)
                                OutlinedTextField(data.getValue(id),{data=data+(id to it.trim().uppercase().take(17))},label={Text(name(id)+" · "+id)},placeholder={Text("AA:BB:CC:DD:EE:FF")},singleLine=true)
                            }
                        }
                    },confirmButton={TextButton({
                        val e=prefs.edit()
                        data.forEach{(id,mac)->controllers[id]=mac;e.putString("device.$id",mac)}
                        e.apply();setup=false;onScan()
                    },enabled=valid){Text("Guardar y buscar")}},dismissButton={TextButton({setup=false}){Text("Cancelar")}})
                }
            }
            item{
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("Mis grupos",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    TextButton({edit="+"},enabled=lights.size>=2){Icon(Icons.Rounded.Add,null);Text("Crear grupo")}
                }
                (listOf("Todas")+groups).forEach{k->
                    Surface({target=k},Modifier.fillMaxWidth().padding(vertical=3.dp),shape=RoundedCornerShape(20.dp),color=if(target==k)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface){
                        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            Icon(Icons.Rounded.Hub,null)
                            Column(Modifier.weight(1f)){
                                Text(name(k),fontWeight=FontWeight.SemiBold)
                                Text(if(k=="Todas")"${lights.size} de 3 detectadas" else k.split(",").joinToString(" · "){name(it)},style=MaterialTheme.typography.bodySmall)
                            }
                            IconButton({edit=k}){Icon(Icons.Rounded.Edit,"Cambiar nombre")}
                        }
                    }
                }
                if(grouped){
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    FilterChip(expand,{expand=true;if(available)play();prefs.edit().putBoolean("expand",true).apply()},{Text("Expandir")},enabled=ready)
                    FilterChip(!expand,{expand=false;if(available)play();prefs.edit().putBoolean("expand",false).apply()},{Text("Sincronizar")},enabled=ready)
                }

                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("Orden de las tiras",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    TextButton(onScan,enabled=ready){Text(if(scanning)"Buscando…" else "Buscar")}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    route.forEachIndexed{i,id->
                        val tint=listOf(Color(0xffff6669),Color(0xff47dc88),Color(0xff669dff))[i]
                        Surface(Modifier.weight(1f),shape=RoundedCornerShape(14.dp),color=tint.copy(.13f)){
                            Row(Modifier.padding(9.dp),verticalAlignment=Alignment.CenterVertically){
                                Box(Modifier.size(9.dp).clip(CircleShape).background(tint))
                                Spacer(Modifier.width(6.dp))
                                Text(name(id),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                TextButton({send("Todas",intArrayOf(99,1,0,0,3,232,v/256,v%256))},enabled=ready && lights.size==3){
                    Icon(Icons.Rounded.Visibility,null);Text("  Identificar por color")
                }
            }
            itemsIndexed(route,key={_,id->"tramo"+id}){index,id->
                val address=controllers.getValue(id)
                val present=lights.any{it.address==address}
                val key="reverse"+id
                var reversed by remember(key){mutableStateOf(prefs.getBoolean(key,false))}
                Surface(Modifier.fillMaxWidth().animateItem(),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surfaceVariant){
                    Column(Modifier.padding(horizontal=12.dp,vertical=6.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Surface({if(present)target=id},Modifier.weight(1f),color=Color.Transparent){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Box(Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),contentAlignment=Alignment.Center){Text("${index+1}",fontWeight=FontWeight.Bold)}
                                    Column(Modifier.padding(start=9.dp)){
                                        Text(name(id),fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                                        Text(id+if(present)"  ·  ${index*200+1}–${index*200+200}" else "  ·  Sin señal",style=MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            IconButton({edit=id}){Icon(Icons.Rounded.Edit,"Renombrar "+name(id))}
                            IconButton({onMove(index,-1)},enabled=ready && index>0){Icon(Icons.Rounded.ArrowUpward,"Subir "+name(id))}
                            IconButton({onMove(index,1)},enabled=ready && index<2){Icon(Icons.Rounded.ArrowDownward,"Bajar "+name(id))}
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            listOf(false,true).forEach{rev->
                                FilterChip(reversed==rev,{reversed=rev;prefs.edit().putBoolean(key,rev).apply();feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)},label={Text(if(rev)"Punta → USB" else "USB → Punta")},leadingIcon=if(rev==reversed){{Icon(Icons.Rounded.Check,null,Modifier.size(16.dp))}}else null,enabled=ready,modifier=Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            item{
                Text("Tramos verticales",style=MaterialTheme.typography.titleLarge)
                Text("Quedan ${600-gap2-gap3} en la espiral.",style=MaterialTheme.typography.bodySmall)
                for(j in 2..3){
                    val count=if(j==2)gap2 else gap3
                    fun change(n:Int){
                        if(n==count)return
                        if(j==2)gap2=n else gap3=n
                        prefs.edit().putInt("gap$j",n).apply()
                        if(activeMode==42 || activeMode==9)guide(activeMode)
                    }
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(name(route[j-1])+" · $count LED",Modifier.weight(1f))
                        TextButton({change(count-1)},enabled=count>0){Text("−1")}
                        TextButton({change(count+1)},enabled=count<60){Text("+1")}
                    }
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        items(10){i->FilterChip(count==5*i,{change(5*i)},{Text((5*i).toString())})}
                    }
                }
                Text("Inicio en color · final en blanco",style=MaterialTheme.typography.bodySmall)
                FilledTonalButton({guide(if(activeMode==42)-1 else 42)},Modifier.fillMaxWidth(),enabled=lights.size==3 && (ready || playing)){Text(if(activeMode==42)"Detener guía" else "Iluminar guía")}
            }
            item{
                val testing=activeMode==9
                val pos=circuitProgress?.value?:-1
                Text("Uniones",style=MaterialTheme.typography.titleMedium)
                Text(if(testing && pos>=0){val i=if(pos<16)0 else 1;name(route[i])+" → "+name(route[i+1])}else "Un punto blanco cruza de una tira a la siguiente.",style=MaterialTheme.typography.bodySmall)
                FilledTonalButton({target="Todas";toggle(if(testing)-1 else 9,level,35,0)},Modifier.fillMaxWidth(),enabled=lights.size==3 && (ready || playing)){
                    Icon(if(testing)Icons.Rounded.Stop else Icons.Rounded.PlayArrow,null)
                    Text(if(testing)"Detener prueba" else "Probar uniones")
                }
            }
            item{ TextButton({tools=!tools}){Text(if(tools)"Ocultar ajustes" else "Ajustes avanzados")} }
            if(tools){
            item{

            Button({send(target,intArrayOf(1))},enabled=ok){Text("Leer estado")}
            if(restore!=null && restore.size>=6)TextButton({send("Todas",restore.copyOf())},enabled=ready && lights.size==3){Text("Recuperar escena nativa")}
            Text("Desfase sin móvil",style=MaterialTheme.typography.titleMedium)
            Text("+ adelanta · − retrasa",style=MaterialTheme.typography.bodySmall)
            route.forEach{id->
                val key="sequencePhase."+id
                var offset by remember(key){mutableIntStateOf(prefs.getInt(key,0))}
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(name(id),Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                    TextButton({offset--;prefs.edit().putInt(key,offset).apply()},enabled=ready && offset> -4){Text("−")}
                    Text(if(offset>0)"+$offset" else offset.toString())
                    TextButton({offset++;prefs.edit().putInt(key,offset).apply()},enabled=ready && offset<4){Text("+")}
                }
            }
            TextButton({lastSequence?.let{storeAnimation(it.copyOf());navigate(0)}},enabled=ready && lights.size==3 && lastSequence?.size==4806){Text("Reenviar con ajustes")}
            var match by remember {mutableStateOf(prefs.getBoolean("match",true))}
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Calibrar tonos y blancos",Modifier.weight(1f))
                Switch(match,{match=it;prefs.edit().putBoolean("match",it).apply()})
            }
            Text("Corrección RSL8 · $trim°")
            ControlSlider(trim.toFloat(),{trim=it.toInt()},onValueChangeFinished={prefs.edit().putInt("trim",trim).apply()},valueRange=-45f..45f,enabled=ready)

            Text("Enfriar blanco de RSL8")
            var cool by remember{mutableIntStateOf(prefs.getInt("cool",if(level==1 && match)23 else 0))}
            ControlSlider(cool.toFloat(),{cool=it.toInt()},valueRange=0f..25f,onValueChangeFinished={
                prefs.edit().putInt("cool",cool).apply()
                if(lights.size==3)send("Todas",intArrayOf(501,1,level,speed,0,3,1,0,0,0,0,v/256,v%256))
            })

            }

            item{
            OutlinedButton(onConfigure,enabled=ready && lights.size==3){Text("Probar posición de las tres")}
            OutlinedButton({send("Todas",intArrayOf(99,1,0,0,3,232,v/256,v%256))},enabled=ready && lights.size==3 && target=="Todas"){Text("Ver orden · rojo, verde, azul")}
            var auditDialog by remember { mutableStateOf(false) }
            if(auditDialog) AlertDialog(onDismissRequest={auditDialog=false},title={Text("Probar las 80 escenas")},text={Text("La app desconectará las tiras después de cada escena. Hasta 10 minutos con el brillo actual limitado al 37 %. Puede haber destellos. Sal de la app para detener la prueba.")},confirmButton={TextButton({auditDialog=false;send("Todas",intArrayOf(501,80,level.coerceIn(1,37),45,if(expand)1 else 0,601))},enabled=ok){Text("Iniciar prueba")}},dismissButton={TextButton({auditDialog=false}){Text("Cancelar")}})
            if(target=="Todas") TextButton({auditDialog=true},enabled=ok){Text("Verificar 80 escenas")}

            }
            if(logs.isNotEmpty())item { ProtocolLog(logs) }

            }
        }
    }}}}
}
@Composable
private fun EmptyState() {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)) {
        Column(
            Modifier.padding(vertical = 28.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Text("Aún no hay luces", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Activa Bluetooth y busca Hello Fairy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusCard(text: String, active: Boolean) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            AnimatedContent(targetState = active, label = "status") { busy ->
                Icon(if (busy) Icons.Rounded.WifiTethering else Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ProtocolLog(lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("DIAGNÓSTICO", style = MaterialTheme.typography.labelSmall, letterSpacing = 1.8.sp, color = MaterialTheme.colorScheme.primary)
        Surface(Modifier.fillMaxWidth(), color = Color(0xFF0A1119), contentColor = Color(0xFFB9D6D0), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                lines.forEach { Text(it, style = MaterialTheme.typography.labelSmall, fontSize = 11.sp, lineHeight = 15.sp) }
            }
        }
    }
}

private fun ByteArray.hex(): String = joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

@Composable
private fun Wheel(hue:Int,saturation:Int=100,wide:Boolean=false,select:(Int)->Unit){
    fun swatch(h:Int,s:Int):Color = if(h==150 && s==100) Color(0xff00965b) else Color.hsv(h.toFloat(),s/100f,1f)
    val haptic=LocalHapticFeedback.current
    val currentSelect by rememberUpdatedState(select)
    val tones=remember(wide){if(wide) List(24){it*15} else listOf(0,30,60,120,150,180,240,270,300)}
    val step=360f/tones.size
    val selected=tones.indices.minByOrNull{minOf(abs(tones[it]-hue),360-abs(tones[it]-hue))}?:0
    val angle by androidx.compose.animation.core.animateFloatAsState(selected*step,spring(0.84f,400f),label="Tono")
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        val centerColor by animateColorAsState(swatch(hue,saturation),label="Muestra")
        Canvas(Modifier.size(238.dp).pointerInput(wide){
            awaitEachGesture {
                val down=awaitFirstDown()
                var lastTone=-1
                fun pick(p:Offset){
                    val a=p.x-size.width/2
                    val b=p.y-size.height/2
                    if(hypot(a,b) in size.width*.25f..size.width*.51f){
                        val next=tones[((atan2(b,a)*180/PI+450)/step).roundToInt()%tones.size]
                        if(next!=lastTone){lastTone=next;haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);currentSelect(next)}
                    }
                }
                val radius=(down.position-Offset(size.width/2f,size.height/2f)).getDistance()
                if(radius !in size.width*.25f..size.width*.51f)return@awaitEachGesture
                down.consume()
                pick(down.position)
                drag(down.id){it.consume();pick(it.position)}
            }
        }){
            val r=size.minDimension*.39f
            repeat(tones.size){i->drawArc(swatch(tones[i],100),i*step-90f-step/2+1f,step-2f,false,center-Offset(r,r),androidx.compose.ui.geometry.Size(r*2,r*2),style=Stroke(r*.45f))}
            val a=angle*PI/180
            val dot=center+Offset(sin(a).toFloat()*r,-cos(a).toFloat()*r)
            if(saturation>40){
            drawCircle(Color.Black,11.dp.toPx(),dot)
            drawCircle(Color.White,9.dp.toPx(),dot)
            }
            drawCircle(Brush.radialGradient(listOf(centerColor,centerColor.copy(alpha=.82f)),radius=r*.62f),r*.61f)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Drawing(hue:Int,level:Int,ready:Boolean,send:(String,IntArray)->Unit,canvas:MutableState<IntArray>,route:List<String>,name:(String)->String,brightness:(Int)->Unit,gap2:Int,gap3:Int,guiding:Boolean,guide:(Int)->Unit,select:(Int)->Unit){
    val prefs=androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("studio",0)
    var pixels by canvas
    var grid by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(false)}
    var rotate by remember{mutableStateOf(false)}
    var angle by androidx.compose.runtime.saveable.rememberSaveable{mutableFloatStateOf(0f)}
    var base by remember{mutableStateOf(prefs.getBoolean("baseFirst",true))}
    var left by remember{mutableStateOf(prefs.getBoolean("leftHand",false))}
    var turns by remember{mutableIntStateOf(prefs.getInt("wraps",16).coerceIn(6,28))}
    var tools by remember{mutableStateOf(false)}
    var palette by remember{mutableStateOf(false)}
    var cursor by remember{mutableIntStateOf(-1)}
    var special by remember{mutableIntStateOf(-1)}
    val pen=if(special<0)hue/2 else special
    val undo=remember{mutableStateListOf<IntArray>()}
    val feedback=LocalHapticFeedback.current
    val latest by rememberUpdatedState(level)
    val transmit by rememberUpdatedState(send)
    val online by rememberUpdatedState(ready)
    fun push(force:Boolean=false){
        if(online)transmit("Todas",intArrayOf(501,1,latest,35,1,if(force)501 else 500)+pixels)
    }
    fun commit(before:IntArray?){
        if(before!=null){if(undo.size>=30)undo.removeAt(0);undo.add(before)}
        val edit=prefs.edit()
        if(!prefs.contains("archive") && prefs.contains("art"))edit.putString("archive",prefs.getString("art",""))
        edit.putString("art",pixels.joinToString(",")).apply()
        push()
    }
    fun replace(a:IntArray){val old=pixels;pixels=a;commit(old)}
    fun color(c:Int)=when(c){254->Color(0xff425062);255->Color.White;else->Color.hsv(c*2f,1f,1f)}
    fun pick(c:Int){special=if(c>=180)c else -1;if(c<180)select(2*c);rotate=false;feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)}
    val path=remember(gap2,gap3){Path600(gap2,gap3)}
    val display=if(guiding)remember(path,base,turns,left){guideFrame(path,base,turns,left)} else pixels
    TreeMapState.setup(prefs,route)
    val mounted=remember(path,base,left,turns,TreeMapState.revision,route,guiding){layoutTree(path,base,turns,left,if(guiding)emptyMap() else TreeMapState.points(prefs))}
    val points=remember(grid,angle,mounted){if(grid)gridBulbs().filter{it.id in path.ids} else mounted.map{it.bulb(angle)}.sortedBy{it.z}}
    val projected by rememberUpdatedState(points)
    val swatches=remember{listOf(0,15,30,60,76,90,105,120,137,150,165,255)+List(36){it*5}.filterNot{it in listOf(0,15,30,60,90,105,120,150,165)}}
    Column(Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=4.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            TextButton({grid=!grid;rotate=false}){Icon(if(grid)Icons.Rounded.GridView else Icons.Rounded.Park,null);Text(if(grid)" Matriz" else " Pino 3D")}
            Spacer(Modifier.weight(1f))
            IconButton({pixels=undo.removeAt(undo.lastIndex);commit(null)},enabled=undo.isNotEmpty()){Icon(Icons.Rounded.Undo,"Deshacer")}
            IconButton({replace(IntArray(600){254})}){Icon(Icons.Rounded.DeleteOutline,"Limpiar")}
            IconButton({tools=true}){Icon(Icons.Rounded.Tune,"Montaje y brillo")}
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(Color(0xff19263b),Color(0xff090e1a))))){
            Canvas(Modifier.fillMaxSize().pointerInput(grid,rotate,pen,base,left,turns,guiding,path){
                awaitEachGesture{
                    val down=awaitFirstDown()
                    down.consume()
                    val start=pixels
                    val w=minOf(size.width.toFloat(),size.height*(if(grid).72f else .88f))
                    val dx=(size.width-w)/2f
                    fun paint(at:Offset){
                        if(guiding)return
                        var hit=-1
                        var best=maxOf(10.dp.toPx(),w/34f)
                        for(q in projected){
                            if(q.z<0f)continue
                            val d=hypot(dx+w*q.x-at.x,size.height*q.y-at.y)
                            if(d<=best){best=d;hit=q.id}
                        }
                        if(hit<0)return
                        cursor=hit
                        if(pixels[hit]!=pen){pixels=pixels.copyOf().also{it[hit]=pen};push()}
                    }
                    if(!rotate)paint(down.position)
                    drag(down.id){change->
                        if(rotate)angle=(angle+(change.position.x-change.previousPosition.x)*270f/w+360f)%360f
                        else paint(change.position)
                        change.consume()
                    }
                    if(start!==pixels)commit(start)
                }
            }){
                val w=minOf(size.width,size.height*(if(grid).72f else .88f))
                val dx=(size.width-w)/2f
                fun at(q:Bulb)=Offset(dx+w*q.x,size.height*q.y)
                if(!grid){
                    val byId=arrayOfNulls<Bulb>(600)
                    points.forEach{byId[it.id]=it}
                    for(i in 1 until path.ids.size){
                        val a=byId[path.ids[i-1]]!!;val b=byId[path.ids[i]]!!
                        drawLine(Color(0xff7395ad).copy(if(b.z<0).07f else .28f),at(a),at(b),1.dp.toPx())
                    }
                }
                for(q in points){
                    val p=at(q)
                    val r=if(grid)minOf(w/56,size.height/84) else w*(.006f+.0043f*q.z)
                    val c=color(display[q.id])
                    if(q.z>=0 && display[q.id]!=254)drawCircle(c.copy(.2f),r*2.1f,p)
                    drawCircle(if(display[q.id]==254)Color(0xff8090a8).copy(if(q.z<0).13f else .52f+.36f*q.z) else c.copy(if(q.z<0).2f else 1f),r,p)
                    if(cursor==q.id && q.z>=0)drawCircle(Color.White,r+3.dp.toPx(),p,style=Stroke(1.4.dp.toPx()))
                }
            }
            if(guiding)FilledTonalButton({guide(-1)},Modifier.align(Alignment.TopCenter)){Text("Detener guía")} else if(!ready)Text("Sin conexión · edición local",Modifier.align(Alignment.TopCenter).padding(8.dp),color=Color.White,style=MaterialTheme.typography.labelSmall)
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            if(!grid)FilterChip(rotate,{rotate=!rotate},{Text(if(rotate)"Girando" else "Girar")},leadingIcon={Icon(Icons.Rounded.RotateRight,null,Modifier.size(18.dp))})
            FilterChip(!rotate && pen!=254,{rotate=false;if(pen==254)special=-1},{Text("Pintar")},leadingIcon={Box(Modifier.size(15.dp).clip(CircleShape).background(color(pen)))})
            IconButton({pick(254)}){Icon(Icons.Rounded.Backspace,"Borrador",tint=if(pen==254)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)}
            Spacer(Modifier.weight(1f))
            IconButton({palette=true}){Icon(Icons.Rounded.Palette,"Todos los colores")}
        }
        LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp),contentPadding=PaddingValues(vertical=4.dp)){
            items(swatches.size){i->val c=swatches[i]
                Surface({pick(c)},Modifier.size(38.dp),shape=CircleShape,color=color(c),border=if(c==pen)androidx.compose.foundation.BorderStroke(3.dp,MaterialTheme.colorScheme.onSurface)else null){
                    if(c==pen)Icon(Icons.Rounded.Check,"Elegido",Modifier.padding(8.dp),tint=if(c in 100..144 || c<12)Color.White else Color.Black)
                }
            }
        }
        if(cursor>=0 && !rotate){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                IconButton({cursor--},enabled=cursor>0){Icon(Icons.Rounded.ChevronLeft,"Anterior")}
                Text(name(route[cursor/200])+" · LED "+(cursor+1),Modifier.weight(1f),maxLines=1,style=MaterialTheme.typography.labelLarge)
                IconButton({cursor++},enabled=cursor<599){Icon(Icons.Rounded.ChevronRight,"Siguiente")}
                TextButton({replace(pixels.copyOf().also{it[cursor]=pen})}){Text("Aplicar")}
            }
        }else Box(Modifier.height(48.dp).fillMaxWidth(),contentAlignment=Alignment.Center){
            Text(if(rotate)"Arrastra a los lados para girar" else "Toca un LED o desliza para pintar",style=MaterialTheme.typography.bodySmall)
        }
    }
    if(palette)ModalBottomSheet({palette=false}){
        Column(Modifier.fillMaxWidth().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally){
            Wheel(hue,100,true){pick(it/2)}
            Row{TextButton({pick(255);palette=false}){Text("Blanco")};Button({palette=false}){Text("Listo")}}
        }
    }
    if(tools)ModalBottomSheet({tools=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            item{
                Text("Montaje del pino",style=MaterialTheme.typography.titleLarge)
                Text("Alinea los puntos ámbar en vertical.",style=MaterialTheme.typography.bodySmall)
                FilledTonalButton({grid=false;rotate=true;guide(if(guiding)-1 else 42);tools=false},enabled=ready){Text(if(guiding)"Detener guía" else "Alinear con el árbol")}
                Text("Primer LED",style=MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    listOf(true,false).forEach{v->FilterChip(base==v,{base=v;prefs.edit().putBoolean("baseFirst",v).apply();if(guiding)guide(42)},{Text(if(v)"En la base" else "En la punta")})}
                }
                Text("Vueltas · "+turns)
                ControlSlider(turns.toFloat(),{turns=it.roundToInt()},6f..28f,onValueChangeFinished={prefs.edit().putInt("wraps",turns).apply();if(guiding)guide(42)})
                Row(verticalAlignment=Alignment.CenterVertically){Text("Cambiar sentido del espiral",Modifier.weight(1f));Switch(left,{left=it;prefs.edit().putBoolean("leftHand",it).apply();if(guiding)guide(42)})}
                Text("Brillo · $level %")
                ControlSlider(level.toFloat(),{brightness(it.toInt())},1f..100f,onValueChangeFinished={push()})
            }
            item{
                Row{TextButton({replace(IntArray(600){pen});tools=false}){Text("Rellenar")};TextButton({push(true);tools=false},enabled=ready){Text("Reenviar")};TextButton({
                    prefs.getString("archive","")?.split(",")?.mapNotNull{it.toIntOrNull()}?.takeIf{it.size==600}?.let{replace(it.toIntArray())};tools=false
                },enabled=prefs.contains("archive")){Text("Recuperar")}}
                Text("Arcoíris")
                Row{listOf(1,2,4).forEach{n->TextButton({replace(IntArray(600){(hue+it*360*n/600)%360/2});tools=false}){Text("×$n")}}
                    TextButton({replace(IntArray(600){(hue+(it%200)*360/200)%360/2});tools=false}){Text("Por tira")}}
            }
        }
    }
}
@Composable
private fun SceneArt(id:Int,layout:Int,palette:IntArray,clock:LongState,speed:Int,paused:Boolean){

    val palm=androidx.compose.ui.res.painterResource(R.drawable.line_tree_palm)
    val layer=androidx.compose.ui.graphics.rememberGraphicsLayer()
    Spacer(Modifier.fillMaxSize().padding(horizontal=5.dp).padding(top=22.dp,bottom=4.dp).drawWithCache{
        val points=mutableListOf<Offset>()
        val width=size.width
        layer.record {
        val w=size.width
        val h=size.height
        fun point(x:Float,y:Float)=Offset(x*w,y*h)
        fun line(a:Offset,b:Offset,c:Color,width:Float)=drawLine(c,a,b,width*w,androidx.compose.ui.graphics.StrokeCap.Round)
        val pine=Color(0xff12624b)
        val wood=Color(0xffaa6942)
        val cable=Color(0xff62828c)
        when(layout){
            0->{
                line(point(.5f,.65f),point(.5f,.92f),wood,.11f)
                for(j in 0..3){
                    val y=.29f+j*.188f
                    val r=.14f+j*.092f
                    val p=androidx.compose.ui.graphics.Path().apply{moveTo(.5f*w,(y-.25f)*h);lineTo((.5f-r)*w,y*h);quadraticTo(.5f*w,(y+.12f)*h,(.5f+r)*w,y*h);close()}
                    drawPath(p,if(j%2==0)pine else Color(0xff0c493c))
                    for(k in 0..5+j*3){val u=k.toFloat()/(5+j*3);points.add(point(.5f-r+2*r*u,y-.055f+.1f*u))}
                }
                drawCircle(Gold,w*.042f,point(.5f,.07f))
            }
            1,6->{
                repeat(if(layout==1)3 else 5){j->
                    for(k in 0..12){
                        val t=k/12f
                        points.add(point(.08f+t*.84f,if(layout==1).19f+j*.28f+.13f*sin(t*PI).toFloat() else .92f-(.8f-j*.115f)*sin(t*PI).toFloat()))
                    }
                }
            }

            2->{
                with(palm){draw(size, colorFilter=androidx.compose.ui.graphics.ColorFilter.tint(Color(0xff46a68a)))}
                repeat(10){i->points.add(point(.48f+.065f*sin(PI*i/12).toFloat(),.92f-i*.062f))}
                repeat(10){i->points.add(point(.54f-.45f*i/9,.33f-.2f*sin(PI*i/9).toFloat()))}
                repeat(10){i->points.add(point(.55f+.36f*i/9,.35f+.1f*i/9-.15f*sin(PI*i/9).toFloat()))}
                repeat(9){i->points.add(point(.5f-.29f*i/8,.34f+.33f*i/8))}
            }
            3,4->{
                if(layout==3)repeat(6){j->val x=.1f+j*.16f;line(point(x,.24f),point(x,.83f),wood,.1f)}
                else repeat(3){j->val x=.16f+j*.34f;drawRect(Color.LightGray,point(x-.13f,.4f),androidx.compose.ui.geometry.Size(.25f*w,.35f*h));drawRect(pine,point(x-.11f,.43f),androidx.compose.ui.geometry.Size(.21f*w,.24f*h))}
                repeat(2){j->repeat(20){k->points.add(point(.05f+k*.047f,.24f+j*.38f+.12f*sin(k*PI/19).toFloat()))}}
            }
            else->{
                drawCircle(pine,.32f*w,point(.5f,.5f),style=Stroke(.17f*w))
                repeat(44){i->val a=i*PI/22;points.add(point(.5f+.34f*cos(a).toFloat(),.5f+.34f*sin(a).toFloat()))}
                for(x in listOf(.41f,.59f))drawCircle(Color(0xffbf3d43),.085f*w,point(x,.16f))
            }
        }
        points.zipWithNext().forEach{(a,b)->if((a-b).getDistance()<w*.17f)line(a,b,cable,.009f)}

        }
        onDrawBehind{
            drawLayer(layer)
            val w=width
        val phase=if(paused || id in 49..54)0f else (clock.longValue%3600000L)*(speed+12)/8500f
        points.forEachIndexed{i,p->
            val step=(i+phase.toInt())%points.size
            val hue=palette.getOrNull(step*palette.size/points.size)
            val c=when(hue){null,253->Color.hsv(((i+phase)*360f/points.size)%360,1f,1f);255->Color.White;254->Color.DarkGray;else->Color.hsv((hue*2f)%360,1f,1f)}
            val light=c
            drawCircle(light.copy(alpha=light.alpha*.2f),w*.039f,p)
            drawCircle(light,w*.021f,p)
        }

        }
    })
}

@Composable
private fun ControlSlider(value:Float,onValueChange:(Float)->Unit,valueRange:ClosedFloatingPointRange<Float>,enabled:Boolean=true,onValueChangeFinished:(()->Unit)?=null){
    val update by rememberUpdatedState(onValueChange)
    val finish by rememberUpdatedState(onValueChangeFinished)
    val rtl=androidx.compose.ui.platform.LocalLayoutDirection.current==androidx.compose.ui.unit.LayoutDirection.Rtl
    Box(Modifier.fillMaxWidth().pointerInput(enabled,valueRange,rtl){
        if(!enabled)return@pointerInput
        awaitEachGesture {
            val down=awaitFirstDown(false,PointerEventPass.Initial)
            down.consume()
            fun move(x:Float){
                val f=(x/size.width.coerceAtLeast(1)).coerceIn(0f,1f)
                update(valueRange.start+(valueRange.endInclusive-valueRange.start)*(if(rtl)1f-f else f))
            }
            var dragging=false
            while(true){
                val change=awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull{it.id==down.id}?:break
                val diff=change.position-down.position
                if(!dragging && change.pressed){
                    if(diff.getDistance()<viewConfiguration.touchSlop)continue
                    if(abs(diff.y)>abs(diff.x))break
                    dragging=true
                }
                change.consume()
                move(change.position.x)
                if(!change.pressed){finish?.invoke();break}
            }
        }
    }){
        Slider(value,onValueChange,enabled=enabled,valueRange=valueRange,onValueChangeFinished=onValueChangeFinished)
    }
}


private data class Look(val title:String,val mode:Int,val rate:Int,val colors:List<Int>,val multi:Boolean=false,val points:Int=1,val weights:List<Int> = List(8){10}){
    fun encode()=org.json.JSONArray().put(title).put(mode).put(rate).put(org.json.JSONArray(colors)).put(multi).put(points).put(org.json.JSONArray(weights)).toString()
}
private fun decodeLook(raw:String)=runCatching{
    val a=org.json.JSONArray(raw)
    val c=a.getJSONArray(3)
    Look(a.getString(0),a.getInt(1),a.getInt(2),List(c.length()){c.getInt(it)},a.getBoolean(4),a.optInt(5,1).coerceIn(1,8),List(8){(a.optJSONArray(6)?.optInt(it,10)?:10).coerceIn(1,30)})
}.getOrNull()

// Each stripe is split across adjacent anchors with equal total weight.
private fun collectionMix(title:String):List<Look> = spectra.mapIndexedNotNull{i,(name,p)->
    val slow=54+i*3
    val speed=74+i*2
    val count=2+i%6
    when(title){
        "Espirales"->Look("Vuelta · "+name,46,speed,p,true,1+i%4)
        "Ondas continuas"->Look("Marea · "+name,46,speed,p,true,5+i%4)
        "Auroras"->Look("Velo · "+name,29,slow,p,true,6)
        "Lluvia"->Look("Gotas · "+name,95+i%4,speed,p,points=count)
        "Seda viva"->Look("Trenza · "+name,99,slow,p,points=4+i%5)
        "Arcoíris"->Look("Prisma · "+name,listOf(19,30,31,32,33)[i%5],slow,p)
        "Destellos"->Look("Estrellas · "+name,37+i%2,slow,listOf(p[0],255,p[4])+p.drop(3),points=count)
        "Pulso y parpadeo"->Look("Latido · "+name,listOf(1,21,22,23,24,26)[i%6],slow,listOf(p[i%8]))
        "Movimiento"->Look("Órbita · "+name,listOf(6,7,18,34,35,36)[i%6],speed,listOf(p[i%8]),points=count)
        "Paisajes"->Look("Horizonte · "+name,29,slow,p,true,3)
        "Entre tiras"->Look("Diálogo · "+name,2+i%3,slow,listOf(p[i%8]),true)
        "Franjas de color"->Look("Bandas · "+name,10+i%8,slow,p)
        else->null
    }
}
private val spectra=listOf(
    "Prisma" to listOf(0,15,30,60,90,115,140,160),
    "Cuarzo" to listOf(147,157,168,12,25,170,150,136),
    "Laguna" to listOf(64,78,91,101,119,135,108,85),
    "Solsticio" to listOf(175,7,16,24,34,17,4,162),
    "Boreal" to listOf(52,72,86,108,130,152,121,87),
    "Cereza" to listOf(161,175,3,15,162,145,136,148),
    "Caleidoscopio" to listOf(108,138,166,13,39,69,86,98),
    "Mandarina" to listOf(7,18,29,42,67,79,40,22),
    "Medianoche" to listOf(112,119,129,142,157,135,123,95),
    "Caribe" to listOf(94,74,47,23,12,40,79,110),
    "Eclipse" to listOf(135,110,87,117,158,0,20,161),
    "Cobre" to listOf(170,6,16,28,13,4,178,166)
)
private fun remix(source:Look):Look {
    val (name,p)=spectra.random()
    val offset=kotlin.random.Random.nextInt(8)
    val colors=List(8){p[(it+offset)%8]}
    val m=source.mode
    val spiral=m in 43..90
    val count=when(m){
        in 43..90,29,99,in 95..98,in 34..38,6,7,18->(1..8).random()
        else->source.points
    }
    val palette=when(m){
        37,38->listOf(colors[0],255,colors[3])+colors.drop(3)
        in 0..4,6,7,8,18,in 20..28,in 34..36->listOf(colors.first())
        else->colors
    }
    return source.copy(title=name+" · "+source.title.substringAfterLast(" · "),colors=palette,
        rate=if(spiral)(73..98).random() else (40..96).random(),
        multi=spiral || source.multi,points=count,weights=List(8){(6..15).random()})
}

private val flags=run {
    fun flag(country:String,a:Int,b:Int,c:Int,w:Int=12,h:Int=12,z:Int=12)=
        Look(country,10,74,listOf(a,a,a,b,b,c,c,c),weights=listOf(w/3,w/3,w/3,h/2,h/2,z/3,z/3,z/3))
    listOf(flag("México",67,255,0),flag("España",0,25,0,9,18,9),
        flag("Argentina",100,255,100),flag("Colombia",29,118,0,18,10,9),
        flag("Perú",0,255,0),flag("Francia",119,255,0),flag("Irlanda",68,255,15),
        flag("Países Bajos",0,255,117),flag("Ucrania",111,30,30,18,6,12),
        flag("Brasil",65,28,118),flag("Estados Unidos",0,255,120),
        flag("Japón",255,0,255,15,6,15),flag("India",15,255,60))
}

private val adapted=mapOf(
    60 to Look("Porcelana",39,34,emptyList()),
    71 to Look("Nieve",40,59,emptyList()),
    74 to Look("Luz de luna",41,22,emptyList()),
    3 to Look(sceneNames[3]+" · respirar",1,58,styledPalette(3),points=1),
    5 to Look(sceneNames[5]+" · estelas",7,58,styledPalette(5),points=2),
    6 to Look(sceneNames[6]+" · marea",24,58,styledPalette(6),points=1),
    7 to Look(sceneNames[7]+" · doble latido",21,58,styledPalette(7),points=1),
    8 to Look(sceneNames[8]+" · en fila",18,58,styledPalette(8),points=5),
    9 to Look(sceneNames[9]+" · destello",22,58,styledPalette(9),points=1),
    10 to Look(sceneNames[10]+" · ola",2,58,styledPalette(10),points=1),
    11 to Look(sceneNames[11]+" · cometas",7,58,styledPalette(11),points=3),
    12 to Look(sceneNames[12]+" · puntos",6,58,styledPalette(12),points=5),
    13 to Look(sceneNames[13]+" · llenado",8,58,styledPalette(13),points=1),
    14 to Look(sceneNames[14]+" · marea",24,58,styledPalette(14),points=1),
    16 to Look(sceneNames[16]+" · respirar",1,58,styledPalette(16),points=1),
    17 to Look(sceneNames[17]+" · latido",21,58,styledPalette(17),points=1),
    18 to Look(sceneNames[18]+" · estela",7,58,styledPalette(18),points=1),
    20 to Look(sceneNames[20]+" · alternancia",3,58,styledPalette(20),points=1),
    22 to Look(sceneNames[22]+" · en fila",18,58,styledPalette(22),points=3),
    23 to Look(sceneNames[23]+" · respirar",1,58,styledPalette(23),points=1),
    24 to Look(sceneNames[24]+" · marea",24,58,styledPalette(24),points=1),
    25 to Look(sceneNames[25]+" · punto",6,58,styledPalette(25),points=1),
    26 to Look(sceneNames[26]+" · ola",2,58,styledPalette(26),points=1),
    27 to Look(sceneNames[27]+" · destello",22,58,styledPalette(27),points=1),
    28 to Look(sceneNames[28]+" · llenado",8,58,styledPalette(28),points=1),
    29 to Look(sceneNames[29]+" · cometas",7,58,styledPalette(29),points=4),
    30 to Look(sceneNames[30]+" · parpadeo",20,58,styledPalette(30),points=1),
)

private fun sourceId(l:Look)=adapted.entries.firstOrNull{it.value.title==l.title && it.value.mode==l.mode}?.key

private val cardColors=listOf(0xff39286b,0xff403065,0xff55314e,0xff373063,0xff433067,0xff454178,0xff512e42,0xff253c61,0xff453459)
@Composable
private fun LookCard(title:String,count:Int,l:Look,clock:LongState,index:Int,enabled:Boolean,play:()->Unit,open:()->Unit){
    val haptic=LocalHapticFeedback.current
    val source=remember{androidx.compose.foundation.interaction.MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val scale=androidx.compose.animation.core.animateFloatAsState(if(pressed).965f else 1f,spring(.72f,430f),label="Tarjeta")
    val hue=l.colors.firstOrNull{it in 0..179}
    val sky by animateColorAsState(if(hue==null)Color(cardColors[index%cardColors.size]) else Color.hsv((hue*2f+15f)%360,.57f,.36f),label="Cielo")
    val playTouch=remember{androidx.compose.foundation.interaction.MutableInteractionSource()}
    val down by playTouch.collectIsPressedAsState()
    val bounce by androidx.compose.animation.core.animateFloatAsState(if(down).79f else 1f,spring(.54f,510f),label="Reproducir")
    val glow by animateColorAsState(if(enabled)MaterialTheme.colorScheme.primary else Color(0xff465262),label="Acento")
    Surface({haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);open()},Modifier.graphicsLayer{scaleX=scale.value;scaleY=scale.value},interactionSource=source,shape=RoundedCornerShape(26.dp),color=Color(0xff101928)){
        Box(Modifier.fillMaxWidth().height(124.dp).background(Brush.linearGradient(listOf(sky,Color(0xff131623))))){
            Column(Modifier.padding(start=19.dp,top=15.dp,end=58.dp)){
                Text(title,color=Color.White,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    if(l.mode in 101..180)Icon(Icons.Rounded.Lightbulb,"Se reproduce sin móvil",Modifier.size(16.dp),tint=Color(0xffffd598))
                    Text(l.title,maxLines=1,overflow=TextOverflow.Ellipsis,color=Color(0xffe2dfed),style=MaterialTheme.typography.bodyMedium)
                }
            }
            Surface({haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);play()},Modifier.align(Alignment.TopEnd).padding(12.dp).size(48.dp).graphicsLayer{scaleX=bounce;scaleY=bounce},interactionSource=playTouch,enabled=enabled,color=glow,shape=CircleShape){
                Icon(Icons.Rounded.PlayArrow,"Reproducir $title",Modifier.padding(10.dp),tint=MaterialTheme.colorScheme.onPrimary)
            }
            LookRibbon(l,clock,Modifier.fillMaxWidth().height(64.dp).align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun LookRibbon(l:Look,clock:LongState,modifier:Modifier){
    val pal=remember(l.colors,l.mode){if(l.mode in 5..17 && l.mode !in 6..9 || l.mode==19 || l.mode in 29..33 || l.mode in 37..38)circuitPalette(l.colors.joinToString(",")) else l.colors.toIntArray()}
    val mix=remember(l.weights){colorMap(l.weights)}
    val curve=remember(l.mode){FloatArray(100){i->
        val x=i/99f
        .53f+.235f*sin(x*7.4f+indexAngle(l.mode))-.11f*x
    }}
    Canvas(modifier){
        val t=clock.longValue
        val mode=l.mode
        val step=when(mode){10,14,19,30,32,33->2;11,15->5;12,16->-5;13,17->-2;else->1}
        val phase=if(mode in 43..90)((t* (l.rate+10)/700)%1200).toInt() else if(mode in 149..154)0 else Math.floorMod(t/(if(mode in 37..38)255-2*l.rate else 130-l.rate)*step,if(mode==35)1198L else 1200L).toInt()
        val samples=if(mode<5 || mode in 20..28 || mode in 39..41)Array(3){pulse(mode,t,it,100,l.rate,(pal.firstOrNull()?:90)*2)}else null
        for(i in 0 until 100){
            val x=i/99f
            val pos=Offset(x*size.width,size.height*curve[i])
            val sample=samples?.get(i*3/100)
            val delta=if(mode==18)Math.floorMod(phase/6-i,100).let{if(it%2==0 && it<2*l.points)0 else 1} else Math.floorMod((phase/6-i)*l.points,100)/l.points
            var star=-1
            if(mode in 37..38){
                for(j in 0..5){
                    star=sparkle(mode,i*6+j,phase,l.points,pal)
                    if(star!=254 && star!=pal[0])break
                }
            }
            val drop=if(mode in 95..98)(0..5).firstNotNullOfOrNull{j->rain(mode,i*6+j,phase%600,l.points,pal,true).takeUnless{it==254}}?:254 else -1
            val spiral=if(mode in 43..90)flowSpiral(mode,phase,600,i*6,true,pal,mix,l.multi,l.points) else -1
            val alpha=when(mode){
                in 95..98->if(drop==254).11f else 1f
                in 43..90->if(spiral==254).12f else 1f
                37,38->if(star==254).07f else if(star==pal[0]).63f else 1f
                in 91..94->.55f+.44f*sin(i*.2f+phase*.07f)
                in 34..36->if((0..5).any{chase(mode,phase%motionLength(mode),i*6+it,l.points)})1f else .08f
                6,18->if(delta==0)1f else .09f
                7->if(delta<7)1f-delta*.12f else .09f
                8->if(99-i<=(if(phase<600)phase else 1198-phase)/6)1f else .09f
                else->sample?.let{.09f+.91f*it.value/1000f}?:1f
            }
            val code=when{
                drop>=0->drop
                mode==99 || mode==29->if(l.multi)tide(i*6,if(mode==99)-phase else phase,l.points,pal,mix) else livingSilk(i*6,if(mode==99)-phase else phase,l.points,pal,mix)
                spiral>=0->spiral
                star>=0->star
                mode==5 || mode in 10..17 || mode==19 || mode in 29..33->mixedCode(mode,i*6,phase,pal,mix)
                pal.isEmpty()->253
                else->pal[((i+phase/5)/6)%pal.size]
            }
            val color=when{
                mode in 39..41->Color.hsv(214f,if(mode==39)0f else if(mode==40).24f else .115f,1f)
                sample!=null && (l.multi || mode==0 || mode in 25..28)->Color.hsv(sample.hue.toFloat(),.85f,1f)
                code==255->Color.White
                code==254->Color.DarkGray
                mode==119->Color.hsv((phase*.6f)%360,.84f,1f)
                code==253->Color.hsv(Math.floorMod(i*6-phase,600)*.6f,.85f,1f)
                else->Color.hsv(code*2f,.86f,1f)
            }
            drawCircle(color.copy(.09f*alpha),size.width*.024f,pos)
            if(alpha>.4f && size.width>340f)drawCircle(color.copy(alpha*.12f),size.width*.0105f,pos)
            drawCircle(color.copy(alpha),size.width*(if((mode==6 || mode==18) && delta==0).014f else .0041f),pos)
        }
    }
}
private fun indexAngle(id:Int)=id%5*.52f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LookSheet(title:String,options:List<Look>,clock:LongState,state:androidx.compose.foundation.lazy.LazyListState,layout:Int,level:Int,grouped:Boolean,available:Boolean,allReady:Boolean,favorites:Set<Int>,favorite:(Int)->Unit,play:(Look)->Unit,brightness:(Int)->Unit,remove:(()->Unit)?,save:(Look)->Unit,toMusic:(Look)->Unit,localVersion:(Look,Boolean)->Unit,status:String,settled:Boolean,close:()->Unit){
    val feedback=LocalHapticFeedback.current
    var selected by remember(options){mutableIntStateOf(0)}
    var draft by remember(options){mutableStateOf(options.first())}
    var editing by remember{mutableStateOf(false)}
    var name by remember{mutableStateOf("")}
    var slot by remember{mutableIntStateOf(0)}
    var confirm by remember{mutableStateOf(false)}
    val raw=draft.mode>=100
    val mic=draft.mode in 91..94
    val preview by rememberUpdatedState(play)
    var last by remember{mutableStateOf(draft)}
    val canPreview by rememberUpdatedState(if(raw || mic)available else allReady)
    LaunchedEffect(editing,draft,canPreview){
        if(!editing){last=draft;return@LaunchedEffect}
        if(last==draft)return@LaunchedEffect
        kotlinx.coroutines.delay(if(raw || mic)240 else 95)
        if(canPreview){last=draft;preview(draft)}
    }
    LaunchedEffect(editing,options){state.scrollToItem(0)}
    androidx.compose.ui.window.Dialog(onDismissRequest=close,properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)){
        if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("¿Guardar sin móvil?")},text={Text("La versión de 8 pasos sustituirá el dibujo de las tres tiras.")},confirmButton={TextButton({confirm=false;localVersion(draft,false)},enabled=allReady && settled){Text("Guardar")}},dismissButton={TextButton({confirm=false}){Text("Cancelar")}})
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
        LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().imePadding(),state=state,contentPadding=PaddingValues(start=18.dp,end=18.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            item{
                Row(verticalAlignment=Alignment.CenterVertically){
                    if(editing)IconButton({editing=false;draft=options[selected]}){Icon(Icons.Rounded.ArrowBack,"Volver")}
                    Text(if(editing)"Personalizar" else title,Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                    if(!raw && !mic && draft.mode !in listOf(9,42))IconButton({confirm=true},enabled=allReady && settled){Icon(Icons.Rounded.SaveAlt,"Guardar sin móvil")}
                    if(!raw && !mic && !editing && draft.mode !in 39..41 && title!="Banderas"){
                        IconButton({draft=remix(options[selected]);if(allReady)play(draft)}){Icon(Icons.Rounded.Casino,"Combinar al azar")}
                    }
                    IconButton(close){Icon(Icons.Rounded.Close,"Cerrar")}
                }
                Surface(color=Color(0xff121e32),shape=RoundedCornerShape(24.dp)){
                    Box(Modifier.fillMaxWidth().height(140.dp)){
                        Text(if(draft.mode==18)"En fila · ${draft.points}" else if(draft.mode in 6..7 && draft.points!=options[selected].points) when(draft.mode){6->if(draft.points==1)"Un punto" else "${draft.points} puntos";else->if(draft.points==1)"Una estela" else "${draft.points} estelas"} else draft.title,Modifier.padding(15.dp),style=MaterialTheme.typography.titleMedium,color=Color.White)
                        if(raw && layout!=6 && draft.mode!=119)Box(Modifier.align(Alignment.BottomCenter).height(94.dp).width(120.dp)){
                            key(draft,layout){SceneArt(draft.mode-100,layout,draft.colors.toIntArray(),clock,draft.rate,false)}
                        } else LookRibbon(draft,clock,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(68.dp))
                        if(raw){
                            val id=draft.mode-100
                            IconButton({favorite(id)},Modifier.align(Alignment.TopEnd)){
                                Icon(if(id in favorites)Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,"Guardar favorito",tint=Color(0xffffb1bb))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Button({play(draft)},Modifier.weight(1f),enabled=if(raw || mic)available else allReady){Icon(Icons.Rounded.PlayArrow,null);Text("Iniciar",maxLines=1)}
                    if(!editing)FilledTonalButton({name="";slot=if(draft.mode==38)1 else 0;editing=true},Modifier.weight(1.25f)){Text("Editar")}
                    else FilledTonalButton({save(draft.copy(title=name.trim()))},Modifier.weight(1.25f),enabled=name.isNotBlank()){Text("Guardar copia")}
                }
            }
            if(!mic && !editing)item{TextButton({toMusic(draft)},enabled=available){Text("Música")}}
            if(raw)item{
                if(!editing && options[selected].colors.isNotEmpty()){
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        FilterChip(draft.colors.isNotEmpty(),{
                            draft=draft.copy(colors=options[selected].colors)
                            if(available)play(draft)
                        },{Text("Paleta ajustada")},enabled=settled)
                        FilterChip(draft.colors.isEmpty(),{
                            draft=draft.copy(colors=emptyList())
                            if(available)play(draft)
                        },{Text("Solo escena")},enabled=settled)
                    }
                }
                Text(if(!settled)"Enviando · espera antes de salir" else if(status.startsWith("Escena ") || status.contains("Error"))status else "Escena del controlador",style=MaterialTheme.typography.bodySmall)
            }
            if(!raw && !mic && draft.mode !in listOf(9,42))item{
                if(title=="Banderas")OutlinedButton({localVersion(draft,true)},Modifier.fillMaxWidth(),enabled=allReady && settled){Text("Dejar franjas fijas")}
            }
            if(editing && !mic && draft.mode !in 43..90 && draft.colors.any{it in 0..179 || it==255})item{
                FilledTonalButton({
                    val palette=draft.colors.filter{it in 0..179 || it==255}
                    draft=draft.copy(mode=46,multi=true,points=1,colors=List(8){palette[it%palette.size]},rate=maxOf(75,draft.rate))
                    slot=0;name="";editing=true
                },Modifier.fillMaxWidth()){Text("Crear espiral con estos colores")}
            }
            if(!editing && (draft.mode==29 || draft.mode==99))item{
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    listOf(29,99).forEach{m->FilterChip(draft.mode==m,{draft=draft.copy(mode=m);if(allReady)play(draft)},{Text(if(m==29)"Avance" else "Inverso")})}
                }
            }
            if(!editing && (draft.mode in 43..90 || draft.mode==8))item{
                val code=if(draft.mode==8)3 else draft.mode-43
                val style=code/2%6
                val here=if(style in 2..3)style-2 else code%2
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    val labels=if(style in 2..3)listOf("Hacia el centro","Hacia fuera") else listOf("Desde la base","Desde la punta")
                    labels.forEachIndexed{i,label->
                        FilterChip(here==i,{
                            val m=if(style in 2..3)43+code/12*12+4+i*2 else 43+code-code%2+i
                            draft=draft.copy(mode=m,colors=List(8){draft.colors[it%draft.colors.size]})
                            if(allReady)play(draft)
                        },{Text(label)},Modifier.weight(1f))
                    }
                }
                if(!draft.multi)Text(when(style){0->"Se enciende y se apaga en el mismo sentido";1->"Se enciende y vuelve por el mismo camino";2,3->"Dos frentes de luz";4->"Una estela de ida y vuelta";else->"Tres ondas de ida y vuelta"},style=MaterialTheme.typography.bodySmall)
            }
            if(editing && draft.mode in 43..90)item{
                val k=draft.mode-43
                fun choose(v:Int){
                    draft=draft.copy(mode=43+v)
                    if(!editing && allReady)play(draft)
                }
                @Composable fun optionsFor(label:String,values:List<String>,selectedIndex:Int,change:(Int)->Unit){
                    Text(label,style=MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        items(values.size){j->FilterChip(j==selectedIndex,{change(j)},{Text(values[j])})}
                    }
                }
                optionsFor("Desde",listOf("Base","Punta"),k%2){choose(k-k%2+it)}
                optionsFor("Recorrido",listOf("Llenar","Regresar","Unir","Abrir","Cometa","Tres ondas"),k/2%6){choose(k/12*12+it*2+k%2)}
                optionsFor("Degradado",listOf("Original","Seda","Aurora","Contrario","Doble","Seda continua","Aurora continua","Doble continua","Marea continua"),if(draft.multi)draft.points else 0){
                    draft=draft.copy(multi=it>0,points=maxOf(1,it))
                }
                optionsFor("Ritmo",listOf("Fijo","Acelerar","Frenar","Pulsante"),k/12){choose(it*12+k%12)}
            }
            if(level<5 && (draft.mode in 1..4 || draft.mode in 20..24))item{
                Text("Con brillo mínimo, el pulso puede parecer fijo. Prueba al 30 %.",style=MaterialTheme.typography.bodySmall)
            }
            
            if(!editing)item{
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    Column(Modifier.weight(1f)){
                        Text("Brillo · $level%",style=MaterialTheme.typography.labelMedium)
                        ControlSlider(level.toFloat(),{brightness(it.toInt())},1f..100f,onValueChangeFinished={if((if(raw || mic)available else allReady))play(draft)})
                    }
                    Column(Modifier.weight(1f)){
                        Text(if(mic)"Sensibilidad" else "Velocidad",style=MaterialTheme.typography.labelMedium)
                        ControlSlider(draft.rate.toFloat(),{draft=draft.copy(rate=it.toInt())},1f..100f,onValueChangeFinished={if((if(raw || mic)available else allReady))play(draft)})
                    }
                }
            }
            if(editing){
                item{
                    OutlinedTextField(name,{name=it.take(28)},Modifier.fillMaxWidth(),label={Text("Nombre de tu efecto")},singleLine=true)
                    Text((if(mic)"Sensibilidad" else "Velocidad")+" · ${draft.rate}",Modifier.padding(top=14.dp))
                    ControlSlider(draft.rate.toFloat(),{draft=draft.copy(rate=it.toInt())},1f..100f)
                    if(draft.mode==6 || draft.mode==7 || draft.mode==18 || draft.mode in 34..38 || draft.mode in 95..98){
                        Text((if(draft.mode in 37..38)"Densidad" else if(draft.mode in 95..98)"Gotas" else "Puntos")+" · ${draft.points}")
                        ControlSlider(draft.points.toFloat(),{draft=draft.copy(points=it.roundToInt())},1f..8f)
                    }
                    if(draft.mode in 2..4)Row(verticalAlignment=Alignment.CenterVertically){
                        Text("Multicolor",Modifier.weight(1f))
                        Switch(draft.multi,{draft=draft.copy(multi=it)})
                    }
                }
                if(draft.colors.isNotEmpty() && !(raw && draft.mode-100 in adapted)){
                    item{
                        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            items(if(draft.mode in 37..38)3 else draft.colors.size){i->
                                if(draft.mode==38 && i==0)return@items
                                val c=draft.colors[i]
                                Surface({slot=i},Modifier.size(38.dp),shape=CircleShape,color=if(c==255)Color.White else if(c>=180)Color.Gray else Color.hsv(c*2f,1f,1f),border=if(i==slot)androidx.compose.foundation.BorderStroke(3.dp,MaterialTheme.colorScheme.primary)else null){}
                            }
                        }
                        if(draft.colors.size==8 && (draft.mode==99 || draft.mode in 43..90 || draft.mode==5 || draft.mode in 10..17 || draft.mode==19 || draft.mode in 29..33)){
                            val parts=draft.weights
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Text("Espacio del tono · "+(parts[slot]*100f/parts.sum()).roundToInt()+" %",Modifier.weight(1f))
                                TextButton({draft=draft.copy(weights=List(8){10})}){Text("Igualar")}
                            }
                            Row(Modifier.fillMaxWidth().height(12.dp)){
                                parts.forEachIndexed{i,v->
                                    val c=draft.colors[i]
                                    Box(Modifier.weight(v.toFloat()).fillMaxHeight().background(if(c==255)Color.White else Color.hsv(c*2f,1f,1f)))
                                }
                            }
                            ControlSlider(parts[slot].toFloat(),{v->draft=draft.copy(weights=parts.toMutableList().also{it[slot]=v.roundToInt()})},1f..30f)
                        }
                        Wheel((draft.colors[slot]*2)%360,100,true){h->draft=draft.copy(colors=draft.colors.toMutableList().also{it[slot]=h/2})}
                        if(raw || draft.mode in 95..99 || draft.mode in 43..90 || draft.mode==5 || draft.mode in 10..17 || draft.mode==19 || draft.mode in 29..33 || draft.mode in 37..38)TextButton({draft=draft.copy(colors=draft.colors.toMutableList().also{it[slot]=255})}){Text("Blanco")}
                    }
                }
            }else{
                val nativeId=sourceId(options[selected])
                if(nativeId!=null && remove==null)item{
                    val native=Look(sceneNames[nativeId]+" · controlador",100+nativeId,45,scenePalette(nativeId).toList())
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        FilterChip(!raw,{draft=options[selected];play(draft)},{Text(if(nativeId in listOf(60,71,74))"Solo blanco" else "Animación")})
                        FilterChip(raw,{draft=native;play(draft)},{Text(if(nativeId in listOf(60,71,74))"Con color" else "Controlador · rojo")})
                    }
                }
                if(remove!=null)item{
                    var confirm by remember{mutableStateOf(false)}
                    TextButton({if(confirm)remove() else confirm=true}){Text(if(confirm)"Confirmar eliminación" else "Eliminar copia")}
                }
                if(draft.colors.isEmpty() && raw && options[selected].colors.isEmpty())item{Box(Modifier.fillMaxWidth().height(32.dp),contentAlignment=Alignment.Center){Text("Paleta fija",style=MaterialTheme.typography.labelMedium)}}
                if(draft.mode !in 95..98 && draft.mode !in 43..90 && draft.colors.isNotEmpty() && !(raw && nativeId!=null))item{
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                        listOf(0,15,30,60,90,120,135,150).forEach{code->
                            Surface({
                                val old=draft.colors.firstOrNull{it<180}?:0
                                val p=draft.colors.map{if(it>=180)it else Math.floorMod(it+code-old,180)}
                                draft=draft.copy(colors=if(p.all{it>=180})p.toMutableList().also{it[0]=code} else p)
                                if(if(raw)available else allReady)play(draft)
                            },Modifier.size(32.dp),shape=CircleShape,color=Color.hsv(code*2f,1f,1f),border=if(draft.colors.first()==code)androidx.compose.foundation.BorderStroke(3.dp,MaterialTheme.colorScheme.onSurface)else null){}
                        }
                    }
                }
                if(draft.mode==6 || draft.mode==7 || draft.mode==18 || draft.mode in 34..38 || draft.mode in 95..98)item{
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
                        Text(if(draft.mode in 37..38)"Densidad" else if(draft.mode in 95..98)"Gotas" else "Puntos")
                        listOf(1,2,3,5,8).forEach{n->FilterChip(draft.points==n,{draft=draft.copy(points=n);if(allReady)play(draft)},{Text("$n")})}
                    }
                }
                items(options.size,key={ "option:"+it+":"+options[it].mode }){i->
                    val l=options[i]
                    val picked=draft==l
                    val bg by animateColorAsState(if(picked)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,label="Variante")
                    val lift by androidx.compose.animation.core.animateFloatAsState(if(picked)1f else .98f,spring(.66f,410f),label="Selección")
                    Surface({feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove);selected=i;draft=l;if((available || allReady))play(l)},Modifier.graphicsLayer{scaleX=lift;scaleY=lift},shape=RoundedCornerShape(18.dp),color=bg){
                        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            LookRibbon(l,clock,Modifier.size(80.dp,42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xff111e31)))
                            Column(Modifier.weight(1f)){
                                Text(l.title,fontWeight=FontWeight.Medium)
                                val subtitle=when(l.mode){
                                    in 43..90->if((l.mode-43)/2%6==2)"Hacia el centro" else if((l.mode-43)/2%6==3)"Hacia fuera" else if(l.mode%2==1)"Desde la base" else "Desde la punta"
                                    39->"Blanco neutro · suave"
                                    40->"Blanco frío · centelleo"
                                    41->"Blanco lunar · respiración"
                                    170,172,173,175->"Multicolor"
                                    in 95..98->if(l.points==1)"Una gota" else "${l.points} gotas"
                                    29,99->"Degradado continuo · sin apagarse"
                                    19->"Degradado en movimiento"
                                    119->"Transición de color"
                                    25->"Un tono a la vez"
                                    6->if(l.points==1)"Un recorrido" else "Repartidos"
                                    18->"Juntos en una fila"
                                    7->"Con estela"
                                    in 149..154->"Composición de color"
                                    in 101..180->when{l.colors.isEmpty()->"Paleta fija";l.colors.size==1->"Un tono";else->"${l.colors.size} tonos"}
                                    else->null
                                }
                                if(subtitle!=null)Text(subtitle,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if(picked)Icon(Icons.Rounded.Check,"Seleccionada") else if(l.mode in 101..180)Icon(Icons.Rounded.Lightbulb,"Sin móvil",Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
}

class LightPlayback:android.app.Service(){
    companion object{
        internal var owner=java.lang.ref.WeakReference<MainActivity>(null)
    }
    override fun onBind(intent:android.content.Intent?):android.os.IBinder?=null
    override fun onStartCommand(intent:android.content.Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="stop"){
            owner.get()?.stopActive()
            stopSelf()
            return START_NOT_STICKY
        }
        val manager=getSystemService(android.app.NotificationManager::class.java)
        manager.createNotificationChannel(android.app.NotificationChannel("lights","Efectos en vivo",android.app.NotificationManager.IMPORTANCE_LOW))
        val open=android.app.PendingIntent.getActivity(this,91,android.content.Intent(this,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),android.app.PendingIntent.FLAG_IMMUTABLE)
        val stop=android.app.PendingIntent.getService(this,92,android.content.Intent(this,LightPlayback::class.java).setAction("stop"),android.app.PendingIntent.FLAG_IMMUTABLE)
        val notification=android.app.Notification.Builder(this,"lights")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Fairy Expand").setContentText("Efecto en vivo")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(android.app.Notification.Action.Builder(null as android.graphics.drawable.Icon?,"Detener",stop).build()).build()
        startForeground(91,notification)
        if(owner.get()==null)stopSelf()
        return START_NOT_STICKY
    }
}

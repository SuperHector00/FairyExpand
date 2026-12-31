package com.hellofairy.expand

import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

private val limits=mapOf("gap2" to 0..60,"gap3" to 0..60,"cool" to 0..25,"trim" to -45..45,"wraps" to 6..28,"level" to 1..100,"players" to 2..12,"spaceSpeed" to 1..100)
private val flags=listOf("baseFirst","leftHand","expand","match")
private fun reverseKey(id:String)="reverse"+if(id in listOf("RSL8","M2-A","M2-B"))id else controllers.getValue(id)
private val slots get()=controllers.keys.toList()
private fun encodeTree(p:SharedPreferences,route:List<String>):String{
    TreeMapState.setup(p,route)
    val data=JSONObject().put("format","FairyExpand-1")
    val devices=JSONArray()
    for(id in slots){
        val address=controllers.getValue(id)
        require(android.bluetooth.BluetoothAdapter.checkBluetoothAddress(address))
        devices.put(JSONObject().put("ble",address).put("name",p.getString("name.$id","")).put("reverse",p.getBoolean(reverseKey(id),false)))
    }
    data.put("devices",devices).put("order",JSONArray(route.map{slots.indexOf(it)}))
    val groups=JSONArray()
    for(key in p.getStringSet("groups",emptySet()).orEmpty()){
        groups.put(JSONObject().put("name",p.getString("name.$key","")).put("members",JSONArray(key.split(",").map{slots.indexOf(it)})))
    }
    data.put("groups",groups).put("all",p.getString("name.Todas",""))
    for(k in limits.keys+flags)if(p.contains(k))data.put(k,p.all[k])
    data.put("looks",JSONArray(p.getStringSet("myLooks",emptySet()).orEmpty().toList()))
    if(p.contains("art"))data.put("art",p.getString("art",""))
    data.put("favorites",p.getString("fav",""))
    val coords=JSONArray()
    TreeMapState.points(p).values.forEach{coords.put(JSONArray(listOf(it.id,it.az,it.height)))}
    return data.put("map",coords).toString()
}
private class TreeFile(val data:JSONObject){
    val dev=data.getJSONArray("devices")
    val order=data.getJSONArray("order")
    val route=List(3){slots[order.getInt(it)]}
    val mac=List(3){dev.getJSONObject(it).getString("ble")}
    val names=List(3){dev.getJSONObject(it).getString("name").take(25)}
    val reverse=List(3){dev.getJSONObject(it).getBoolean("reverse")}
    val looks=data.getJSONArray("looks").let{a->List(a.length()){a.getString(it)}}
    val favorites=data.getString("favorites").split(",").mapNotNull{it.toIntOrNull()}.filter{it in 1..80}
    val points=data.getJSONArray("map").let{a->List(a.length()){i->
        val b=a.getJSONArray(i)
        Spot(b.getInt(0),b.getDouble(1),b.getDouble(2)).also{require(it.id in 0..599 && it.az in -7.0..7.0 && it.height in 0.0..1.0)}
    }.associateBy{it.id}}
    val groups=data.getJSONArray("groups").let{a->List(a.length()){i->
        val g=a.getJSONObject(i)
        val m=g.getJSONArray("members")
        val ids=List(m.length()){slots[m.getInt(it)]}.distinct().sorted()
        require(ids.size in 2..3)
        ids.joinToString(",") to g.getString("name").take(25)
    }.toMap()}
    init{
        require(data.getString("format")=="FairyExpand-1" && dev.length()==3 && route.distinct().size==3)
        require(mac.distinct().size==3 && mac.all{android.bluetooth.BluetoothAdapter.checkBluetoothAddress(it)})
        if("RSL8" !in slots)require(mac==controllers.values.toList())
        limits.forEach{(k,r)->if(data.has(k))require(data.getInt(k) in r)}
        flags.forEach{if(data.has(it))data.getBoolean(it)}
        if(data.has("art")){
            val art=data.getString("art").split(",").map{it.toInt()}
            require(art.size==600 && art.all{it in 0..179 || it in 250..255})
        }
        require(looks.size<=500 && points.size==data.getJSONArray("map").length())
        for(s in looks){
            val a=JSONArray(s)
            val mode=a.getInt(1)
            val c=a.getJSONArray(3)
            require(s.length<4096 && a.getString(0).length<=40 && a.getInt(2) in 1..100 && mode in 0..180 && mode !in listOf(9,42,100))
            require(c.length()<=64 && (0 until c.length()).all{c.getInt(it) in 0..179 || c.getInt(it) in 250..255})
            if(mode in 43..90 || mode in 95..99 || mode in 37..38 || mode==29)require(c.length()==8)
            if(mode in 6..8 || mode in 34..36)require(c.length()>0)
            a.getBoolean(4)
        }
    }
    fun install(ctx:MainActivity,p:SharedPreferences){
        val e=p.edit()
        for(k in p.all.keys)if(k.startsWith("name.") || k.startsWith("reverse") || k.startsWith("map.") || k in limits || k in flags)e.remove(k)
        slots.forEachIndexed{i,id->
            if("RSL8" in slots)e.putString("device.$id",mac[i])
            if(names[i].isNotBlank())e.putString("name.$id",names[i])
            e.putBoolean(reverseKey(id),reverse[i])
        }
        if(data.optString("all").isNotBlank())e.putString("name.Todas",data.optString("all").take(25))
        groups.forEach{(k,v)->e.putString("name.$k",v)}
        e.putStringSet("groups",groups.keys).putString("active","Todas")
        limits.keys.forEach{if(data.has(it))e.putInt(it,data.getInt(it))}
        flags.forEach{if(data.has(it))e.putBoolean(it,data.getBoolean(it))}
        if(data.has("art"))e.putString("art",data.getString("art"))
        e.putStringSet("myLooks",looks.toSet()).putString("fav",favorites.joinToString(",")).apply()
        ctx.getPreferences(0).edit().putString("order",route.joinToString(",")).apply()
        TreeMapState.setup(p,route)
        TreeMapState.save(p,points)
        ctx.recreate()
    }
}
@Composable internal fun Transfer(route:List<String>,enabled:Boolean){
    val activity=androidx.activity.compose.LocalActivity.current as MainActivity
    val ctx=LocalContext.current
    val p=ctx.getSharedPreferences("studio",0)
    var message by remember{mutableStateOf("")}
    var candidate by remember{mutableStateOf<TreeFile?>(null)}
    val save=rememberLauncherForActivityResult(CreateDocument("application/json")){uri->if(uri!=null){
        message=runCatching{
            val bytes=encodeTree(p,route).also{TreeFile(JSONObject(it))}.toByteArray()
            require(bytes.size<=524288)
            requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).use{it.write(bytes)}
            "Montaje guardado"
        }.getOrDefault("No se pudo exportar. Revisa las tres direcciones.")
    }}
    val open=rememberLauncherForActivityResult(OpenDocument()){uri->if(uri!=null){
        runCatching{
            val b=ByteArrayOutputStream()
            requireNotNull(ctx.contentResolver.openInputStream(uri)).use{input->
                val buf=ByteArray(8192)
                while(true){val n=input.read(buf);if(n<0)break;require(n>0 && b.size()+n<=524288);b.write(buf,0,n)}
            }
            candidate=TreeFile(JSONObject(b.toString("UTF-8")))
        }.onFailure{message="Archivo incompatible o incompleto. No se cambió el montaje."}
    }}
    Text("Compartir montaje",style=MaterialTheme.typography.titleMedium)
    Text("El archivo contiene las direcciones Bluetooth, nombres, grupos, mapa, dibujo, efectos y ajustes. Compártelo solo con personas de confianza.",style=MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton({save.launch("Mi-arbol.json")},enabled=enabled){Text("Exportar")}
        FilledTonalButton({open.launch(arrayOf("application/json","text/plain","application/octet-stream"))},enabled=enabled){Text("Importar")}
    }
    if(message.isNotEmpty())Text(message)
    candidate?.let{file->
        AlertDialog(onDismissRequest={candidate=null},title={Text("¿Usar este montaje?")},text={
            val order=file.route.joinToString(" → "){id->val i=slots.indexOf(id);file.names[i].ifBlank{listOf("Cometa","Rodolfo","Estrella")[i]}}
            Text("$order\n${file.points.size} posiciones · ${file.looks.size} efectos\n\nReemplaza conexiones, mapas, ajustes, grupos, efectos, dibujo incluido y favoritos. Exporta antes el montaje actual si quieres conservarlo.")
        },confirmButton={TextButton({candidate=null;file.install(activity,p)}){Text("Aplicar")}},dismissButton={TextButton({candidate=null}){Text("Cancelar")}})
    }
}

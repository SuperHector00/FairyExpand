package com.hellofairy.expand

import android.content.Intent
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.*

internal val spaceNames=listOf("Abanico","Carrusel","Faro","Cascada","Doble hélice","Discoteca","Amanecer","Lluvia vertical","Aurora","Ruleta","Calibrar","Frente","Identificar")
@Composable internal fun SpacePanel(initial:Int,active:Int,online:Boolean,route:List<String>,play:(Int)->Unit,close:()->Unit){
    val ctx=LocalContext.current
    val prefs=ctx.getSharedPreferences("studio",0)
    val map=TreeMapState
    map.setup(prefs,route)
    var page by remember{mutableIntStateOf(initial)}
    var camera by remember{mutableStateOf(false)}
    var side by remember{mutableIntStateOf(0)}
    var speed by remember{mutableIntStateOf(prefs.getInt("spaceSpeed",72))}
    var n by remember{mutableIntStateOf(prefs.getInt("players",6))}
    var fx by remember{mutableStateOf(prefs.getBoolean("click",false))}
    var chip by remember{mutableStateOf(prefs.getBoolean("chip",true))}
    val ask=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){camera=it;if(!it)map.result="Permite la cámara para escanear."}
    val notify=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
    val pickAudio=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null && uri.scheme=="content"){
            ctx.startForegroundService(Intent(ctx,Carols::class.java).setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
    }
    fun audio(track:Int=-1){
        if(android.os.Build.VERSION.SDK_INT>=33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)notify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        ctx.startForegroundService(Intent(ctx,Carols::class.java).putExtra("track",track))
    }
    fun dismiss(){if(active==210)play(-1);close()}
    Dialog(onDismissRequest={dismiss()},properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize()){
            Column(Modifier.safeDrawingPadding().padding(horizontal=18.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(listOf("Espaciales","Ruleta","Mapa del árbol","Villancicos")[page],Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
                    TextButton({dismiss()}){Text("Cerrar")}
                }
                if(active!=210)LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    items(4){i->FilterChip(page==i,{camera=false;page=i},{Text(listOf("Luces","Juego","Mapa","Audio")[i])})}
                }
                if(active in 200..212)TextButton({play(-1)}){Text("Detener · "+spaceNames[active-200])}
                if(!online && page!=3)Text("Conecta las tres tiras para iluminar el árbol.")
                key(page){
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    when(page){
                        0->{
                            Text("Velocidad · $speed")
                            Slider(speed.toFloat(),{speed=it.roundToInt()},valueRange=1f..100f,onValueChangeFinished={prefs.edit().putInt("spaceSpeed",speed).apply();if(active in 200..208)play(active)})
                            val notes=listOf("Un sector que gira","Seis colores alrededor","Un haz estrecho","Ola descendente","Dos cintas entrelazadas","Sectores alternos","Desde la base","Gotas por la cara del árbol","Cortinas de luz")
                            repeat(9){i->
                                Surface({play(200+i)},enabled=online,shape=MaterialTheme.shapes.large,color=if(active==200+i)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer){
                                    Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                                        Canvas(Modifier.size(56.dp)){
                                            repeat(36){j->
                                                val a=j*PI/18
                                                val c=spaceColor(200+i,if(active==200+i)map.step.coerceAtLeast(0) else 23,Spot(j,a,j/36.0))
                                                drawCircle(if(c==254)Color.Gray.copy(.24f) else if(c==255)Color.White else Color.hsv(c*2f,.86f,1f),size.width*.034f,center+androidx.compose.ui.geometry.Offset(sin(a).toFloat(),cos(a).toFloat())*size.width*.41f)
                                            }
                                        }
                                        Column(Modifier.padding(start=14.dp)){Text(spaceNames[i],style=MaterialTheme.typography.titleMedium);Text(notes[i],style=MaterialTheme.typography.bodySmall)}
                                    }
                                }
                            }
                        }
                        1->{
                            Text("El 1 está al frente. Los números avanzan hacia tu derecha mirando al árbol.")
                            val win=map.winner
                            val step=map.step
                            val index=if(active==209 && step>=0)(win+sector(step,48,n))%n else -1
                            Box(Modifier.fillMaxWidth().height(260.dp),contentAlignment=Alignment.Center){
                                Canvas(Modifier.size(218.dp)){
                                    for(j in 0 until n)drawArc(Color.hsv(j*360f/n,.72f,if(index==j)1f else .53f),90f-360f*j/n-180f/n+2,360f/n-4,false,style=Stroke(26.dp.toPx()))
                                }
                                repeat(n){i->
                                    val rad=i*2*PI/n
                                    Text((i+1).toString(),Modifier.offset((sin(rad)*108).dp,(cos(rad)*108).dp),color=Color.White)
                                }
                                Text(if(index<0)"$n jugadores" else if(step>=48)"¡Ganó el ${index+1}!" else "${index+1}",style=MaterialTheme.typography.headlineMedium)
                            }
                            Text("Participantes · $n")
                            Slider(n.toFloat(),{n=it.roundToInt();prefs.edit().putInt("players",n).apply()},enabled=active!=209,valueRange=2f..12f,steps=9)
                            Row(verticalAlignment=Alignment.CenterVertically){Text("Sonido del giro",Modifier.weight(1f));Switch(fx,{fx=it;prefs.edit().putBoolean("click",fx).apply()},enabled=active!=209)}
                            Button({play(209)},Modifier.fillMaxWidth(),enabled=online && (active!=209 || step>=48)){Text("Girar")}
                            TextButton({play(211)},enabled=online){Text("Mostrar el frente")}
                        }
                        2->{
                            val points=remember(map.revision){map.points(prefs)}
                            Text("${points.size} de 600 ubicados · resto estimado")
                            if(map.result.isNotBlank())Text(map.result)
                            if(!camera){
                                Text("Apoya el teléfono en vertical. Centra la punta y la base dentro del triángulo. Repite desde varios lados, sin moverlo durante cada lectura.")
                                Button({map.result="";ask.launch(android.Manifest.permission.CAMERA)},enabled=online){Text("Abrir cámara")}
                                OutlinedButton({play(211)},enabled=online){Text("Comprobar frente")}
                                Manual(points,online,play)
                            }else{
                                val texture=remember{TextureView(ctx)}
                                val device=remember{TreeCamera(texture)}
                                DisposableEffect(texture){texture.surfaceTextureListener=device;onDispose{device.release();map.cancel()}}
                                Box(Modifier.width(225.dp).aspectRatio(2f/3).align(Alignment.CenterHorizontally)){
                                    AndroidView({texture},Modifier.fillMaxSize())
                                    Canvas(Modifier.fillMaxSize()){
                                        drawPath(Path().apply{moveTo(size.width*.5f,size.height*.06f);lineTo(size.width*.06f,size.height*.94f);lineTo(size.width*.94f,size.height*.94f);close()},Color.White,style=Stroke(2f))
                                    }
                                }
                                if(active==210)Text("Lectura ${(map.step+1).coerceIn(0,24)} / 24 · mantén el teléfono fijo")
                                else{
                                    LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(4){i->FilterChip(i==side,{side=i},{Text(listOf("Frente","Derecha","Atrás","Izquierda")[i])})}}
                                    Button({map.start(side);play(210)},enabled=online && map.preview!=null){Text("Leer esta cara")}
                                    TextButton({camera=false}){Text("Cerrar cámara")}
                                }
                            }
                        }
                        3->{
                            if(SoundState.playing>=0)FilledTonalButton({
                                ctx.startService(Intent(ctx,Carols::class.java).setAction(if(SoundState.paused)"play" else "pause"))
                            },Modifier.fillMaxWidth()){Text(if(SoundState.paused)"Continuar" else "Pausar")}
                            var laps by remember{mutableIntStateOf(prefs.getInt("songLaps",3))}
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Text("Vueltas")
                                listOf(1,2,3,5).forEach{n->FilterChip(laps==n,{laps=n;prefs.edit().putInt("songLaps",n).apply()},{Text("$n")})}
                            }
                            Text("Sonido del teléfono · reproducción aleatoria en segundo plano")
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                listOf("Serie clásica","Caja musical").forEachIndexed{i,label->FilterChip(chip==(i==0),{
                                    chip=i==0;prefs.edit().putBoolean("chip",chip).apply()
                                    if(SoundState.playing in songs.indices)audio(SoundState.playing)
                                },{Text(label)})}
                            }
                            if(SoundState.error.isNotBlank())Text(SoundState.error)
                            Button({audio()},Modifier.fillMaxWidth()){Text(if(SoundState.playing<0)"Reproducir al azar" else "Siguiente")}
                            if(SoundState.playing>=0)OutlinedButton({ctx.stopService(Intent(ctx,Carols::class.java))},Modifier.fillMaxWidth()){Text("Detener audio")}
                            OutlinedButton({pickAudio.launch(arrayOf("audio/*","video/mp4"))},Modifier.fillMaxWidth()){
                                Text(if(SoundState.playing==songs.size)"♫ Mi audio · cambiar archivo" else "Repetir un archivo del teléfono")
                            }
                            songs.forEachIndexed{i,s->TextButton({audio(i)}){Text(if(SoundState.playing==i)"♫  $s" else s)}}
                        }
                    }
                    Spacer(Modifier.height(30.dp))
                }}
            }
        }
    }
}
@Composable private fun Manual(points:Map<Int,Spot>,online:Boolean,play:(Int)->Unit){
    val p=LocalContext.current.getSharedPreferences("studio",0)
    var id by remember{mutableIntStateOf(0)}
    var a by remember(id){mutableFloatStateOf(((points[id]?.az?:0.0)*180/PI%360+360).toFloat()%360)}
    var h by remember(id){mutableFloatStateOf(points[id]?.height?.toFloat()?:.5f)}
    var confirm by remember{mutableStateOf(false)}
    Text("Ajustar un LED",style=MaterialTheme.typography.titleMedium)
    Row(verticalAlignment=Alignment.CenterVertically){
        TextButton({id=(id+599)%600}){Text("−")}
        Text("LED ${id+1}")
        TextButton({id=(id+1)%600}){Text("+")}
        TextButton({p.edit().putInt("locate",id).apply();play(212)},enabled=online){Text("Identificar")}
    }
    Slider(id.toFloat(),{id=it.roundToInt()},valueRange=0f..599f)
    Text("Dirección · ${a.roundToInt()}° desde el frente")
    Slider(a,{a=it},valueRange=0f..359f)
    Text("Desde la punta · ${(100*h).roundToInt()} %")
    Slider(h,{h=it})
    Button({TreeMapState.save(p,points+(id to Spot(id,a*PI/180,h.toDouble())))}){Text("Guardar posición")}
    if(points.isNotEmpty())TextButton({if(confirm){TreeMapState.save(p,emptyMap());confirm=false}else confirm=true}){Text(if(confirm)"Confirmar borrado del mapa" else "Restablecer mapa")}
}

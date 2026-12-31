@file:Suppress("DEPRECATION")
package com.hellofairy.expand

import android.content.SharedPreferences
import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.view.TextureView
import androidx.compose.runtime.*
import kotlin.math.PI

internal object TreeMapState {
    var revision by mutableIntStateOf(0)
    var result by mutableStateOf("")
    var winner by mutableIntStateOf(-1)
    var step by mutableIntStateOf(-1)
    var preview by mutableStateOf<TextureView?>(null)
    var side=0
    private val frames=mutableListOf<ByteArray>()
    private var key=""
    fun setup(p:SharedPreferences,route:List<String>){
        val signature=route.joinToString()+p.all.filterKeys{it.startsWith("reverse")||it.startsWith("gap")}.toSortedMap().toString()
        key="map."+signature.hashCode()
    }
    fun points(p:SharedPreferences):Map<Int,Spot> = p.getStringSet(key,emptySet()).orEmpty().mapNotNull{
        runCatching{val a=it.split(",");Spot(a[0].toInt(),a[1].toDouble(),a[2].toDouble())}.getOrNull()
    }.associateBy{it.id}
    fun save(p:SharedPreferences,items:Map<Int,Spot>){
        p.edit().putStringSet(key,items.values.map{"${it.id},${it.az},${it.height}"}.toSet()).apply()
        revision++
    }
    fun start(s:Int){side=s;frames.clear();result=""}
    fun cancel(){frames.clear()}
    fun capture(p:SharedPreferences,t:Int):Boolean{
        if(t==0)frames.clear()
        val bitmap=preview?.getBitmap(240,360)?:return false
        val pixels=IntArray(240*360)
        bitmap.getPixels(pixels,0,240,0,0,240,360)
        bitmap.recycle()
        frames.add(ByteArray(pixels.size){(pixels[it] shr 8).toByte()})
        if(t==23){
            val found=decodeViews(frames,240,360,side)
            frames.clear()
            val valid=found.filterValues{kotlin.math.abs(it.az-side*PI/2)<PI*.40}
            if(valid.size>=5)save(p,points(p)+valid)
            result=if(valid.size<5)"Señal insuficiente. Repite sin mover el teléfono." else "${valid.size} puntos estimados en esta vista"
        }
        return true
    }
}

internal class TreeCamera(private val view:TextureView):TextureView.SurfaceTextureListener{
    private var cam:Camera?=null
    override fun onSurfaceTextureAvailable(surface:SurfaceTexture,w:Int,h:Int){
        runCatching{
            val info=Camera.CameraInfo()
            val id=(0 until Camera.getNumberOfCameras()).first{Camera.getCameraInfo(it,info);info.facing==Camera.CameraInfo.CAMERA_FACING_BACK}
            val c=Camera.open(id);cam=c
            val params=c.parameters
            val size=params.supportedPreviewSizes.minByOrNull{kotlin.math.abs(it.width/it.height.toDouble()-1.5)+kotlin.math.abs(it.width-960)/5000.0}!!
            params.setPreviewSize(size.width,size.height)
            c.parameters=params
            c.setDisplayOrientation((info.orientation-90*view.display.rotation+360)%360)
            c.setPreviewTexture(surface);c.startPreview()
            TreeMapState.preview=view
        }.onFailure{release();TreeMapState.result="Cámara no disponible"}
    }
    fun release(){
        if(TreeMapState.preview===view)TreeMapState.preview=null
        runCatching{cam?.stopPreview()};cam?.release();cam=null
    }
    override fun onSurfaceTextureDestroyed(s:SurfaceTexture):Boolean{release();return true}
    override fun onSurfaceTextureUpdated(s:SurfaceTexture){}
    override fun onSurfaceTextureSizeChanged(s:SurfaceTexture,w:Int,h:Int){}
}

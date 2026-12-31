package com.hellofairy.expand

import android.app.*
import android.content.*
import android.media.*
import android.os.IBinder
import androidx.compose.runtime.*

internal val songs=listOf("Cascabeles","Noche de paz","El primer Noel","El buen rey","God Rest Ye Merry","Acebo y hiedra","Navidad","Joy to the World","Adeste Fideles","Hark! The Herald Angels Sing")
internal object SoundState{
    var playing by mutableIntStateOf(-1)
    var error by mutableStateOf("")
}
class Carols:Service(){
    private var player:MediaPlayer?=null
    private var bag=mutableListOf<Int>()
    private var focus:AudioFocusRequest?=null
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    override fun onBind(intent:Intent?):IBinder?=null
    private fun notification(title:String):Notification{
        val stop=PendingIntent.getService(this,0,Intent(this,Carols::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this,"carols").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(title)
            .setContentText("Fairy Expand · Villancicos").setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE))
            .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,"Detener",stop).build()).build()
    }
    private fun next(){
        val prefs=getSharedPreferences("studio",0)
        val chip=prefs.getBoolean("chip",true)
        val ids=if(chip)listOf(R.raw.chip_jingle,R.raw.chip_noche,R.raw.chip_firstnowell,R.raw.chip_wenceslas,R.raw.chip_godrest,R.raw.chip_hollyivy,R.raw.chip_christmasday,R.raw.chip_joy,R.raw.chip_adeste,R.raw.chip_hark)
          else listOf(R.raw.jingle,R.raw.noche,R.raw.firstnowell,R.raw.wenceslas,R.raw.godrest,R.raw.hollyivy,R.raw.christmasday,R.raw.joy,R.raw.adeste,R.raw.hark)
        if(bag.isEmpty()){
            bag=ids.indices.shuffled().toMutableList()
            if(bag.first()==SoundState.playing)bag.add(bag.removeAt(0))
        }
        val i=bag.removeAt(0)
        player?.release()
        player=null
        runCatching{
            player=MediaPlayer.create(this,ids[i],attributes,0)?:error("audio")
            player!!.apply{
                setVolume(.35f,.35f)
                setOnCompletionListener{next()}
                setOnErrorListener{_,_,_->SoundState.error="Audio no disponible";stopSelf();true}
                start()
            }
            SoundState.playing=i
            startForeground(72,notification(songs[i]))
        }.onFailure{SoundState.error="No se pudo reproducir";stopSelf()}
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="stop"){stopSelf();return START_NOT_STICKY}
        val manager=getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("carols","Villancicos",NotificationManager.IMPORTANCE_LOW))
        startForeground(72,notification("Villancicos"))
        SoundState.error=""
        if(focus==null){
            focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener{if(it<0)stopSelf()}.build()
            if(getSystemService(AudioManager::class.java).requestAudioFocus(focus!!)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
                SoundState.error="Audio ocupado";stopSelf();return START_NOT_STICKY
            }
        }
        val file=intent?.data
        if(file!=null){
            player?.release()
            val local=MediaPlayer()
            player=local
            SoundState.playing=songs.size
            runCatching{
                local.setAudioAttributes(attributes)
                local.setVolume(.35f,.35f)
                local.setOnErrorListener{_,_,_->SoundState.error="Archivo no disponible";stopSelf();true}
                local.setOnPreparedListener{if(player===it){it.isLooping=true;it.start()}}
                local.setDataSource(this,file)
                local.prepareAsync()
                startForeground(72,notification("Mi audio · repetir"))
            }.onFailure{SoundState.error="No se pudo abrir el archivo";stopSelf()}
            return START_NOT_STICKY
        }
        intent?.getIntExtra("track",-1)?.takeIf{it in songs.indices}?.let{bag.remove(it);bag.add(0,it)}
        next()
        return START_NOT_STICKY
    }
    override fun onDestroy(){
        player?.release();player=null
        focus?.let{getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it)}
        SoundState.playing=-1
        super.onDestroy()
    }
}

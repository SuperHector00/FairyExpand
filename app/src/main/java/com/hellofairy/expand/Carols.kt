package com.hellofairy.expand

import android.app.*
import android.content.*
import android.media.*
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import androidx.compose.runtime.*

internal val songs=listOf("Cascabeles","Noche de paz","El primer Noel","El buen rey","God Rest Ye Merry","Acebo y hiedra","Navidad","Joy to the World","Adeste Fideles","Hark! The Herald Angels Sing")
internal object SoundState{
    var playing by mutableIntStateOf(-1)
    var paused by mutableStateOf(false)
    var error by mutableStateOf("")
}
class Carols:Service(){
    private var player:MediaPlayer?=null
    private var bag=mutableListOf<Int>()
    private var focus:AudioFocusRequest?=null
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    override fun onBind(intent:Intent?):IBinder?=null
    private lateinit var session:MediaSession
    private val cover by lazy {
        val bitmap=android.graphics.Bitmap.createBitmap(512,512,android.graphics.Bitmap.Config.ARGB_8888)
        val canvas=android.graphics.Canvas(bitmap)
        canvas.drawColor(0xff191329.toInt())
        applicationInfo.loadIcon(packageManager).apply{setBounds(44,44,468,468);draw(canvas)}
        bitmap
    }
    private var title="Villancicos"
    private var prepared=false
    override fun onCreate(){
        super.onCreate()
        session=MediaSession(this,"Fairy Expand")
        session.setCallback(object:MediaSession.Callback(){
            override fun onPlay(){resumeTrack()}
            override fun onPause(){pauseTrack()}
            override fun onSkipToNext(){skip()}
            override fun onSkipToPrevious(){seek(0)}
            override fun onSeekTo(pos:Long){seek(pos)}
            override fun onStop(){stopSelf()}
        })
        session.setSessionActivity(PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE))
    }
    private fun seek(pos:Long){
        val current=player?:return
        if(!prepared)return
        current.seekTo(pos.coerceIn(0,current.duration.coerceAtLeast(0).toLong()),MediaPlayer.SEEK_CLOSEST)
        sync(pos)
    }
    private fun skip(){if(prepared && SoundState.playing in songs.indices)next()}
    private fun pauseTrack(){
        if(!prepared)return
        player?.pause()
        sync()
    }
    private fun resumeTrack(){
        if(!prepared)return
        val request=focus?:return
        if(getSystemService(AudioManager::class.java).requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
            player?.start()
            sync()
        }
    }
    private fun publish(label:String){
        prepared=true
        title=label
        session.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE,title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST,"Fairy Expand")
            .putString(MediaMetadata.METADATA_KEY_ALBUM,"Luces de Navidad")
            .putLong(MediaMetadata.METADATA_KEY_DURATION,player!!.duration.toLong())
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART,cover).build())
        session.isActive=true
        sync()
    }
    private fun sync(position:Long=player?.currentPosition?.toLong()?:0L){
        val active=player?.isPlaying==true
        SoundState.paused=!active
        val actions=PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            (if(SoundState.playing in songs.indices)PlaybackState.ACTION_SKIP_TO_NEXT else 0L)
        session.setPlaybackState(PlaybackState.Builder().setActions(actions)
            .setState(if(active)PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,position,if(active)1f else 0f).build())
        startForeground(72,notification(title))
    }
    private fun notification(label:String):Notification{
        fun action(id:Int,icon:Int,text:String,cmd:String)=Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,icon),text,
            PendingIntent.getService(this,id,Intent(this,Carols::class.java).setAction(cmd),PendingIntent.FLAG_IMMUTABLE)).build()
        val paused=SoundState.paused
        val builder=Notification.Builder(this,"carols").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(label)
            .setContentText("Fairy Expand").setLargeIcon(cover).setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(!paused)
            .setContentIntent(PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE))
            .addAction(action(2,android.R.drawable.ic_media_previous,"Reiniciar","restart"))
            .addAction(if(paused)action(3,android.R.drawable.ic_media_play,"Continuar","play") else action(4,android.R.drawable.ic_media_pause,"Pausa","pause"))
        if(SoundState.playing in songs.indices)builder.addAction(action(5,android.R.drawable.ic_media_next,"Siguiente","next"))
        builder.addAction(action(6,android.R.drawable.ic_delete,"Detener","stop"))
        return builder.setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0,1,2)).build()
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
        prepared=false
        player?.release()
        player=null
        runCatching{
            player=MediaPlayer.create(this,ids[i],attributes,0)?:error("audio")
            player!!.apply{
                setVolume(.35f,.35f)
                var lap=1
                setOnCompletionListener{current->
                    if(current===player){
                        if(lap<prefs.getInt("songLaps",3).coerceIn(1,5)){
                            lap++
                            current.start();sync(0)
                        }else next()
                    }
                }
                setOnErrorListener{_,_,_->SoundState.error="Audio no disponible";stopSelf();true}
                start()
            }
            SoundState.playing=i
            publish(songs[i])
        }.onFailure{SoundState.error="No se pudo reproducir";stopSelf()}
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action!=null){
            when(intent.action){
                "stop"->stopSelf()
                "restart"->seek(0)
                "pause"->pauseTrack()
                "play"->resumeTrack()
                "next"->skip()
            }
            if(player==null)stopSelf()
            return START_NOT_STICKY
        }
        val manager=getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("carols","Villancicos",NotificationManager.IMPORTANCE_LOW))
        startForeground(72,notification("Villancicos"))
        SoundState.error=""
        if(focus==null){
            focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener{if(it<0)pauseTrack()}.build()
            if(getSystemService(AudioManager::class.java).requestAudioFocus(focus!!)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
                SoundState.error="Audio ocupado";stopSelf();return START_NOT_STICKY
            }
        }
        val file=intent?.data
        if(file!=null){
            prepared=false
        player?.release()
            val local=MediaPlayer()
            player=local
            SoundState.playing=songs.size
            runCatching{
                local.setAudioAttributes(attributes)
                local.setVolume(.35f,.35f)
                local.setOnErrorListener{_,_,_->SoundState.error="Archivo no disponible";stopSelf();true}
                local.setOnPreparedListener{if(player===it){it.isLooping=true;it.start();publish("Mi audio")}}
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
        prepared=false;session.isActive=false;session.release();SoundState.paused=false
        player?.release();player=null
        focus?.let{getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it)}
        SoundState.playing=-1
        super.onDestroy()
    }
}

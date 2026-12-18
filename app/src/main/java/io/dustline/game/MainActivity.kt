package io.dustline.game

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.animation.ValueAnimator

enum class Screen { BASE, MAP, GARAGE, OPTIONS, PLAY, PAUSE, FINISH, RESULT }
class Session(context:Context) {
    private val prefs=context.getSharedPreferences("campaign",Context.MODE_PRIVATE)
    val profile=Profile().apply {
        coins=prefs.getInt("scrap",0)
        for(i in stars.indices) stars[i]=prefs.getInt("star$i",0)
        for(i in ranks.indices) ranks[i]=prefs.getInt("rank$i",0)
    }
    var selected=prefs.getInt("selected",profile.unlocked).coerceIn(0,profile.unlocked)
    var screen=Screen.BASE
    var previous=Screen.BASE
    var run:Run?=null
    var payout=0
    var sound=prefs.getBoolean("audio",true)
    var motion=prefs.getBoolean("motion",true) && ValueAnimator.areAnimatorsEnabled()
    val audio=SoundPool.Builder().setMaxStreams(9).setAudioAttributes(AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val sounds=intArrayOf(R.raw.fire,R.raw.blast,R.raw.upgrade,R.raw.hit,R.raw.win,R.raw.lose,R.raw.tap,R.raw.missile)
        .map{audio.load(context,it,1)}
    private var shots=0
    fun cue(c:Cue){
        if(!sound || c==Cue.FIRE && shots++%2!=0) return
        val v=when(c){ Cue.FIRE->.12f;Cue.BLAST->.31f;Cue.MISSILE->.21f;else->.58f }
        audio.play(sounds[c.ordinal],v,v,if(c==Cue.FIRE)0 else 1,0,1f)
    }
    fun save(){
        prefs.edit().apply{
            putInt("scrap",profile.coins); putInt("selected",selected)
            putBoolean("audio",sound); putBoolean("motion",motion)
            profile.stars.forEachIndexed { i,n-> putInt("star$i",n) }
            profile.ranks.forEachIndexed { i,n-> putInt("rank$i",n) }
        }.apply()
    }
    fun start(level:Int=selected){
        selected=level.coerceIn(0,profile.unlocked)
        run=Run(selected,profile,::cue); screen=Screen.PLAY; save()
    }
    fun settle(r:Run){
        val before=profile.coins
        if(profile.bank(r)){
            payout=profile.coins-before
            if(r.won) selected=minOf(LEVELS-1,r.level+1)
            save()
        }
    }
    fun leave(){
        if(screen==Screen.PAUSE) run?.let{ it.done=true; settle(it) }
        screen=Screen.BASE;run=null
    }
    fun pause(){
        if(screen==Screen.PLAY) screen=Screen.PAUSE
        if(screen==Screen.FINISH) screen=Screen.RESULT
        audio.autoPause()
    }
    fun back(){
        when(screen){
            Screen.PLAY->pause()
            Screen.PAUSE->screen=Screen.PLAY
            Screen.FINISH->screen=Screen.RESULT
            Screen.GARAGE,Screen.OPTIONS->screen=previous
            else->leave()
        }
    }
}

@Suppress("DEPRECATION")
class MainActivity:Activity(){
    private lateinit var game:Session
    private lateinit var surface:GLSurfaceView
    private lateinit var hud:Dashboard
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        if(android.os.Build.VERSION.SDK_INT>=29) window.decorView.isForceDarkAllowed=false
        game=Session(this)
        surface=GLSurfaceView(this).apply{
            setEGLContextClientVersion(2)
            setEGLConfigChooser(surfaceConfig)
            preserveEGLContextOnPause=true
            setRenderer(Highway(game,resources))
            renderMode=GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        hud=Dashboard(this,game,surface)
        setContentView(FrameLayout(this).apply{addView(surface);addView(hud)})
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        else { game.pause();hud.invalidate() }
    }
    override fun onPause(){
        game.pause(); hud.awake=false; surface.onPause(); super.onPause()
    }
    override fun onResume(){
        super.onResume();surface.onResume();hud.awake=true;hud.reset()
    }
    override fun onDestroy(){ game.audio.release();super.onDestroy() }
    @Deprecated("Platform back on Android 8–14")
    override fun onBackPressed(){
        if(game.screen==Screen.BASE) super.onBackPressed() else { game.back();hud.reset() }
    }
}

package com.bladeblack88.alicehome

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var status: TextView
    private lateinit var handler: Handler
    private val tick = object : Runnable {
        override fun run() {
            val now=Date()
            clock.text=SimpleDateFormat("HH:mm",Locale("ru","RU")).format(now)
            date.text=SimpleDateFormat("EEEE, d MMMM",Locale("ru","RU")).format(now)
            handler.postDelayed(this,1000)
        }
    }
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        handler = Handler(Looper.getMainLooper())
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor=Color.BLACK; window.navigationBarColor=Color.BLACK
        buildDisplay()
        handler.post(tick)
        val permissions= arrayOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION)
        val missing=permissions.filter { checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED }
        if(missing.isNotEmpty()) requestPermissions(missing.toTypedArray(),41) else startVoiceService()
    }
    private fun startVoiceService() {
        val i=Intent(this,VoiceService::class.java)
        try {
            if(android.os.Build.VERSION.SDK_INT>=26) startForegroundService(i) else startService(i)
            status.text="Голосовая активация включена"
        } catch (_: Exception) {
            // Keep the display usable even if Android or the device firmware blocks the voice service.
            status.text="Экран работает · голосовая активация недоступна"
        }
    }
    private fun buildDisplay() {
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK) }
        val screen=FrameLayout(this).apply { addView(Scenery(this@MainActivity),FrameLayout.LayoutParams(-1,-1)) }
        val content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL; setPadding(dp(18),dp(24),dp(18),dp(12)) }
        content.addView(label("АЛИСА ДОМ",12f,Color.LTGRAY),LinearLayout.LayoutParams(-1,dp(30)))
        clock=label("12:35",72f,Color.WHITE).apply { typeface=Typeface.create("sans-serif-light",Typeface.NORMAL); setShadowLayer(16f,0f,2f,Color.BLACK) }
        date=label("",16f,Color.WHITE).apply { setShadowLayer(8f,0f,1f,Color.BLACK) }
        content.addView(clock,LinearLayout.LayoutParams(-1,dp(100)))
        content.addView(date,LinearLayout.LayoutParams(-1,dp(30)))
        content.addView(View(this),LinearLayout.LayoutParams(1,0,1f))
        val cards=LinearLayout(this).apply { gravity=Gravity.CENTER; orientation=LinearLayout.HORIZONTAL }
        cards.addView(card("ПОГОДА","Спросите","«Алиса, погода»"),cardParams())
        cards.addView(card("БУДИЛЬНИК","Голосом","«Алиса, на 7:30»"),cardParams())
        cards.addView(card("УМНЫЙ ДОМ","Скоро","Подключение"),cardParams())
        content.addView(cards,LinearLayout.LayoutParams(-1,dp(76)))
        status=label("Скажите «Алиса»",13f,Color.WHITE)
        content.addView(status,LinearLayout.LayoutParams(-1,dp(38)))
        screen.addView(content,FrameLayout.LayoutParams(-1,-1))
        root.addView(screen,LinearLayout.LayoutParams(-1,0,.73f))
        val speaker=SpeakerPanel(this)
        root.addView(speaker,LinearLayout.LayoutParams(-1,0,.27f))
        speaker.addView(label("xiaomi  •  Умный голосовой дисплей",12f,Color.GRAY),FrameLayout.LayoutParams(-1,-1))
        setContentView(root)
    }
    private fun label(s:String,size:Float,color:Int)=TextView(this).apply { text=s;textSize=size;setTextColor(color);gravity=Gravity.CENTER }
    private fun card(a:String,b:String,c:String)=LinearLayout(this).apply {
        orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(dp(5),dp(6),dp(5),dp(6))
        background=android.graphics.drawable.GradientDrawable().apply { setColor(Color.argb(150,25,20,40));cornerRadius=dp(8).toFloat();setStroke(dp(1),Color.argb(55,255,255,255)) }
        addView(label(a,8f,Color.LTGRAY));addView(label(b,16f,Color.WHITE));addView(label(c,8f,Color.LTGRAY))
    }
    private fun cardParams()=LinearLayout.LayoutParams(0,-1,1f).apply { setMargins(dp(3),0,dp(3),0) }
    override fun onRequestPermissionsResult(code:Int,p:Array<out String>,r:IntArray) {
        super.onRequestPermissionsResult(code,p,r)
        if(code==41 && checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) startVoiceService()
        else status.text="Разреши микрофон для активации «Алиса»"
    }
    override fun onDestroy(){ handler.removeCallbacks(tick); super.onDestroy() }
}

private class Scenery(context:android.content.Context):View(context) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas) {
        val w=width.toFloat();val h=height.toFloat()
        p.shader=LinearGradient(0f,0f,0f,h,intArrayOf(Color.rgb(13,28,66),Color.rgb(100,65,112),Color.rgb(220,120,130),Color.rgb(12,15,24)),null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,p);p.shader=null
        val r=Random(23);p.color=Color.argb(210,255,255,255)
        repeat(90){c.drawCircle(r.nextFloat()*w,r.nextFloat()*h*.56f,r.nextFloat()*1.3f+.3f,p)}
        val back=Path().apply{moveTo(0f,h*.63f);lineTo(w*.13f,h*.39f);lineTo(w*.27f,h*.59f);lineTo(w*.45f,h*.42f);lineTo(w*.63f,h*.62f);lineTo(w*.82f,h*.4f);lineTo(w,h*.61f);lineTo(w,h);lineTo(0f,h);close()}
        p.color=Color.rgb(34,35,48);c.drawPath(back,p)
        val front=Path().apply{moveTo(0f,h*.73f);lineTo(w*.18f,h*.57f);lineTo(w*.32f,h*.72f);lineTo(w*.52f,h*.56f);lineTo(w*.72f,h*.74f);lineTo(w*.9f,h*.57f);lineTo(w,h*.69f);lineTo(w,h);lineTo(0f,h);close()}
        p.color=Color.rgb(9,12,19);c.drawPath(front,p)
    }
}
private class SpeakerPanel(context:android.content.Context):FrameLayout(context) {
    private val mesh=object:View(context){
        private val p=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c:Canvas){
            p.shader=LinearGradient(0f,0f,0f,height.toFloat(),Color.rgb(39,39,41),Color.rgb(13,13,15),Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,width.toFloat(),height.toFloat(),p);p.shader=null;p.color=Color.argb(38,220,220,220)
            val step=5*resources.displayMetrics.density;var y=0f
            while(y<height){var x=0f;while(x<width){c.drawCircle(x,y,.65f,p);x+=step};y+=step}
        }
    }
    init{addView(mesh,LayoutParams(-1,-1))}
}
package io.dustline.game

import android.content.Context
import android.graphics.*
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class Dashboard(context:Context,private val s:Session,private val gl:GLSurfaceView):View(context){
    init { if(android.os.Build.VERSION.SDK_INT>=29) isForceDarkAllowed=false }
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path=Path()
    private val inter=resources.getFont(R.font.inter_bold)
    private val heavy=Typeface.create("sans-serif-black",Typeface.NORMAL)
    private val font=resources.getFont(R.font.inter_semibold)
    private val art=BitmapFactory.decodeResource(resources,R.drawable.cover)
    private val zones=resources.getStringArray(R.array.zones)
    private val names=resources.getStringArray(R.array.missions)
    private val tasks=resources.getStringArray(R.array.tasks)
    private val orders=resources.getStringArray(R.array.orders)
    private val hazards=resources.getStringArray(R.array.hazards)
    private val stories=resources.getStringArray(R.array.story)
    private var chapter=-1
    private val vistas by lazy { BitmapFactory.decodeResource(resources,R.drawable.theaters) }
    private val desert by lazy { BitmapFactory.decodeResource(resources,R.drawable.horizon) }
    private fun task(m:Mission)=tasks[m.order.ordinal].format(m.goal)
    private val parts=resources.getStringArray(R.array.parts)
    private val benefits=resources.getStringArray(R.array.benefits)
    private val navy=0xff08172c.toInt()
    private val panel=0xff132b47.toInt()
    private val light=0xffb8d1e6.toInt()
    private val white=Color.WHITE
    private val yellow=0xffffcd38.toInt()
    private val mint=0xff55efd2.toInt()
    private val dim=0xda08172c.toInt()
    private val profile=s.profile
    private var h=800f
    private var scale=1f
    private lateinit var c:Canvas
    private var prev=0L
    private var debt=0f
    private var held=-1
    private var drag=0f
    private var pointer=-1
    private var active=false
    private data class Action(val rect:RectF,val go:()->Unit)
    private val actions=ArrayList<Action>()
    var awake=false
    fun reset(){ prev=0;debt=0f;held=-1;pointer=-1;invalidate() }
    private fun str(id:Int)=resources.getString(id)
    private fun fmt(id:Int,n:Int)=resources.getString(id,n)
    private fun hit(x:Float,y:Float,w:Float,d:Float,go:()->Unit){
        actions.add(Action(RectF(x,y,x+w,y+d),go))
    }
    override fun performClick():Boolean {
        super.performClick()
        val action=actions.getOrNull(held) ?: return false
        s.cue(Cue.TAP); action.go();reset()
        return true
    }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        val x=e.x/scale; val y=e.y/scale
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                pointer=e.getPointerId(0)
                held=actions.indexOfLast{it.rect.contains(x,y)}
                active=s.screen==Screen.PLAY && held<0
                drag=x
                invalidate()
            }
            MotionEvent.ACTION_MOVE->if(active && pointer==e.getPointerId(0) && s.screen==Screen.PLAY){
                s.run?.let { it.steer=(it.steer+(x-drag)*.032f).coerceIn(-3.7f,3.7f) }
                drag=x
            }
            MotionEvent.ACTION_UP->{
                val a=actions.getOrNull(held)
                if(pointer==e.getPointerId(0) && a!=null && a.rect.contains(x,y)){
                    performClick()
                }
                held=-1;active=false;invalidate()
            }
            MotionEvent.ACTION_CANCEL->{held=-1;active=false;invalidate()}
        }
        return true
    }
    // The transparent Android HUD changes far less often than the road.
    // Keep physics and render requests independent from Android view redraws.
    private var pending=false
    private var lastHud=0L
    private fun schedule(){
        if(!pending){pending=true;postOnAnimation(frame)}
    }
    private val frame=Runnable {
        pending=false
        val r=s.run
        if(awake && r!=null && (s.screen==Screen.PLAY || s.screen==Screen.FINISH)){
            val now=System.nanoTime()
            val dt=if(prev==0L)0f else min(.09f,(now-prev)*.000000001f)
            prev=now
            synchronized(s){
                if(s.screen==Screen.PLAY){
                    debt+=dt
                    while(debt>=1f/60){r.tick(1f/60); debt-=1f/60}
                    if(r.done){s.settle(r);s.screen=Screen.FINISH}
                } else {
                    r.finish+=dt;r.particles(dt);r.shake=max(0f,r.shake-dt)
                    if(r.finish>.83f)s.screen=Screen.RESULT
                }
            }
            gl.requestRender()
            if(now-lastHud>=80000000L || s.screen==Screen.RESULT){
                lastHud=now
                invalidate()
            }
            if(s.screen!=Screen.RESULT)schedule()
        }
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        c=canvas; scale=width/360f; h=height/scale
        canvas.scale(scale,scale); actions.clear()
        val r=s.run
        if(awake && (s.screen==Screen.PLAY || s.screen==Screen.FINISH)) schedule()
        when(s.screen){
            Screen.BASE->base()
            Screen.MAP->map()
            Screen.OPTIONS->options()
            Screen.GARAGE->garage()
            Screen.PLAY,Screen.FINISH->hud(r!!)
            Screen.PAUSE->pause()
            Screen.RESULT->results(r!!)
        }
    }
    private fun fill(col:Int){p.shader=null;p.style=Paint.Style.FILL;p.color=col}
    private fun rect(x:Float,y:Float,w:Float,d:Float,col:Int,r:Float=0f){
        fill(col); c.drawRoundRect(x,y,x+w,y+d,r,r,p)
    }
    private fun line(x:Float,y:Float,a:Float,b:Float,col:Int,w:Float){
        fill(col);p.strokeWidth=w;c.drawLine(x,y,a,b,p)
    }
    private fun circle(x:Float,y:Float,r:Float,col:Int){fill(col);c.drawCircle(x,y,r,p)}
    private fun text(t:String,x:Float,y:Float,size:Float,col:Int=white,align:Paint.Align=Paint.Align.CENTER,
                     f:Typeface=inter,maxW:Float=332f,italic:Boolean=false){
        fill(col);p.typeface=f;p.textSize=size;p.textAlign=align;p.textSkewX=if(italic)-.16f else 0f
        val width=p.measureText(t)
        if(width>maxW)p.textSize*=maxW/width
        c.drawText(t,x,y-(p.ascent()+p.descent())*.5f,p)
        p.textSkewX=0f
    }
    private fun tag(t:String,x:Float,y:Float,size:Float=12f,col:Int=yellow){
        p.letterSpacing=.1f;text(t.uppercase(),x,y,size,col,f=heavy);p.letterSpacing=0f
    }
    private fun fade(y:Float,end:Float,a:Int,b:Int){
        fill(white);p.shader=LinearGradient(0f,y,0f,end,a,b,Shader.TileMode.CLAMP)
        c.drawRect(0f,y,360f,end,p);p.shader=null
    }
    private fun scrap(x:Float,y:Float,r:Float=9f){
        for(i in 0..2){
            path.rewind()
            for(j in 0..5){
                val a=j*PI/3;val q=r*(1f-i*.28f)
                path.lineToOrStart(j,x+sin(a).toFloat()*q,y+cos(a).toFloat()*q)
            }
            path.close();fill(if(i==1)0xffad620a.toInt() else yellow);c.drawPath(path,p)
        }
    }
    private fun Path.lineToOrStart(i:Int,x:Float,y:Float){if(i==0)moveTo(x,y) else lineTo(x,y)}
    private fun star(x:Float,y:Float,r:Float,on:Boolean){
        path.rewind()
        for(j in 0..9){
            val a=j*PI/5; val q=if(j%2==0)r else r*.49f
            path.lineToOrStart(j,x+sin(a).toFloat()*q,y-cos(a).toFloat()*q)
        }
        path.close();fill(if(on)yellow else 0xff42617a.toInt());c.drawPath(path,p)
    }
    private fun bank(){
        rect(18f,23f,87f,34f,dim,17f);scrap(36f,40f,10f)
        text(profile.coins.toString(),70f,40f,16f,maxW=44f)
    }
    private fun settings(){
        circle(323f,40f,19f,dim)
        for(i in -1..1){
            val y=40f+i*6;val x=if(i==0)327f else 319f
            line(314f,y,332f,y,white,1.7f);circle(x,y,2.6f,white)
        }
        hit(296f,14f,55f,53f){s.previous=s.screen;s.screen=Screen.OPTIONS}
    }
    private fun button(label:String,x:Float,y:Float,w:Float,d:Float,main:Boolean=false,go:()->Unit){
        val down=held==actions.size
        val top=y+if(down)3 else 0
        val color=if(main)navy else white
        rect(x,y+4,w,d,if(main)0xffbb5b06.toInt() else 0xff040d19.toInt(),13f)
        rect(x,top,w,d,if(main)0xffffa719.toInt() else 0xff294764.toInt(),13f)
        rect(x+1,top+1,w-2,d-4,if(main)yellow else panel,12f)
        if(main)rect(x+12,top+1,w-24,2f,0xffffed93.toInt(),1f)
        val size=if(main) min(d*.45f,26f) else 15f
        val arrow=main && w>200
        text(label,x+w/2-(if(arrow)7 else 0),top+d/2-1,size,color,f=heavy,maxW=w-32,italic=main)
        if(arrow)for(i in 0..1){
            val a=x+w-39+i*9;val b=top+d/2-1
            line(a-3,b-7,a+3,b+1,navy,3.4f);line(a+3,b-1,a-3,b+7,navy,3.4f)
        }
        hit(x,y,w,d+4,go)
    }
    private fun logo(y:Float){
        c.save();c.translate(181f,y);c.skew(-.18f,0f)
        p.typeface=heavy;p.textSize=64f;p.textAlign=Paint.Align.LEFT;p.letterSpacing=-.04f
        val l=p.measureText("DUST");val w=l+p.measureText("LINE")
        c.scale(314f/w,1.12f);c.translate(-w/2,0f)
        for(i in 6 downTo 0){
            fill(if(i==0) white else if(i==1) 0xff9ec7e6.toInt() else navy)
            if(i==6){p.style=Paint.Style.FILL_AND_STROKE;p.strokeWidth=3.7f}
            c.drawText("DUST",0f,i+19f,p)
            if(i<=1)p.color=if(i==0)yellow else 0xffdf7315.toInt()
            c.drawText("LINE",l,i+19f,p)
        }
        p.letterSpacing=0f;c.restore()
    }
    private fun base(){
        c.drawColor(navy)
        val a=min(594f,h*.765f)
        val w=a*art.width/art.height
        fill(white)
        val z=max(w,360f)
        c.drawBitmap(art,null,RectF(180-z/2,0f,180+z/2,z*art.height/art.width),p)
        fade(a*.66f,a,0x0008172c,navy)
        rect(0f,a-1,360f,h-a+2,navy)
        bank();settings();logo(min(121f,h*.157f))
        val i=s.selected;val b=h-157f
        val mid=min(b-69,(a*.78f+b)/2-8)
        val badge=fmt(R.string.level,i+1)+"  /  "+zones[i/PER_CHAPTER].uppercase()
        tag(badge,180f,mid-35,11f)
        text(names[i],180f,mid-4,29f,white,f=heavy,italic=true)
        text(task(Mission(i)),180f,mid+25,13f,light,f=font)
        if(b-mid>=69f)text(hazards[i/PER_CHAPTER],180f,mid+46,11.5f,mint,f=font)
        button(str(R.string.drive),22f,b,316f,66f,true){s.start()}
        button(str(R.string.missions_label),22f,b+82,151f,49f){chapter=s.selected/PER_CHAPTER;s.screen=Screen.MAP}
        button(str(R.string.garage),185f,b+82,153f,49f){s.previous=Screen.BASE;s.screen=Screen.GARAGE}
        if((0..2).any{profile.ranks[it]<MAX_RANK && profile.coins>=profile.cost(it)})circle(323f,b+94,4.5f,mint)
    }
    private fun header(title:String,sub:String){
        c.drawColor(navy);fade(0f,h*.55f,0xff174571.toInt(),navy)
        bank()
        text(str(R.string.back),305f,41f,14f)
        line(270f,41f,276f,35f,white,2f);line(270f,41f,276f,47f,white,2f)
        hit(251f,15f,103f,52f){s.back()}
        text(title,180f,93f,32f,f=heavy,italic=true)
        text(sub,180f,126f,12.5f,light,f=font)
    }
    private fun map(){
        c.drawColor(navy)
        if(chapter !in 0 until CHAPTERS)chapter=s.selected/PER_CHAPTER
        val i=chapter
        val image=if(i==0)desert else vistas
        val cell=if(i==0)1 else 3
        val w=image.width/cell;val d=image.height/cell
        val left=max(0,i-1)%3*w;val top=max(0,i-1)/3*d
        val hero=min(h*.317f,226f)
        fill(white)
        c.drawBitmap(image,Rect(left+3,top+3,left+w-3,top+d-3),RectF(0f,0f,360f,hero),p)
        fade(0f,95f,0xb008172c.toInt(),0x0008172c)
        fade(hero*.25f,hero,0x0008172c,navy)
        rect(18f,22f,134f,33f,dim,16f)
        text(resources.getString(R.string.overall,profile.stars.count { it>0 },LEVELS),85f,38f,13f)
        rect(264f,22f,77f,33f,dim,16f)
        text(str(R.string.back),302f,38f,14f)
        hit(248f,14f,104f,53f){s.back()}
        tag(resources.getString(R.string.chapter_count,i+1,CHAPTERS),180f,hero-69f,11f)
        text(zones[i],180f,hero-39,29f,white,f=heavy,italic=true)
        text(stories[i],180f,hero-8,13f,light,f=font)
        val step=min((h-hero-127)/4,107f)
        val first=i*PER_CHAPTER
        for(k in 0 until PER_CHAPTER){
            val index=first+k
            val x=16f+(k%2)*167f;val y=hero+16+(k/2)*step
            val unlocked=index<=profile.unlocked
            val selected=index==s.selected
            val bg=if(unlocked)0xff193c5c.toInt() else 0xff10243a.toInt()
            val border=if(selected)yellow else if(unlocked)0xff37758e.toInt() else 0xff1a3048.toInt()
            val height=step-7
            rect(x,y,161f,height,border,10f)
            rect(x+1.6f,y+1.6f,157.8f,height-3.2f,bg,9f)
            val col=if(unlocked)white else 0xff96b1c7.toInt()
            text((index+1).toString().padStart(2,'0'),x+12,y+height*.24f,13f,if(unlocked)yellow else light,Paint.Align.LEFT,heavy)
            if(unlocked){
                for(n in 0..2)star(x+109+n*16,y+height*.235f,7f,n<profile.stars[index])
                hit(x,y,161f,height){s.selected=index;s.save();s.leave()}
            }else{
                circle(x+140,y+height*.21f,4.5f,light);circle(x+140,y+height*.21f,2.8f,bg)
                rect(x+134,y+height*.21f,12f,8f,light,1f)
            }
            text(names[index],x+12,y+height*.53f,15f,col,Paint.Align.LEFT,inter,138f)
            text(orders[Mission(index).order.ordinal],x+12,y+height*.8f,11.5f,
                if(unlocked)mint else 0xff839fb7.toInt(),Paint.Align.LEFT,font,139f)
        }
        for(j in 0 until CHAPTERS)rect(88f+j*19,h-96,13f,4f,if(i==j)yellow else panel,2f)
        if(i==0)text(hazards[i],94f,h-50,12f,light,maxW=145f)
        if(i==CHAPTERS-1)text(hazards[i],264f,h-50,12f,light,maxW=145f)
        if(i>0)button(str(R.string.previous),16f,h-76,161f,48f){chapter--}
        if(i<CHAPTERS-1)button(str(R.string.next),183f,h-76,161f,48f){chapter++}
    }
    private fun garage(){
        header(str(R.string.garage),str(R.string.upgrades))
        val step=min(148f,(h-241)/3)
        for(i in 0..2){
            val y=158f+step*i
            rect(19f,y,322f,step-12,panel,15f)
            text(parts[i],35f,y+step*.23f,20f,white,Paint.Align.LEFT,heavy)
            text(benefits[i],35f,y+step*.47f,13f,light,Paint.Align.LEFT,font)
            for(j in 0 until MAX_RANK)rect(36f+j*32,y+step*.68f,28f,7f,if(j<profile.ranks[i])mint else 0xff34516c.toInt(),2f)
            val maxed=profile.ranks[i]==MAX_RANK
            val ok=!maxed && profile.coins>=profile.cost(i)
            val cy=y+step*.45f
            rect(218f,cy-24,105f,48f,if(ok)yellow else navy,10f)
            if(!maxed)scrap(241f,cy,10f)
            text(if(maxed)str(R.string.max_rank) else profile.cost(i).toString(),if(maxed)270f else 284f,cy,18f,if(ok)navy else light)
            if(ok)hit(217f,cy-25,107f,50f){profile.buy(i);s.save();s.cue(Cue.UPGRADE)}
        }
        button(str(R.string.back),22f,h-82,316f,55f,true){s.back()}
    }
    private fun options(){
        header(str(R.string.settings),str(R.string.controls))
        for(i in 0..1){
            val y=165f+i*79
            val on=if(i==0)s.sound else s.motion
            rect(20f,y,320f,67f,panel,13f)
            text(str(if(i==0)R.string.sound else R.string.motion),36f,y+33,17f,white,Paint.Align.LEFT)
            rect(247f,y+13,77f,41f,if(on)mint else navy,22f)
            text(str(if(on)R.string.on else R.string.off),285f,y+33,15f,if(on)navy else light)
            hit(20f,y,320f,67f){if(i==0)s.sound=!s.sound else s.motion=!s.motion;s.save()}
        }
        tag(str(R.string.guide),180f,357f)
        listOf(R.string.loot,R.string.health,R.string.hazard,R.string.stars,R.string.help_combo).forEachIndexed { i,id->
            text(str(id),180f,391f+i*29,13f,light,f=font)
        }
        button(str(R.string.back),22f,h-83,316f,54f,true){s.back()}
    }
    private fun hud(r:Run){
        fade(0f,144f,0xad071325.toInt(),0x00071325)
        rect(13f,23f,111f,49f,dim,12f)
        text(str(R.string.hull),24f,39f,10.5f,light,Paint.Align.LEFT)
        text("${r.hull}/${r.maxHull}",113f,39f,12f,white,Paint.Align.RIGHT)
        val step=91f/r.maxHull
        for(i in 0 until r.maxHull)rect(24+i*step,52f,step-2,9f,if(i>=r.hull)panel else if(r.hull<3)0xffff633c.toInt() else mint,1.3f)
        rect(133f,23f,154f,49f,dim,12f)
        scrap(149f,39f,7f);text(r.earned.toString(),160f,39f,12f,white,Paint.Align.LEFT)
        val boss=r.boss
        val label=when {
            boss!=null && r.mission.elite->str(if(r.phase==1)R.string.phase_one else R.string.phase_two)
            boss!=null->str(R.string.boss)
            r.quota->"${str(R.string.goal)}  ${r.count}/${r.goal}"
            else->fmt(R.string.level,r.level+1)
        }
        text(label,276f,39f,11f,yellow,Paint.Align.RIGHT)
        rect(144f,53f,132f,7f,panel,3f)
        rect(144f,53f,132f*(if(boss==null)r.progress else (boss.hp/boss.life).coerceIn(0f,1f)),7f,if(boss!=null)0xffff4d37.toInt() else yellow,3f)
        val timer=fmt(R.string.seconds,r.seconds)
        rect(13f,79f,85f,27f,dim,13f)
        text(timer,55f,92f,12f,if(r.seconds<=8)yellow else white)
        if(r.chain>=2 || r.overdrive>0){
            val active=r.overdrive>0
            rect(229f,79f,117f,27f,dim,13f)
            text(if(active)str(R.string.overdrive) else fmt(R.string.chain,r.chain),287f,91f,12f,if(active)yellow else mint)
            val frac=if(active)r.overdrive/3.8f else r.chainTime/3.55f
            rect(247f,101f,80f*frac.coerceIn(0f,1f),2f,if(active)yellow else mint)
        }
        circle(323f,47f,23f,dim)
        for(i in 0..1)rect(315f+11*i,38f,5f,18f,white,1f)
        if(!r.done)hit(294f,16f,62f,65f){s.pause()}
        if(r.immunity>.57f && s.motion)fade(h-190,h,0x00ff3015,0x96ff3015.toInt())
        if(r.warning>0 && !r.done){
            rect(87f,114f,186f,33f,0xffa32323.toInt(),10f)
            text(str(R.string.dodge),180f,130f,14f,white,f=heavy)
        } else if(r.phaseNotice>0 || r.breachNotice>0 && r.mission.defense){
            val notice=if(r.phaseNotice<=0)R.string.lost else if(r.phase==2)R.string.second else R.string.boss_in
            rect(69f,114f,222f,34f,dim,16f);text(str(notice),180f,131f,14f,yellow)
        } else if(r.notifyTime>0){
            val note=when{
                r.bonus->str(R.string.bonus)
                r.notice==UnitType.GUN->fmt(R.string.upgrade_gun,r.guns)
                r.notice==UnitType.ROCKET->fmt(R.string.upgrade_rocket,r.rockets)
                else->str(R.string.repair)
            }
            rect(103f,112f,154f,32f,dim,16f);text(note,180f,128f,14f,mint)
        }
        if(r.elapsed<5.5f && !r.done){
            rect(43f,h-81,274f,58f,dim,16f)
            text(if(r.level==0)str(R.string.hint) else names[r.level],180f,h-62,15f)
            text(if(r.level==0)str(R.string.crate_hint) else task(r.mission),180f,h-41,12f,yellow,maxW=258f)
        } else if(!r.done){
            val briefing=when{
                boss!=null->if(r.mission.elite)str(R.string.goal_boss) else str(R.string.boss)
                r.mission.defense->resources.getString(R.string.defense,r.lost,r.mission.limit)
                r.quota && r.count>=r.goal->str(if(r.mission.commander) R.string.go_boss else R.string.secured)
                else->task(r.mission)
            }
            rect(30f,h-77,300f,61f,dim,15f)
            text(briefing,180f,h-59,12.5f,yellow,maxW=282f)
            text(fmt(R.string.upgrade_gun,r.guns),128f,h-33,13f,mint)
            text(fmt(R.string.upgrade_rocket,r.rockets),231f,h-33,13f,white)
        }
    }
    private fun pause(){
        c.drawColor(dim)
        val y=h*.5f
        tag(fmt(R.string.level,s.selected+1),180f,y-172)
        text(str(R.string.paused),180f,y-133,40f,f=heavy,italic=true)
        text(hazards[s.selected/PER_CHAPTER],180f,y-91,13f,light)
        button(str(R.string.resume),35f,y-66,290f,62f,true){s.screen=Screen.PLAY}
        button(str(R.string.settings),35f,y+14,290f,52f){s.previous=Screen.PAUSE;s.screen=Screen.OPTIONS}
        button(str(R.string.exit_run),35f,y+83,290f,52f){s.leave()}
        text(str(R.string.saved),180f,y+162,12f,light)
    }
    private fun results(r:Run){
        c.drawColor(0xe908172c.toInt())
        val y=h*.5f
        tag(fmt(R.string.level,r.level+1)+"   /   "+names[r.level],180f,y-239)
        val last=r.level==LEVELS-1
        val title=when{ r.won && last->R.string.complete;r.won->R.string.victory;r.failure==Failure.BREACH->R.string.breach;r.failure==Failure.TIMEOUT->R.string.timeout;r.hull<=0->R.string.failure;else->R.string.missed }
        text(str(title),180f,y-192,37f,f=heavy,italic=true)
        for(i in 0..2)star(116f+i*64,y-125,if(i==1)32f else 24f,
            r.won && (i==0 || i==1 && r.hull*2>=r.maxHull || i==2 && r.crates>=3))
        text(if(r.won)str(R.string.stars) else task(r.mission),180f,y-71,13f,light)
        text(fmt(R.string.report,r.bestChain),180f,y+79,12f,mint)
        rect(28f,y-40,304f,105f,panel,15f)
        val row=if(r.quota)str(R.string.goal) else str(R.string.kills)
        text(row,48f,y-12,15f,light,Paint.Align.LEFT)
        text(if(r.quota)"${r.count} / ${r.goal}" else r.kills.toString(),311f,y-12,19f,white,Paint.Align.RIGHT)
        line(48f,y+12,312f,y+12,0xff2b4561.toInt(),1f)
        text(str(R.string.scrap),48f,y+38,15f,light,Paint.Align.LEFT)
        text("+${s.payout}",311f,y+38,20f,yellow,Paint.Align.RIGHT)
        val next=r.won && !last
        button(str(if(next)R.string.next_mission else if(r.won)R.string.missions_label else R.string.retry),25f,y+94,310f,60f,true){
            if(r.won && last){ s.leave();chapter=r.region;s.screen=Screen.MAP } else s.start(if(next)r.level+1 else r.level)
        }
        button(str(R.string.home),25f,y+174,148f,49f){s.leave()}
        button(str(R.string.garage),187f,y+174,148f,49f){s.previous=Screen.RESULT;s.screen=Screen.GARAGE}
    }
}

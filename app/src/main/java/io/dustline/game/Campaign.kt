package io.dustline.game

import kotlin.math.*
import kotlin.random.Random

enum class UnitType(val hp: Int, val radius: Float) {
    BUGGY(8,.87f), TANK(17,1f), DRONE(3,.68f), FUEL(11,1f), MINE(4,.56f),
    SOLDIER(3,.53f), APC(13,1.04f), INTEL(1,.86f),
    GUN(3,.84f), ROCKET(3,.84f), REPAIR(3,.84f), BOSS(80,1.95f);
    val crate get() = this in GUN..REPAIR
}
enum class Cue { FIRE, BLAST, UPGRADE, HIT, WIN, LOSE, TAP, MISSILE }
class Profile {
    var coins = 0
    val stars = IntArray(LEVELS)
    val ranks = IntArray(3)
    val unlocked get() = stars.indexOfFirst { it == 0 }.let { if (it<0) LEVELS-1 else it }
    fun cost(i:Int) = 85 + ranks[i]*35 + ranks[i]*ranks[i]*18
    fun buy(i:Int):Boolean {
        if (ranks[i]>=MAX_RANK || coins<cost(i)) return false
        coins -= cost(i)
        ranks[i]++
        return true
    }
    fun bank(r:Run):Boolean {
        if (!r.done || r.banked) return false
        coins += r.earned + 20 * (r.rating - stars[r.level]).coerceAtLeast(0)
        stars[r.level] = max(stars[r.level],r.rating)
        r.banked = true
        return true
    }
}
class Target(val type:UnitType,var x:Float,var z:Float,val life:Float,val seed:Float) {
    val origin=x
    var hp=life
    var flash=0f
    var shot=1.1f+seed*.7f
    var age=0f
}
class Round(var x:Float,var z:Float,var vx:Float,val vz:Float,val damage:Float,val guided:Boolean=false)
class Spark(var x:Float,var y:Float,var z:Float,var vx:Float,var vy:Float,var vz:Float,
            var time:Float,val size:Float,val color:Int)
class Blast(val x:Float,var z:Float,val size:Float,val seed:Float,var age:Float=0f)
class Run(val level:Int, profile:Profile, val cue:(Cue)->Unit = {}) {
    val mission=Mission(level)
    val region=mission.region
    val goal=mission.goal
    val quota=goal>0
    val rows=mission.rows
    val maxHull=6+profile.ranks[0]
    val damage=1f+profile.ranks[1]*.104f
    val interval=.133f-profile.ranks[2]*.0047f
    val blasts=ArrayList<Blast>()
    var chain=0
    var bestChain=0
    var chainTime=0f
    var overdrive=0f
    var lost=0
    var failure:Failure?=null
    var bossTime=mission.bossLimit
    var phase=1
    var phaseNotice=0f
    var breachNotice=0f
    private var support=4.8f
    private var barrage=9.9f
    private var followUp=0f
    private var bossesDefeated=0
    private val armorScale=mission.strength
    var hull=maxHull
    var x=0f
    var steer=0f
    var lean=0f
    var elapsed=0f
    var distance=0f
    var kills=0
    var earned=0
    var count=0
    var crates=0
    var guns=1
    var rockets=0
    var immunity=0f
    var shake=0f
    var fire=0f
    var bonus=false
    var notice:UnitType?=null
    var notifyTime=0f
    var boss:Target?=null
    var warning=0f
    var strikeX=0f
    private var strikeCooldown=1.25f
    var done=false
    var won=false
    var banked=false
    var row=0
    var finish=0f
    val rating get()= if(!won) 0 else 1+(if(hull*2>=maxHull)1 else 0)+(if(crates>=3)1 else 0)
    val routeLeft get() = (1-distance/mission.roadLength).coerceIn(0f,1f)
    val seconds get() = ceil(if(boss!=null)bossTime else routeLeft*mission.roadLength/speed).toInt().coerceAtLeast(0)
    val progress get()=if(quota) min(1f,count.toFloat()/goal) else 1-routeLeft
    val targets=ArrayList<Target>()
    val bullets=ArrayList<Round>()
    val sparks=ArrayList<Spark>()
    private val random=Random(910+level*73)
    private val fx=Random(35)
    private var rocketTime=0f
    private var next=0f
    private var volley=0
    private var side=1
    val speed=mission.speed
    init { spawn(UnitType.GUN,if(level==0)0f else if(level%2==0)-2.92f else 2.92f,24f); wave() }

    private fun spawn(t:UnitType,x:Float,z:Float=55f):Target {
        val hp=when(t){
            UnitType.BOSS -> (when(mission.order){
                Order.BREAK->145f
                Order.COMMAND->if(phase==1)215f else 285f
                else->235f
            })*armorScale
            UnitType.INTEL->1f
            else->t.hp*if(t.crate || t==UnitType.MINE)1f else armorScale
        }
        return Target(t,x,z,hp,random.nextFloat()).also { targets.add(it) }
    }

    private fun squad(lane:Float){
        for(i in -1..1)spawn(UnitType.SOLDIER,lane+i*.75f,55f+abs(i)*1.55f)
    }

    // Each group of three rows contains exactly one guaranteed target opportunity.
    private fun wave(){
        val i=row++
        next+=mission.spacing
        val slots=mutableListOf(-2.96f,0f,2.96f)
        slots.shuffle(random)
        if(i==0 && level==0)slots.sortBy { abs(it) }
        val (a,b,c)=slots
        val objective=mission.objective
        val objectiveRow=i%3==2 && objective!=null
        val supply=i%6==1 || (i%6==4 && i<13)
        val heavy=region>=3 || mission.elite
        if(objectiveRow){
            when(objective){
                UnitType.DRONE->for(j in -1..1) spawn(UnitType.DRONE,j*2.84f,55f+abs(j)*3)
                else->{
                    val lane=if(objective==UnitType.INTEL || objective==UnitType.FUEL) {
                        if((i/3+region)%2==0)-3.04f else 3.04f
                    } else a
                    spawn(objective!!,lane)
                    val flank=if(abs(lane-a)<.4f)b else a
                    if(i%2==0)squad(flank) else spawn(if(heavy)UnitType.TANK else UnitType.BUGGY,flank)
                    if(region>=5)spawn(UnitType.MINE,slots.first{abs(it-lane)>.4f && it!=flank})
                }
            }
        } else if(supply){
            spawn(when {
                i==1->UnitType.ROCKET
                i%18==13->UnitType.REPAIR
                else->UnitType.GUN
            },if(side>0)-2.98f else 2.98f)
            if(i==1 || i%12==7)spawn(if(i==1)UnitType.GUN else UnitType.ROCKET,side*2.98f)
            else spawn(UnitType.BUGGY,side*2.98f)
            if(heavy)spawn(UnitType.MINE,0f)
        } else {
            val choice=(random.nextInt(6)+i+region)%6
            when(choice){
                0->{ squad(a);spawn(UnitType.BUGGY,b);if(heavy)squad(c) }
                1->{ spawn(UnitType.MINE,a);spawn(UnitType.MINE,b);spawn(UnitType.BUGGY,c) }
                2->{ spawn(UnitType.TANK,a);squad(b) }
                3->{ spawn(UnitType.BUGGY,a);spawn(UnitType.DRONE,b);spawn(UnitType.DRONE,c,59f) }
                4->{ spawn(UnitType.TANK,a);spawn(UnitType.BUGGY,b);if(heavy)spawn(UnitType.MINE,c) }
                else->{ spawn(UnitType.BUGGY,a);spawn(UnitType.BUGGY,b);if(level>1)squad(c) }
            }
            if(region>=2 && i%5==0)spawn(UnitType.DRONE,c,65f)
            if(region==3 && i%4==0)squad(c*.68f)
            if((region==5 || region==8) && i%5==1)spawn(UnitType.TANK,b,66f)
            if(region==6 && i%4==0)spawn(UnitType.MINE,-a,64f)
        }
        side= -side
    }
    private fun markStrike(){
        strikeX=x
        warning=1.39f-region*.051f
    }
    private fun updateThreats(dt:Float){
        if(boss==null && mission.warnings && row<rows){
            barrage-=dt
            if(barrage<=0){
                markStrike();barrage=mission.attacksEvery
                if(region==4 || region==9)followUp=1.94f
            }
        }
        if(followUp>0){
            followUp-=dt
            if(followUp<=0)markStrike()
        }
        if(warning>0){
            warning-=dt
            if(warning<=0){
                explode(strikeX,.28f,.91f)
                if(abs(strikeX-x)<1.4f)hit(if(region<2)2 else 3,true) else cue(Cue.BLAST)
            }
        }
        if(boss!=null){
            bossTime-=dt
            if(bossTime<=0){fail(Failure.TIMEOUT);return}
            if(mission.reinforcements){
                support-=dt
                if(support<=0){
                    support=5.7f-.21f*region
                    side= -side
                    spawn(UnitType.DRONE,side*3.05f,21f)
                    if(phase==2)spawn(UnitType.MINE,-side*2.93f,24f)
                }
            }
        }
    }
    private fun fail(reason:Failure){failure=reason;end(false)}
    private fun startBoss(){
        phaseNotice=2.1f
        boss=spawn(UnitType.BOSS,0f,49f)
        strikeCooldown=1.68f
        volley=0
    }

    fun tick(dt:Float){
        if(done) return
        elapsed+=dt
        phaseNotice-=dt; breachNotice-=dt
        overdrive=max(0f,overdrive-dt)
        chainTime-=dt
        if(chainTime<=0)chain=0
        val travel=dt*speed
        distance+=travel
        val limit=if(region==1) 15f else 21f
        val dx=(steer.coerceIn(-3.7f,3.7f)-x).coerceIn(-dt*limit,dt*limit)
        x+=dx
        lean+=(dx/dt*.009f-lean)*min(dt*10,1f)
        immunity=max(0f,immunity-dt); shake=max(0f,shake-dt); notifyTime-=dt
        next-=travel
        if(next<=0 && row<rows) wave()
        if(distance>=mission.roadLength && boss==null){
            if(count<goal){fail(if(mission.defense) Failure.BREACH else Failure.QUOTA);return}
            if(!mission.commander){end(true);return}
            startBoss()
        }
        updateThreats(dt)
        if(done)return
        fire-=dt; rocketTime-=dt
        if(fire<=0) {
            fire+=if(overdrive>0) interval*.68f else interval
            for(i in 0 until guns) {
                val spread=i-(guns-1)*.5f
                bullets.add(Round(x+spread*.47f,1.6f,spread*.87f,58f,damage))
            }
            cue(Cue.FIRE)
        }
        if(rockets>0 && rocketTime<=0 && targets.any { it.z in 3f..26f && !it.type.crate && it.type!=UnitType.INTEL }) {
            rocketTime=1.54f-.18f*rockets
            bullets.add(Round(x+side*.85f,1f,0f,37f,damage*(2+rockets),true))
            cue(Cue.MISSILE)
        }
        for(i in targets.indices.reversed()){
            val e=targets[i]
            e.age+=dt; e.shot-=dt; e.flash-=dt
            e.z-=travel
            when(e.type){
                UnitType.SOLDIER -> {
                    e.x=e.origin+sin(e.age*2.1f)*.22f
                    if(e.z<31 && e.z>17 && e.shot<=0 && e.seed<.27f+.025f*region){
                        enemyFire(e,(e.seed-.15f)*3);e.shot=6f
                    }
                }
                UnitType.BUGGY -> if(region>=1)e.x=e.origin+sin(e.age*2.33f+e.seed*6f)*.65f
                UnitType.DRONE -> {
                    e.x=e.origin+sin(e.age*2.6f)*.55f
                    if((region==2 || region==7 || region==9) && e.z in 18f..30f && e.shot<=0 && e.seed<.61f){
                        enemyFire(e,0f);e.shot=6f
                    }
                }
                UnitType.BOSS -> {
                    e.z=max(12f,e.z)
                    val cycle=e.age*(1.21f+.065f*region+.16f*(phase-1))
                    e.x=when(region%3){
                        1->sin(cycle*.75f)*2.77f
                        2->(sin(cycle)+.4f*sin(cycle*2.3f)).coerceIn(-1f,1f)*2.65f
                        else->sin(cycle).coerceIn(-.78f,.78f)*3.51f
                    }
                    if(e.z<21){
                        strikeCooldown-=dt
                        if(strikeCooldown<=0){
                            markStrike()
                            strikeCooldown=(if(mission.elite)3.48f else 4.29f)-region*.12f
                        }
                    }
                    if(e.z<24 && e.shot<=0) {
                        val n=if((mission.elite || region>=2 || mission.order==Order.HUNT) && volley++%2==1)1 else 0
                        for(j in -n..n) enemyFire(e,j*2.05f)
                        e.shot=1.36f-region*.063f-.14f*(phase-1)
                    }
                }
                UnitType.TANK,UnitType.APC -> if(e.z<38 && e.shot<=0 && e.z>16) {
                    enemyFire(e,0f); e.shot=if(region>=5).85f else 5f
                }
                else -> {}
            }
            if(e.type==UnitType.BUGGY && level>0 && e.z in 17f..31f && e.shot<=0 && e.seed<.48f+region*.043f) {
                enemyFire(e,0f); e.shot=5f
            }
            if(e.z<1.35f && e.z> -1f && abs(e.x-x)<e.type.radius+.58f) {
                if(e.type.crate || e.type==UnitType.INTEL)destroy(e)
                else {hit();miss(e)}
                targets.removeAt(i)
            } else if((e.z< -1.2f && (e.type==UnitType.APC || e.type==UnitType.INTEL)) || e.z< -5f) {
                miss(e);targets.removeAt(i)
            }
        }
        for(i in bullets.indices.reversed()){
            val b=bullets[i]
            if(b.guided) {
                val mark=targets.filter { it.z>b.z-.8f && it.z<27f && !it.type.crate && it.type!=UnitType.INTEL }.minByOrNull { it.z+abs(it.x-b.x)*2f }
                if(mark!=null) b.vx=((mark.x-b.x)*b.vz/max(1f,mark.z-b.z)).coerceIn(-23f,23f)
            }
            b.z+=b.vz*dt; b.x+=b.vx*dt
            var spent=b.z>26 || b.z< -4
            if(b.vz<0) {
                if(abs(b.z)<1.05f && abs(b.x-x)<.91f) { hit(b.damage.toInt()); spent=true }
            } else if(!spent) {
                val e=targets.firstOrNull { it.type!=UnitType.INTEL && abs(it.z-b.z)<1.55f && abs(it.x-b.x)<it.type.radius+.13f }
                if(e!=null) {
                    e.hp-=b.damage; e.flash=.075f; spent=true
                    burst(b.x,b.z,3,0xffda56)
                    if(e.hp<=0) { targets.remove(e); destroy(e) }
                }
            }
            if(spent) bullets.removeAt(i)
        }
        if(hull<=0) fail(Failure.ARMOR)
        else if(mission.defense && lost>mission.limit)fail(Failure.BREACH)
        else if((mission.objective==UnitType.INTEL || mission.objective==UnitType.FUEL) && lost>mission.limit)fail(Failure.QUOTA)
        else if(bossesDefeated>0 && (!mission.elite || bossesDefeated==2))end(true)
        particles(dt)
    }
    private fun miss(t:Target){
        if(mission.primary(t.type)){lost++;breachNotice=1.25f}
    }
    private fun explode(x:Float,z:Float,size:Float){
        if(blasts.size>=10)blasts.removeAt(0)
        blasts.add(Blast(x,z,size,fx.nextFloat()*6))
        burst(x,z,if(size>1.5f)52 else 17,0xff8327)
    }
    fun particles(dt:Float) {
        for(i in blasts.indices.reversed()){
            val blast=blasts[i]
            blast.age+=dt
            if(!done)blast.z-=speed*dt*.57f
            if(blast.age>1.36f || blast.z< -4f)blasts.removeAt(i)
        }
        for(i in sparks.indices.reversed()){
            val p=sparks[i]
            p.time-=dt; p.x+=p.vx*dt; p.y+=p.vy*dt; p.z+=p.vz*dt; p.vy-=13*dt
            if(p.time<=0 || p.y<0) sparks.removeAt(i)
        }
    }
    private fun enemyFire(e:Target,offset:Float){
        val velocity=mission.shellSpeed
        val heavy=e.type==UnitType.TANK || e.type==UnitType.BOSS || e.type==UnitType.APC
        val power=if(heavy && level>=3)2f else 1f
        bullets.add(Round(e.x,e.z,(x+offset-e.x)*velocity/e.z,-velocity,power))
        if(region>=3 && heavy && e.type!=UnitType.BOSS){
            val side=if(x<0)1 else -1
            bullets.add(Round(e.x,e.z,(x+side*2.7f-e.x)*velocity/e.z,-velocity,1f))
        }
    }
    private fun hit(amount:Int=1,direct:Boolean=false) {
        if(immunity>0 && !direct)return
        hull=max(0,hull-amount)
        if(direct && guns>2)guns--
        immunity=.89f-region*.027f; shake=.26f;chain=0;overdrive=0f
        cue(Cue.HIT); burst(x,0f,18,0xff5625)
    }
    private fun destroy(e:Target){
        val t=e.type
        if(t==UnitType.INTEL){
            count=min(goal,count+1);earned+=6;cue(Cue.UPGRADE);burst(e.x,e.z,12,0xffd828)
        }else if(t.crate){
            notice=t; notifyTime=1.28f; crates++; earned+=4
            bonus=when(t){UnitType.GUN->guns==4;UnitType.ROCKET->rockets==3;else->hull==maxHull}
            when(t){
                UnitType.GUN -> if(guns<4) guns++ else earned+=12
                UnitType.ROCKET -> if(rockets<3) rockets++ else earned+=12
                else -> if(hull==maxHull) earned+=12 else hull=min(maxHull,hull+2)
            }
            cue(Cue.UPGRADE); burst(e.x,e.z,17,0x36f8dc)
        } else {
            kills++
            chain++;bestChain=max(bestChain,chain);chainTime=3.55f
            if(chain%8==0){overdrive=3.8f;cue(Cue.UPGRADE)}
            earned+=when(t){UnitType.BOSS->60;UnitType.SOLDIER->2;UnitType.TANK,UnitType.APC,UnitType.FUEL->7;else->3}
            if(mission.primary(t))count=min(goal,count+1)
            if(t==UnitType.BOSS){
                bossesDefeated++
                if(mission.elite && phase==1){phase=2;warning=0f;startBoss()}
            }
            shake=max(shake,if(t==UnitType.BOSS).36f else .061f)
            if(t==UnitType.SOLDIER)burst(e.x,e.z,5,0xb48455)
            else explode(e.x,e.z,when(t){UnitType.BOSS->2.3f; UnitType.TANK,UnitType.FUEL->1.32f;UnitType.DRONE,UnitType.MINE->.63f;else->.95f})
            cue(Cue.BLAST)
        }
    }
    private fun burst(x:Float,z:Float,n:Int,color:Int){
        repeat(min(n,180-sparks.size).coerceAtLeast(0)){
            val k=if(n>10)1f else .32f
            sparks.add(Spark(x,1f,z,(fx.nextFloat()-.5f)*13*k,fx.nextFloat()*9*k,
                (fx.nextFloat()-.65f)*14*k,(.28f+fx.nextFloat()*.47f)*k,(.17f+fx.nextFloat()*.59f)*k,
                when(it%5){0->0xffeb87;1->0x393549;else->color}))
        }
    }
    private fun end(win:Boolean){
        done=true; won=win
        if(win) earned+=35+region*7 else if(hull<=0)explode(x,0f,1.7f)
        cue(if(win) Cue.WIN else Cue.LOSE)
    }
}

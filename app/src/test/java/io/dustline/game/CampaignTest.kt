package io.dustline.game

import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*

class CampaignTest {
    // This driver has the same control as the player. Read the road, aim, and evade late.
    private fun play(i:Int,p:Profile,auto:Boolean=true,reaction:Int=9,dodge:Boolean=true):Run {
        val r=Run(i,p)
        repeat(60*200){frame->
            if(r.done) return r
            if(auto && frame%reaction==0){
                val mark=r.targets.filter{it.z in 1.3f..36f}.minByOrNull {
                    it.z+abs(it.x-r.x)*1.4f-when{
                        it.type==UnitType.INTEL && it.z<10->100
                        it.type==UnitType.GUN && r.guns<3->19
                        r.mission.primary(it.type)->14
                        it.type==UnitType.REPAIR && r.hull<r.maxHull->13
                        it.type==UnitType.ROCKET && r.rockets<1->12
                        it.type==UnitType.BOSS->7
                        it.type==UnitType.MINE-> -5
                        else->0
                    }
                }
                val aim=mark?.x ?: r.x
                // Evaluate the nearest safe destination for the current volley.
                r.steer=if(!dodge)aim else (-9..9).minBy { n->
                    val x=n*.4f
                    var cost=abs(x-aim)*1.3f+abs(x-r.x)*.18f
                    if(r.warning in .001f.. .42f && abs(x-r.strikeX)<1.55f)cost+=60
                    for(b in r.bullets)if(b.vz<0 && b.z in -1f..6.7f && abs(x-(b.x-b.vx*b.z/b.vz))<1.12f)cost+=28
                    for(t in r.targets)if(!t.type.crate && t.type!=UnitType.INTEL && t.z in -.6f..4.3f && abs(t.x-x)<t.type.radius+.65f)cost+=22
                    cost
                }*.4f
            }
            r.tick(1/60f)
            assertTrue(abs(r.x)<=3.71f && r.hull in 0..r.maxHull)
            assertTrue(r.guns in 1..4 && r.rockets in 0..3 && r.sparks.size<=180 && r.blasts.size<=10)
        }
        error("Mission ${i+1} did not finish")
    }
    @Test fun completeCampaign(){
        val p=Profile()
        val failed=mutableListOf<Int>()
        var passive=0
        var basicEarly=0
        var basicLate=0
        for(i in 0 until LEVELS){
            val idle=play(i,p,false)
            if(idle.won)passive++
            val basic=play(i,p,true,24,false)
            if(basic.won && i<16)basicEarly++
            if(basic.won && i>=64)basicLate++
            var r=play(i,p)
            for(reaction in listOf(7,6,5,4))if(!r.won)r=play(i,p,true,reaction)
            println("M${i+1} ${r.mission.order} ${r.elapsed.toInt()}s hull ${r.hull}/${r.maxHull} target ${r.count}/${r.goal} failure ${r.failure} basic ${basic.won} idle ${idle.won}")
            if(!r.won)failed.add(i+1)
            assertTrue(p.bank(r))
            val before=p.coins
            assertFalse(p.bank(r)); assertEquals(before,p.coins)
            while(p.buy(p.ranks.indices.minBy { p.ranks[it] })){}
        }
        println("Idle $passive, basic early $basicEarly, late $basicLate")
        assertTrue("Uncleared missions $failed",failed.isEmpty())
        assertEquals(79,p.unlocked)
        assertTrue("Too many idle clears $passive",passive<=1)
        assertTrue("Difficulty should rise",basicEarly>basicLate)
    }
    @Test fun objectivesAndRoutes(){
        for(i in 0 until CHAPTERS){
            val route=(0 until PER_CHAPTER).map { Mission(i*PER_CHAPTER+it) }
            assertEquals(Order.values().toSet(),route.map{it.order}.toSet())
            assertTrue(route.last().elite)
            for(m in route){
                assertTrue(m.goal>=0)
                if(m.objective!=null)assertTrue(m.goal in 1..m.opportunities*(if(m.order==Order.AIR)3 else 1))
            }
        }
    }
    @Test fun garageRejectsOverspendingAndRespectsCap(){
        val p=Profile()
        assertFalse(p.buy(0))
        repeat(MAX_RANK){p.coins=p.cost(0);assertTrue(p.buy(0));assertEquals(0,p.coins)}
        p.coins=3000;assertFalse(p.buy(0));assertEquals(3000,p.coins)
        assertEquals(6+MAX_RANK,Run(0,p).maxHull)
    }
    @Test fun noRepeatBonus(){
        val p=Profile()
        assertFalse(p.bank(Run(0,p)))
        val r=play(0,p);p.bank(r)
        assertEquals(r.earned+20*r.rating,p.coins)
        val before=p.coins
        val replay=play(0,p); p.bank(replay)
        assertEquals(before+replay.earned,p.coins)
        val fail=play(1,p,false)
        assertFalse(fail.won);p.bank(fail)
        assertEquals(1,p.unlocked)
    }
    @Test fun losingDoesNotEraseStars(){
        val p=Profile();p.stars[0]=3
        val r=Run(0,p);r.hull=0;r.tick(1/60f)
        assertTrue(r.done);assertFalse(r.won)
        p.bank(r); assertEquals(3,p.stars[0])
    }
}

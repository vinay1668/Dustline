package io.dustline.game

import org.junit.Assert.*
import org.junit.Test

class ObjectiveTest {
    private val dt=1f/60
    @Test fun intelRequiresPhysicalContact(){
        val r=Run(5,Profile())
        r.targets.clear()
        val case=Target(UnitType.INTEL,0f,3f,1f,0f)
        r.targets.add(case)
        r.bullets.add(Round(0f,2f,0f,58f,100f,true))
        r.tick(dt)
        assertEquals(0,r.count)
        assertTrue(r.targets.contains(case))
        repeat(10){r.tick(dt)}
        assertEquals(1,r.count)
        assertFalse(r.targets.contains(case))
    }
    @Test fun baseFailsAtFirstExcessBreach(){
        val r=Run(4,Profile())
        r.targets.clear()
        repeat(r.mission.limit+1) { i->
            r.targets.add(Target(UnitType.APC,3f,-1.3f,100f,0f))
            r.tick(dt)
            assertEquals(i==r.mission.limit,r.done)
        }
        assertEquals(Failure.BREACH,r.failure)
        assertEquals(r.maxHull,r.hull)
        assertEquals(0,r.rating)
    }
    @Test fun commandMustClearBothBossesWithinOneClock(){
        val r=Run(7,Profile())
        r.targets.clear()
        r.distance=r.mission.roadLength
        r.count=r.goal
        r.tick(dt)
        val first=r.boss!!
        first.z=12f
        r.bullets.add(Round(0f,11f,0f,58f,9999f))
        r.tick(dt)
        assertFalse(r.done)
        assertEquals(2,r.phase)
        assertNotSame(first,r.boss)
        r.bossTime=.001f
        r.tick(dt)
        assertTrue(r.done)
        assertFalse(r.won)
        assertEquals(Failure.TIMEOUT,r.failure)
    }
    @Test fun streakIsEarnedAndDamageCancelsIt(){
        val r=Run(0,Profile())
        r.targets.clear()
        repeat(8){
            r.targets.add(Target(UnitType.DRONE,0f,11.7f,1f,0f))
            r.bullets.add(Round(0f,11f,0f,58f,10f))
            r.tick(dt)
        }
        assertTrue(r.overdrive>0)
        r.bullets.add(Round(0f,.5f,0f,-14f,1f))
        r.tick(dt)
        assertEquals(0f,r.overdrive,0f)
        assertEquals(0,r.chain)
        assertEquals(8,r.bestChain)
    }
    @Test fun previousCampaignKeepsUnlockedBoundary(){
        val profile=Profile()
        for(i in 0 until 12)profile.stars[i]=1+(i%3)
        assertEquals(12,profile.unlocked)
        assertEquals(24,profile.stars.sum())
        val replay=Run(2,profile)
        replay.done=true;replay.won=true
        profile.bank(replay)
        assertEquals(3,profile.stars[2])
        assertEquals(12,profile.unlocked)
        assertEquals(0,profile.coins)
    }
}

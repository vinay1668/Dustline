package io.dustline.game

import kotlin.math.*

const val CHAPTERS = 10
const val PER_CHAPTER = 8
const val LEVELS = CHAPTERS * PER_CHAPTER
const val MAX_RANK = 10

enum class Order { BREAK, FUEL, AIR, HUNT, DEFEND, RECOVER, SIEGE, COMMAND }
enum class Failure { ARMOR, QUOTA, BREACH, TIMEOUT }

/** Numbered saves stay stable. Each row specifies the order of a theater's eight operations. */
private val routes = arrayOf(
    "01234567","15034267","24130657","52036147","61035427",
    "45231607","16435207","20536417","46132057","54231607"
)
class Mission(val index:Int) {
    val region=index/PER_CHAPTER
    val slot=index%PER_CHAPTER
    val order=Order.values()[routes[region][slot].digitToInt()]
    val elite=order==Order.COMMAND
    val commander=order in listOf(Order.BREAK,Order.HUNT,Order.SIEGE,Order.COMMAND)
    val defense=order==Order.DEFEND
    val objective=when(order){
        Order.FUEL,Order.COMMAND->UnitType.FUEL
        Order.AIR->UnitType.DRONE
        Order.DEFEND->UnitType.APC
        Order.RECOVER->UnitType.INTEL
        Order.SIEGE->UnitType.TANK
        else->null
    }
    val speed=12.8f+.48f*region+.23f*slot
    val spacing=23f+.7f*region
    val rows=when(order){
        Order.BREAK->21
        Order.HUNT->24
        Order.COMMAND->39
        Order.SIEGE->33
        else->30
    }+3*region+if(region>=4)3 else 0
    val opportunities=rows/3
    val goal=when(order){
        Order.AIR->ceil(opportunities*(1.55f+.08f*region)).toInt()
        Order.DEFEND->opportunities-(if(region<4)2 else 1)
        Order.RECOVER->opportunities-(if(region<5)3 else 2)
        Order.FUEL,Order.SIEGE,Order.COMMAND->opportunities-(if(region<3)3 else if(region<7)2 else 1)
        else->0
    }
    val limit=opportunities-goal
    val roadLength=(rows-1)*spacing+59f
    val bossLimit=if(elite) 58f else 43f
    val shellSpeed=13.4f+region*.69f
    val warnings=index>=1
    val attacksEvery=when(region){4,7,9->5.7f;else->7.4f}-.21f*region
    val strength=1f+.105f*region+.018f*slot
    val reinforcements=elite || region>=4
    fun primary(t:UnitType)=t==objective
}

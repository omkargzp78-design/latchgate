package com.omkar.latchgate

import java.time.LocalDateTime

data class Routine(val name:String, val start:Int, val end:Int, val days:Int,
    val tier:Tier, val packages:Set<String> = emptySet(), val enabled:Boolean = false) {
    fun active(at:LocalDateTime):Boolean {
        if(!enabled || start==end) return false
        val minute=at.hour*60+at.minute
        val overnight=start>end
        if(if(overnight) minute in end until start else minute !in start until end) return false
        val origin=if(overnight && minute<end) at.minusDays(1) else at
        return days and (1 shl (origin.dayOfWeek.value-1)) != 0
    }
}

val templates=listOf(
    Routine("Study",600,960,31,Tier.HABIT_AND_GATE),
    Routine("Bedtime",1320,360,127,Tier.SENTENCE_ONLY),
    Routine("Morning",360,540,127,Tier.SPEED_BUMP_3S),
    Routine("Weekend",540,1080,96,Tier.SENTENCE_ONLY)
)

fun List<Routine>.tierFor(pkg:String,at:LocalDateTime):Tier? =
    firstOrNull { pkg in it.packages && it.active(at) }?.tier

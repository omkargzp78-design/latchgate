package com.omkar.latchgate

import java.time.*

data class AppTime(var millis:Long=0,var opens:Int=0)
class UsageReport(val today:LocalDate,val zone:ZoneId) {
    val days=LongArray(7)
    val hours=LongArray(24)
    val apps=mutableMapOf<String,AppTime>()
    val weekApps=mutableMapOf<String,AppTime>()
    val weekHours=LongArray(24)
    private val midnight=today.atStartOfDay(zone).toInstant().toEpochMilli()
    private val beginning=today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
    private var active:String?=null
    private var since=0L
    private var last:String?=null
    private var stopped=0L

    fun resume(pkg:String,time:Long) {
        if(active==pkg) return
        stop(time)
        if(time>=beginning && (pkg!=last || time-stopped>1500)) {
            weekApps.getOrPut(pkg){AppTime()}.opens++
            if(time>=midnight) apps.getOrPut(pkg){AppTime()}.opens++
        }
        active=pkg
        since=time
    }

    fun pause(pkg:String,time:Long) { if(active==pkg) stop(time) }

    fun stop(time:Long) {
        val pkg=active ?: return
        active=null
        last=pkg
        stopped=time
        var at=maxOf(since,beginning)
        while(at<time) {
            val point=Instant.ofEpochMilli(at).atZone(zone)
            val i=(point.toLocalDate().toEpochDay()-today.toEpochDay()+6).toInt()
            if(i !in 0..6) break
            val next=minOf(time,point.truncatedTo(java.time.temporal.ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli())
            if(next<=at) break
            val delta=next-at
            days[i]+=delta
            weekHours[point.hour]+=delta
            weekApps.getOrPut(pkg){AppTime()}.millis+=delta
            if(i==6) {
                hours[point.hour]+=delta
                apps.getOrPut(pkg){AppTime()}.millis+=delta
            }
            at=next
        }
    }
}

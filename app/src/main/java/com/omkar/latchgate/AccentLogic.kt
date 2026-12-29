package com.omkar.latchgate

/** Pure-Kotlin hex parser so JVM regression tests stay independent of Compose Color. */
fun parseCustomAccentArgb(hexRaw: String): Int? {
    val clean = hexRaw.trim().removePrefix("#")
    if (clean.length != 6 || !clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    val rgb = clean.toLong(16).toInt()
    return (0xFF000000.toInt() or rgb)
}

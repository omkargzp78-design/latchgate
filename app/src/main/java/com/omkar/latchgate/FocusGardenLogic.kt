package com.omkar.latchgate

enum class PlantStage(val label: String) {
    SEED("Seed"),
    SPROUT("Sprout"),
    GROWING("Growing"),
    MATURE("Mature")
}

enum class PlantSpecies(val label: String, val colorHex: Long) {
    MOSS("Dew Moss", 0xFF22C55E),
    FERN("Silver Fern", 0xFF14B8A6),
    LOTUS("Dawn Lotus", 0xFFF43F5E),
    BAMBOO("Calm Bamboo", 0xFF84CC16),
    BONSAI("Quiet Bonsai", 0xFF38BDF8),
    REDWOOD("Deep Redwood", 0xFFA855F7)
}

data class GardenPlant(
    val sessionId: Long,
    val label: String,
    val dateKey: String,
    val minutes: Int,
    val species: PlantSpecies,
    val stage: PlantStage
)

data class GardenSummary(
    val plants: List<GardenPlant>,
    val matureCount: Int,
    val totalFocusMinutes: Int,
    val unlockedSpecies: Set<PlantSpecies>
)

/**
 * Maps real completed focus sessions into living virtual plants.
 * Plants NEVER die from missed days — there are zero purchases, streaks, or guilt mechanics.
 */
fun stageForMinutes(minutes: Int, completed: Boolean): PlantStage = when {
    completed && minutes >= 45 -> PlantStage.MATURE
    completed && minutes >= 20 -> PlantStage.GROWING
    minutes >= 10 -> PlantStage.SPROUT
    else -> PlantStage.SEED
}

fun speciesForSession(minutes: Int, totalCompletedBefore: Int): PlantSpecies = when {
    minutes >= 90 -> PlantSpecies.REDWOOD
    minutes >= 50 -> PlantSpecies.BONSAI
    totalCompletedBefore >= 20 -> PlantSpecies.LOTUS
    minutes >= 25 -> PlantSpecies.BAMBOO
    minutes >= 15 -> PlantSpecies.FERN
    else -> PlantSpecies.MOSS
}

data class GardenSessionInput(val id: Long, val label: String, val dateKey: String, val completedMinutes: Int, val completed: Boolean)

fun buildFocusGarden(sessions: List<GardenSessionInput>): GardenSummary {
    val plants = mutableListOf<GardenPlant>()
    var completedSoFar = 0
    var mature = 0
    var totalMins = 0
    val speciesSet = mutableSetOf<PlantSpecies>()
    sessions.filter { it.completedMinutes > 0 }.forEach { s ->
        val sp = speciesForSession(s.completedMinutes, completedSoFar)
        val st = stageForMinutes(s.completedMinutes, s.completed)
        if (s.completed) completedSoFar++
        if (st == PlantStage.MATURE) mature++
        totalMins += s.completedMinutes
        speciesSet.add(sp)
        plants.add(GardenPlant(s.id, s.label, s.dateKey, s.completedMinutes, sp, st))
    }
    return GardenSummary(
        plants = plants.reversed(),
        matureCount = mature,
        totalFocusMinutes = totalMins,
        unlockedSpecies = speciesSet
    )
}

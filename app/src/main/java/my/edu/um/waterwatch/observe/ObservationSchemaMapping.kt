package my.edu.um.waterwatch.observe

import my.edu.um.waterwatch.core.model.LitterLevel
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Observation
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterChecklist
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell
import my.edu.um.waterwatch.core.model.Observation as StoredObservation
import my.edu.um.waterwatch.core.model.WaterClarity as StoredClarity
import my.edu.um.waterwatch.core.model.WaterColour as StoredColour
import my.edu.um.waterwatch.core.model.WaterSmell as StoredSmell

/*
 * Converts between the form's observation and schema v1 (core/model). The form's
 * options and the stored values were agreed on 2026-12-13, so each answer maps to
 * exactly one stored value. Every case is listed so a new option fails to compile
 * here instead of being stored wrongly.
 */

/**
 * The document for [observation] by [uid]. The form's localId becomes the document
 * id, so a retry writes the same document (NFR2). The photo is uploaded
 * afterwards (core/photos), so photoUrl starts as null.
 */
fun Observation.toStored(uid: String): StoredObservation = StoredObservation(
    id = localId,
    siteId = siteId,
    uid = uid,
    colour = checklist.colour.toStored(),
    clarity = checklist.clarity.toStored(),
    smell = checklist.smell.toStored(),
    litter = checklist.litter.toStored(),
    film = checklist.oilFilm.seen,
    algae = checklist.algae.seen,
    deadFish = checklist.deadFish.seen,
    position = userLocation,
    distanceFromSiteM = distanceFromSiteM,
    offSiteFlag = offSiteFlag,
    deviceTime = deviceTime,
    note = note,
    photoUrl = null,
)

/** The Me tab's view of a stored observation. */
fun StoredObservation.toForm(): Observation = Observation(
    localId = id,
    siteId = siteId,
    checklist = WaterChecklist(
        colour = colour.toForm(),
        clarity = clarity.toForm(),
        smell = smell.toForm(),
        litter = litter.toForm(),
        oilFilm = film.toPresence(),
        algae = algae.toPresence(),
        deadFish = deadFish.toPresence(),
    ),
    userLocation = position,
    distanceFromSiteM = distanceFromSiteM,
    offSiteFlag = offSiteFlag,
    deviceTime = deviceTime,
    note = note,
    photoUri = photoUrl,
)

private val Presence.seen: Boolean get() = this == Presence.Present

private fun Boolean.toPresence(): Presence = if (this) Presence.Present else Presence.Absent

internal fun WaterColour.toStored(): StoredColour = when (this) {
    WaterColour.Clear -> StoredColour.CLEAR
    WaterColour.Brown -> StoredColour.BROWN
    WaterColour.Green -> StoredColour.GREEN
    WaterColour.Grey -> StoredColour.GREY
}

internal fun StoredColour.toForm(): WaterColour = when (this) {
    StoredColour.CLEAR -> WaterColour.Clear
    StoredColour.BROWN -> WaterColour.Brown
    StoredColour.GREEN -> WaterColour.Green
    StoredColour.GREY -> WaterColour.Grey
}

internal fun WaterClarity.toStored(): StoredClarity = when (this) {
    WaterClarity.Clear -> StoredClarity.CLEAR
    WaterClarity.Cloudy -> StoredClarity.CLOUDY
    WaterClarity.Murky -> StoredClarity.MURKY
}

internal fun StoredClarity.toForm(): WaterClarity = when (this) {
    StoredClarity.CLEAR -> WaterClarity.Clear
    StoredClarity.CLOUDY -> WaterClarity.Cloudy
    StoredClarity.MURKY -> WaterClarity.Murky
}

internal fun WaterSmell.toStored(): StoredSmell = when (this) {
    WaterSmell.None -> StoredSmell.NONE
    WaterSmell.Earthy -> StoredSmell.EARTHY
    WaterSmell.Sewage -> StoredSmell.SEWAGE
    WaterSmell.Chemical -> StoredSmell.CHEMICAL
}

internal fun StoredSmell.toForm(): WaterSmell = when (this) {
    StoredSmell.NONE -> WaterSmell.None
    StoredSmell.EARTHY -> WaterSmell.Earthy
    StoredSmell.SEWAGE -> WaterSmell.Sewage
    StoredSmell.CHEMICAL -> WaterSmell.Chemical
}

internal fun LitterAmount.toStored(): LitterLevel = when (this) {
    LitterAmount.None -> LitterLevel.NONE
    LitterAmount.Some -> LitterLevel.SOME
    LitterAmount.ALot -> LitterLevel.A_LOT
}

internal fun LitterLevel.toForm(): LitterAmount = when (this) {
    LitterLevel.NONE -> LitterAmount.None
    LitterLevel.SOME -> LitterAmount.Some
    LitterLevel.A_LOT -> LitterAmount.ALot
}

package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.SiteCondition
import my.edu.um.waterwatch.core.model.WaterBody

/** `waterBodies/{id}`. */
object WaterBodyCodec : DocumentDecoder<WaterBody> {
    fun encode(waterBody: WaterBody): Map<String, Any?> =
        with(WaterBodyFields) {
            mapOf(
                NAME to waterBody.name,
                TYPE to waterBody.type.wire,
                OUTLINE to waterBody.outline.map { point ->
                    mapOf(POINT_LAT to point.latitude, POINT_LNG to point.longitude)
                },
                DEMO to waterBody.demo,
            )
        }

    override fun decode(id: String, data: Map<String, Any?>): WaterBody =
        with(WaterBodyFields) {
            val doc = DocReader(data, "${FirestoreCollections.WATER_BODIES}/$id")
            WaterBody(
                id = id,
                name = doc.requireString(NAME),
                type = doc.requireEnum(TYPE),
                outline = doc.children(OUTLINE).map { it.requirePosition(POINT_LAT, POINT_LNG) },
                demo = doc.boolean(DEMO),
            )
        }
}

/** `sites/{siteId}`. */
object SiteCodec : DocumentDecoder<Site> {
    /**
     * The fields an admin edits (FR6.1). Write them with SetOptions.merge() so the
     * stored condition fields, which the rules protect, are kept.
     */
    fun encodeEditableFields(site: Site): Map<String, Any?> =
        with(SiteFields) {
            mapOf(
                NAME to site.name,
                WATER_BODY_ID to site.waterBodyId,
                LAT to site.position.latitude,
                LNG to site.position.longitude,
                DESCRIPTION to site.description,
                ACTIVE to site.active,
                DEMO to site.demo,
            )
        }

    override fun decode(id: String, data: Map<String, Any?>): Site =
        with(SiteFields) {
            val doc = DocReader(data, "${FirestoreCollections.SITES}/$id")
            Site(
                id = id,
                name = doc.requireString(NAME),
                waterBodyId = doc.requireString(WATER_BODY_ID),
                position = doc.requirePosition(LAT, LNG),
                description = doc.string(DESCRIPTION).orEmpty(),
                active = doc.boolean(ACTIVE, default = true),
                condition = doc.enum(CONDITION) ?: SiteCondition.NO_DATA,
                conditionReason = doc.enum(CONDITION_REASON),
                conditionObservationCount = doc.int(CONDITION_OBSERVATION_COUNT) ?: 0,
                conditionUpdatedAt = doc.instant(CONDITION_UPDATED_AT),
                demo = doc.boolean(DEMO),
            )
        }
}

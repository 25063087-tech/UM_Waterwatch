package my.edu.um.waterwatch.core.model.firestore

/**
 * Collection and field names as stored in Firestore, schema v1.
 *
 * These strings are the contract with the Cloud Functions, the security rules and
 * the seed script. Use the constants in queries instead of string literals.
 * docs/firestore-schema.md describes each field.
 */
object FirestoreCollections {
    const val USERS = "users"
    const val WATER_BODIES = "waterBodies"
    const val SITES = "sites"
    const val OBSERVATIONS = "observations"
    const val OBSERVATION_FLAGS = "observationFlags"
    const val SIGHTINGS = "sightings"
    const val INCIDENTS = "incidents"
    const val STEWARD_READINGS = "stewardReadings"
    const val EVENTS = "events"

    /** Subcollection `events/{eventId}/registrations/{uid}`. */
    const val REGISTRATIONS = "registrations"

    /** Subcollection `events/{eventId}/private`, readable only by admins. */
    const val EVENT_PRIVATE = "private"

    /** Document id inside [EVENT_PRIVATE] that holds the check-in secret. */
    const val CHECK_IN_DOC = "checkin"
}

object UserFields {
    const val NAME = "name"
    const val EMAIL = "email"
    const val AGE = "age"
    const val BIO = "bio"
    const val ROLE = "role"
    const val LANGUAGE = "language"
    const val FCM_TOKEN = "fcmToken"
    const val CREATED_AT = "createdAt"
    const val DEMO = "demo"
}

object WaterBodyFields {
    const val NAME = "name"
    const val TYPE = "type"
    const val OUTLINE = "outline"
    const val DEMO = "demo"

    /** Keys of each point in [OUTLINE]. */
    const val POINT_LAT = "lat"
    const val POINT_LNG = "lng"
}

object SiteFields {
    const val NAME = "name"
    const val WATER_BODY_ID = "waterBodyId"
    const val LAT = "lat"
    const val LNG = "lng"
    const val DESCRIPTION = "description"
    const val ACTIVE = "active"
    const val CONDITION = "condition"
    const val CONDITION_REASON = "conditionReason"
    const val CONDITION_OBSERVATION_COUNT = "conditionObservationCount"
    const val CONDITION_UPDATED_AT = "conditionUpdatedAt"
    const val DEMO = "demo"
}

object ObservationFields {
    const val SITE_ID = "siteId"
    const val UID = "uid"
    const val COLOUR = "colour"
    const val CLARITY = "clarity"
    const val SMELL = "smell"
    const val LITTER = "litter"
    const val FILM = "film"
    const val ALGAE = "algae"
    const val DEAD_FISH = "deadFish"
    const val PHOTO_URL = "photoUrl"
    const val NOTE = "note"
    const val LAT = "lat"
    const val LNG = "lng"
    const val DISTANCE_FROM_SITE_M = "distanceFromSiteM"
    const val OFF_SITE_FLAG = "offSiteFlag"
    const val CREATED_AT = "createdAt"
    const val DEVICE_TIME = "deviceTime"
    const val FLAGGED = "flagged"
    const val FLAG_REASON = "flagReason"
    const val DEMO = "demo"
}

object ObservationFlagFields {
    const val OBSERVATION_ID = "observationId"
    const val REPORTER_UID = "reporterUid"
    const val REASON = "reason"
    const val NOTE = "note"
    const val STATUS = "status"
    const val REVIEWS = "reviews"
    const val CREATED_AT = "createdAt"
    const val REVIEWED_AT = "reviewedAt"
    const val DEMO = "demo"
}

/** Keys of each entry in [ObservationFlagFields.REVIEWS]. */
object FlagDecisionFields {
    const val STATUS = "status"
    const val BY_UID = "byUid"
    const val AT = "at"
    const val NOTE = "note"
}

object SightingFields {
    const val SITE_ID = "siteId"
    const val UID = "uid"
    const val SPECIES = "species"
    const val COUNT = "count"
    const val PHOTO_URL = "photoUrl"
    const val LAT = "lat"
    const val LNG = "lng"
    const val CREATED_AT = "createdAt"
    const val DEVICE_TIME = "deviceTime"
    const val DEMO = "demo"
}

object IncidentFields {
    const val TYPE = "type"
    const val LAT = "lat"
    const val LNG = "lng"
    const val SITE_ID = "siteId"
    const val PHOTO_URL = "photoUrl"
    const val DESCRIPTION = "description"
    const val REPORTER_UID = "reporterUid"
    const val STATUS = "status"
    const val ASSIGNED_TO = "assignedTo"
    const val HISTORY = "history"
    const val CREATED_AT = "createdAt"
    const val DEVICE_TIME = "deviceTime"
    const val STATUS_UPDATED_AT = "statusUpdatedAt"
    const val DEMO = "demo"
}

/** Keys of each entry in [IncidentFields.HISTORY]. */
object IncidentHistoryFields {
    const val STATUS = "status"
    const val BY_UID = "byUid"
    const val AT = "at"
    const val ASSIGNED_TO = "assignedTo"
}

object StewardReadingFields {
    const val SITE_ID = "siteId"
    const val UID = "uid"
    const val PH = "pH"
    const val TEMP_C = "tempC"
    const val TURBIDITY_NTU = "turbidityNTU"
    const val DO_MG_L = "doMgL"
    const val METHOD = "method"
    const val CREATED_AT = "createdAt"
    const val DEVICE_TIME = "deviceTime"
    const val DEMO = "demo"
}

object EventFields {
    const val TITLE = "title"
    const val TYPE = "type"
    const val SITE_ID = "siteId"
    const val START = "start"
    const val END = "end"
    const val CAPACITY = "capacity"
    const val REGISTERED_COUNT = "registeredCount"
    const val DESCRIPTION = "description"
    const val OUTCOME = "outcome"
    const val DEMO = "demo"
}

/** Keys inside [EventFields.OUTCOME]. */
object EventOutcomeFields {
    const val PARTICIPANTS = "participants"
    const val HOURS = "hours"
    const val LITTER_KG = "litterKg"
    const val BAGS = "bags"
}

object RegistrationFields {
    const val EVENT_ID = "eventId"
    const val UID = "uid"
    const val REGISTERED_AT = "registeredAt"
    const val CHECKED_IN_AT = "checkedInAt"
    const val CHECK_IN_CODE = "checkInCode"
    const val DEMO = "demo"
}

object CheckInSecretFields {
    const val SECRET = "secret"
}

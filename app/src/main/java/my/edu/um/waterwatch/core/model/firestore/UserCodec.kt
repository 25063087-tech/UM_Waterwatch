package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.UserProfile

/** `users/{uid}`. The document id is the Firebase Auth uid. */
object UserCodec : DocumentDecoder<UserProfile> {
    /**
     * Fields for the profile created at sign-up. Age and bio are written as explicit
     * null when unset, as the security rules expect every key.
     *
     * @param serverTimestamp FieldValue.serverTimestamp(), stored as createdAt.
     */
    fun encode(user: UserProfile, serverTimestamp: Any): Map<String, Any?> =
        with(UserFields) {
            mapOf(
                NAME to user.name,
                EMAIL to user.email,
                AGE to user.age,
                BIO to user.bio,
                ROLE to user.role.wire,
                LANGUAGE to user.language.wire,
                FCM_TOKEN to user.fcmToken,
                CREATED_AT to serverTimestamp,
                DEMO to user.demo,
            )
        }

    override fun decode(id: String, data: Map<String, Any?>): UserProfile =
        with(UserFields) {
            val doc = DocReader(data, "${FirestoreCollections.USERS}/$id")
            UserProfile(
                uid = id,
                email = doc.requireString(EMAIL),
                name = doc.string(NAME).orEmpty(),
                age = doc.int(AGE),
                bio = doc.string(BIO),
                role = doc.requireEnum(ROLE),
                language = doc.requireEnum(LANGUAGE),
                fcmToken = doc.string(FCM_TOKEN),
                createdAt = doc.instant(CREATED_AT),
                demo = doc.boolean(DEMO),
            )
        }

    /** The fields a user changes on the Me tab: name, age and bio (null removes the bio). */
    fun encodeProfileEdit(name: String, age: Int?, bio: String?): Map<String, Any?> =
        with(UserFields) { mapOf(NAME to name, AGE to age, BIO to bio) }
}

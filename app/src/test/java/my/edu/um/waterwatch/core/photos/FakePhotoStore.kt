package my.edu.um.waterwatch.core.photos

/**
 * A [PhotoStore] for unit tests. "Copying" a picked photo gives the link
 * [keptLinkFor] returns, and every copy that is kept or discarded is recorded.
 */
class FakePhotoStore : PhotoStore {
    /** Picked links that cannot be read, as if the file was deleted. */
    val unreadable = mutableSetOf<String>()
    val kept = mutableListOf<String>()
    val discarded = mutableListOf<String>()

    override suspend fun keep(pickedUri: String): String? {
        if (pickedUri in unreadable) return null
        return keptLinkFor(pickedUri).also { kept += it }
    }

    override suspend fun discard(keptUri: String) {
        discarded += keptUri
    }

    companion object {
        /** The app-storage link a picked photo is copied to. */
        fun keptLinkFor(pickedUri: String): String = "file:///app/files/photos/" + pickedUri.substringAfterLast('/')
    }
}

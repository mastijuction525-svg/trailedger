package org.trailedger.core.model

/**
 * Sports supported by the recorder. Stored as a stable string in the database so
 * renaming a display label never breaks existing activities.
 */
enum class SportType(val storageKey: String, val label: String) {
    RUNNING("running", "Running"),
    WALKING("walking", "Walking"),
    CYCLING("cycling", "Cycling"),
    HIKING("hiking", "Hiking"),
    OTHER("other", "Other");

    companion object {
        fun fromStorageKey(key: String?): SportType =
            entries.firstOrNull { it.storageKey == key } ?: OTHER
    }
}

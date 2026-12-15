package io.github.martindavinci.lunaris.readaloud.service

import android.content.Context
import androidx.core.content.edit

/** Where the marker lives: a preference on the device, a field in the tests. */
interface MarkerStore {
    var docId: Long?
}

/**
 * Says at launch that Android stopped a reading. The mark is set while the voice reads and cleared by
 * every stop the app or the person makes, so finding it in a new process means the process was killed.
 */
class DeathMarker(private val store: MarkerStore) {
    private var taken = false

    fun reading(docId: Long) {
        store.docId = docId
    }

    fun stopped() {
        store.docId = null
    }

    /** The document whose reading was killed, once per process; null afterwards. */
    fun takeAtLaunch(): Long? {
        if (taken) return null
        taken = true
        return store.docId.also { store.docId = null }
    }
}

class PreferenceMarker(context: Context) : MarkerStore {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override var docId: Long?
        get() = prefs.getLong(KEY, NONE).takeIf { it != NONE }
        set(value) = prefs.edit { putLong(KEY, value ?: NONE) }

    private companion object {
        const val FILE = "reading_marker"
        const val KEY = "doc"
        const val NONE = -1L
    }
}

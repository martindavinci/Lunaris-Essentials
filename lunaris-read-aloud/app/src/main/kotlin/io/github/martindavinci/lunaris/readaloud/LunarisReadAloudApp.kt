package io.github.martindavinci.lunaris.readaloud

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.martindavinci.lunaris.readaloud.importer.EpubImporter
import javax.inject.Inject

@HiltAndroidApp
class LunarisReadAloudApp : Application() {
    @Inject lateinit var books: EpubImporter

    override fun onCreate() {
        super.onCreate()
        books.resumeUnfinished()
    }
}

package io.github.martindavinci.lunaris.readaloud.store

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [DocumentEntity::class, SectionEntity::class, BlockEntity::class, BookmarkEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class ReadDatabase : RoomDatabase() {
    abstract fun documents(): DocumentDao
}

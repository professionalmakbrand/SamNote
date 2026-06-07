package com.samnote.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.samnote.app.data.local.dao.NoteDao
import com.samnote.app.data.local.entity.NoteEntity

/**
 * Main Room database for Sam Note.
 * Holds the NoteEntity table and provides NoteDao.
 */
@Database(
    entities = [NoteEntity::class],
    version = 2,
    exportSchema = false
)
abstract class SamNoteDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var INSTANCE: SamNoteDatabase? = null

        fun getInstance(context: Context): SamNoteDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SamNoteDatabase::class.java,
                    "sam_note_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

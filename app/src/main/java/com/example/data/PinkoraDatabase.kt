package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [PdfDocumentEntity::class], version = 2, exportSchema = false)
abstract class PinkoraDatabase : RoomDatabase() {
    abstract fun pdfDocumentDao(): PdfDocumentDao

    companion object {
        @Volatile
        private var INSTANCE: PinkoraDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pdf_documents ADD COLUMN folderName TEXT NOT NULL DEFAULT 'All Documents'")
                db.execSQL("ALTER TABLE pdf_documents ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pdf_documents ADD COLUMN isTrashed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pdf_documents ADD COLUMN trashedAt INTEGER")
                db.execSQL("ALTER TABLE pdf_documents ADD COLUMN bookmarksCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pdf_documents ADD COLUMN isLocked INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): PinkoraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PinkoraDatabase::class.java,
                    "pinkora_pdf.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

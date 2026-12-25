package com.tangtingtung.readmate.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tangtingtung.readmate.data.local.dao.CategoryDao
import com.tangtingtung.readmate.data.local.dao.FileEntryDao
import com.tangtingtung.readmate.data.local.entity.CategoryEntity
import com.tangtingtung.readmate.data.local.entity.FileEntryEntity
import com.tangtingtung.readmate.domain.CategoryIconKeys
import com.tangtingtung.readmate.domain.DbLifecycleEvent
import com.tangtingtung.readmate.domain.DefaultCategorySeed
import com.tangtingtung.readmate.domain.SeedPolicy

/**
 * The single Room database for ReadMate.
 *
 * Version history:
 *  - 1: initial schema (categories + file_entries)
 *  - 2: adds `categories.defaultKey` and `categories.nameUserOwned`, and runs the
 *    Default Seed over existing installs (v1.1, Requirements 21.4 to 21.8)
 *  - 3: removes unused seeded Default Categories from existing v2 databases
 *    (Requirements 32.1–32.8); new installs no longer seed Default Categories
 *
 * On first creation [SEED_CALLBACK] inserts only the reserved Uncategorized row
 * (id = [UNCATEGORIZED_ID] = 1). Default Categories are no longer inserted on
 * new installs.
 * On a version 1.0 upgrade, [MIGRATION_1_2] adds the two columns and inserts the
 * plan computed against the existing category names, so no existing Category or
 * File Entry is touched and no duplicate name is created (Requirement 21.6).
 * On a version 2 upgrade, [MIGRATION_2_3] deletes any Default Category that has
 * no file entries and whose name has not been user-owned (Requirements 32.1–32.8).
 * Nothing seeds on later opens, so a deleted Default Category never returns
 * (Requirements 21.7, 21.8). There is no destructive migration fallback.
 *
 * The [FileEntryEntity.categoryId] column declares `DEFAULT 1` and the foreign key
 * uses SET DEFAULT, so deleting any other category automatically relocates its
 * entries to Uncategorized without extra queries (R7.7).
 *
 * A process-level singleton is provided by [AppDatabase.getInstance]; no DI
 * framework is required at this stage.
 *
 * Requirements: 7.3, 7.7, 10.7, 21.4, 21.5, 21.6, 21.7, 21.8, 32.1, 32.2, 32.3, 32.4, 32.5, 32.6, 32.7, 32.8
 */
@Database(
    entities = [CategoryEntity::class, FileEntryEntity::class],
    version = 3,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun categoryDao(): CategoryDao
    abstract fun fileEntryDao(): FileEntryDao

    companion object {

        /** The fixed primary key for the reserved Uncategorized category row. */
        const val UNCATEGORIZED_ID = 1L
        const val UNCATEGORIZED_NAME_EN = "Uncategorized"
        const val UNCATEGORIZED_NAME_ID = "Tanpa Kategori"

        /** Bound-argument insert of one Default Seed category row (nameUserOwned stays 0). */
        private const val INSERT_DEFAULT_ROW_SQL =
            "INSERT INTO categories (name, colorSwatch, iconKey, defaultKey) VALUES (?, ?, ?, ?)"

        /**
         * Reads every name currently stored in `categories`, in table order.
         * Used to plan the Default Seed without duplicating existing names (R21.6).
         */
        private fun existingCategoryNames(db: SupportSQLiteDatabase): List<String> {
            val names = mutableListOf<String>()
            db.query("SELECT name FROM categories").use { cursor ->
                while (cursor.moveToNext()) {
                    names += cursor.getString(0)
                }
            }
            return names
        }

        /**
         * Inserts every planned Default Seed row with bound arguments; never
         * interpolates values into SQL.
         */
        private fun insertSeedRows(db: SupportSQLiteDatabase, rows: List<DefaultCategorySeed.SeedRow>) {
            for (row in rows) {
                db.execSQL(
                    INSERT_DEFAULT_ROW_SQL,
                    arrayOf(row.name, row.colorSwatch, row.iconKey, row.defaultKey),
                )
            }
        }

        /**
         * Upgrades a version 1.0 database:
         * 1. Adds `defaultKey` and `nameUserOwned` to `categories`.
         * 2. Reads the existing category names and inserts the planned Default
         *    Seed rows, skipping any default whose English or Indonesian name
         *    collides with an existing name ignoring case (R21.6).
         *
         * Existing categories and file entries are never modified.
         *
         * Requirements: 21.5, 21.6
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN defaultKey TEXT")
                db.execSQL("ALTER TABLE categories ADD COLUMN nameUserOwned INTEGER NOT NULL DEFAULT 0")
                if (!SeedPolicy.seedsOn(DbLifecycleEvent.UPGRADE_FROM_V1)) return
                insertSeedRows(db, DefaultCategorySeed.plan(existingCategoryNames(db)))
            }
        }

        /**
         * Upgrades a version 2 database:
         * Deletes every Default Category (defaultKey IS NOT NULL) whose name has
         * not been renamed by the user (nameUserOwned = 0) and that has no
         * file entries, so unused seeded defaults are cleaned up without touching
         * any Default Category the user placed files in or renamed.
         *
         * Requirements: 32.1, 32.2, 32.3, 32.4, 32.5, 32.6, 32.7, 32.8
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "DELETE FROM categories WHERE defaultKey IS NOT NULL AND nameUserOwned = 0 " +
                        "AND id NOT IN (SELECT DISTINCT categoryId FROM file_entries)",
                )
            }
        }

        /**
         * Seeds a fresh database:
         * Inserts only the reserved Uncategorized row (id = [UNCATEGORIZED_ID],
         * neutral icon, first curated swatch). Default Categories are no longer
         * inserted on new installs.
         *
         * No seeding happens on [androidx.room.RoomDatabase.Callback.onOpen],
         * so opening an already-seeded database never inserts a Default Category
         * (R21.7, R21.8).
         *
         * Requirements: 21.4
         */
        val SEED_CALLBACK = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "INSERT INTO categories (id, name, colorSwatch, iconKey, nameUserOwned) " +
                        "VALUES (?, ?, ?, ?, 0)",
                    arrayOf(
                        UNCATEGORIZED_ID,
                        UNCATEGORIZED_NAME_EN,
                        0,
                        CategoryIconKeys.UNCATEGORIZED,
                    ),
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Returns the process-level singleton database instance, creating it on first call.
         *
         * Call this from the Application class or any ViewModel factory.
         * Do NOT call it from a unit test — inject a test database directly.
         */
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "readmate.db",
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(SEED_CALLBACK)
                .build()
    }
}

package app.measure.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MeasurementEntity::class, ProjectEntity::class, EstimateEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun measurementDao(): MeasurementDao
    abstract fun projectDao(): ProjectDao

    companion object {
        const val FILE = "measurements.db"

        /** Adds drawings, photos, projects and estimates. Everything already saved stays. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `measurements` ADD COLUMN `outline` TEXT")
                db.execSQL("ALTER TABLE `measurements` ADD COLUMN `photo` TEXT")
                db.execSQL("ALTER TABLE `measurements` ADD COLUMN `projectId` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `estimates` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`projectId` INTEGER NOT NULL, `job` TEXT NOT NULL, `place` TEXT NOT NULL, " +
                        "`netSize` REAL NOT NULL, `amount` REAL NOT NULL, `packs` INTEGER NOT NULL, " +
                        "`cost` REAL, `createdAt` INTEGER NOT NULL)",
                )
            }
        }

        @Volatile private var instance: AppDatabase? = null

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, FILE)
                .addMigrations(MIGRATION_1_2).build()

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: build(context).also { instance = it }
        }
    }
}

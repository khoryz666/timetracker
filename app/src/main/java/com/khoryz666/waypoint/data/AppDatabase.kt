package com.khoryz666.waypoint.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        Track::class, TrackUnit::class, LogEntry::class, Feedback::class, NextStep::class, Session::class,
        DayType::class, DayAssignment::class, SleepRecord::class, BalanceEvent::class, Review::class,
        UsageRecord::class, ReviewQuestion::class, GitCommit::class,
        Proof::class, CoachMessage::class, PrivateNote::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tracks(): TrackDao
    abstract fun units(): UnitDao
    abstract fun logs(): LogDao
    abstract fun feedback(): FeedbackDao
    abstract fun nextSteps(): NextStepDao
    abstract fun sessions(): SessionDao
    abstract fun dayTypes(): DayTypeDao
    abstract fun sleep(): SleepDao
    abstract fun balance(): BalanceDao
    abstract fun reviews(): ReviewDao
    abstract fun usage(): UsageDao
    abstract fun reviewQuestions(): ReviewQuestionDao
    abstract fun commits(): CommitDao
    abstract fun proofs(): ProofDao
    abstract fun coach(): CoachMessageDao
    abstract fun privateNotes(): PrivateNoteDao
    abstract fun restore(): RestoreDao

    companion object {
        const val NAME = "waypoint.db"

        /** v2: goal steps gain proof/cue/plan fields; prove, coach and private-note tables arrive. */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `units` ADD COLUMN `proof` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `units` ADD COLUMN `after` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `units` ADD COLUMN `place` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `units` ADD COLUMN `minutes` INTEGER")
                db.execSQL("ALTER TABLE `units` ADD COLUMN `scheduledFor` TEXT")
                db.execSQL("ALTER TABLE `reviews` ADD COLUMN `writtenBy` TEXT NOT NULL DEFAULT 'LOCAL'")
                db.execSQL("ALTER TABLE `reviews` ADD COLUMN `whatWorked` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `reviews` ADD COLUMN `whatGotInWay` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `reviews` ADD COLUMN `change` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `proofs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`stepId` INTEGER NOT NULL, `logId` INTEGER, `kind` TEXT NOT NULL, `value` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, FOREIGN KEY(`stepId`) REFERENCES `units`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_proofs_stepId` ON `proofs` (`stepId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_proofs_logId` ON `proofs` (`logId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `coach_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`role` TEXT NOT NULL, `kind` TEXT NOT NULL, `text` TEXT NOT NULL, `source` TEXT NOT NULL, " +
                        "`accepted` INTEGER, `refs` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_coach_messages_createdAt` ON `coach_messages` (`createdAt`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `private_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`text` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_private_notes_createdAt` ON `private_notes` (`createdAt`)")
            }
        }

        /** Every migration, oldest first. Add one per schema version and a test in MigrationTest. */
        val MIGRATIONS = arrayOf<androidx.room.migration.Migration>(MIGRATION_1_2)

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}

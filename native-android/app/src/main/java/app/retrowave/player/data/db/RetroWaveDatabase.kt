package app.retrowave.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        CustomPresetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RetroWaveDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun customPresetDao(): CustomPresetDao

    companion object {
        @Volatile
        private var instance: RetroWaveDatabase? = null

        fun getInstance(context: Context): RetroWaveDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RetroWaveDatabase::class.java,
                    "retrowave_native.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
            }
        }
    }
}

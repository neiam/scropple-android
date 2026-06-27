package org.neiam.scropple.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DispatchEntity::class], version = 1, exportSchema = false)
abstract class ScroppleDb : RoomDatabase() {
    abstract fun dispatchDao(): DispatchDao

    companion object {
        @Volatile private var instance: ScroppleDb? = null

        fun get(context: Context): ScroppleDb =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ScroppleDb::class.java,
                    "scropple.db",
                ).build().also { instance = it }
            }
    }
}

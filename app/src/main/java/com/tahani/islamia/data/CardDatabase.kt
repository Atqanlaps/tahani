package com.tahani.islamia.data

import android.content.Context
import androidx.room.Database
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY updatedAt DESC") fun observeCards(): Flow<List<SavedCard>>
    @Query("SELECT * FROM cards WHERE favorite = 1 ORDER BY updatedAt DESC") fun observeFavorites(): Flow<List<SavedCard>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(card: SavedCard)
    @Query("DELETE FROM cards WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM cards WHERE favorite = 0") suspend fun clearHistory()
    @Query("UPDATE cards SET favorite = :favorite WHERE id = :id") suspend fun setFavorite(id: String, favorite: Boolean)
}

@Database(entities = [SavedCard::class], version = 2, exportSchema = false)
abstract class CardDatabase : RoomDatabase() {
    abstract fun cards(): CardDao
    companion object {
        @Volatile private var instance: CardDatabase? = null
        fun get(context: Context): CardDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, CardDatabase::class.java, "tahani_cards.db")
                .addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN senderFirst INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}

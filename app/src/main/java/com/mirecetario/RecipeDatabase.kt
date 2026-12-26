package com.mirecetario

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Ingredientes y pasos se guardan como texto, uno por línea; la cantidad se separa al mostrarlos. */
@Entity
data class Recipe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val url: String = "",
    val servings: String = "",
    val ingredients: String = "",
    val steps: String = "",
    @ColumnInfo(defaultValue = "") val folder: String = "",
)

@Dao
interface RecipeDao {
    @Query("SELECT * FROM Recipe ORDER BY title COLLATE LOCALIZED")
    fun all(): Flow<List<Recipe>>

    @Upsert
    suspend fun save(recipe: Recipe)

    @Query("UPDATE Recipe SET folder = :folder WHERE id IN (:ids)")
    suspend fun move(ids: List<Long>, folder: String)

    @Query("UPDATE Recipe SET folder = :to WHERE folder = :from")
    suspend fun renameFolder(from: String, to: String)

    @Delete
    suspend fun delete(recipe: Recipe)
}

@Database(entities = [Recipe::class], version = 2, exportSchema = false)
abstract class RecipeDatabase : RoomDatabase() {
    abstract fun recipes(): RecipeDao
}

val ADD_FOLDER = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Recipe ADD COLUMN folder TEXT NOT NULL DEFAULT ''")
    }
}

package com.mirecetario

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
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
)

@Dao
interface RecipeDao {
    @Query("SELECT * FROM Recipe ORDER BY title COLLATE LOCALIZED")
    fun all(): Flow<List<Recipe>>

    @Upsert
    suspend fun save(recipe: Recipe)

    @Delete
    suspend fun delete(recipe: Recipe)
}

@Database(entities = [Recipe::class], version = 1, exportSchema = false)
abstract class RecipeDatabase : RoomDatabase() {
    abstract fun recipes(): RecipeDao
}

package com.kam666.mealplanner.domain.usecase.backup

import androidx.room.withTransaction
import com.kam666.mealplanner.data.local.MealPlannerDatabase
import com.kam666.mealplanner.data.local.entity.IngredientEntity
import com.kam666.mealplanner.data.local.entity.MealPlanEntity
import com.kam666.mealplanner.data.local.entity.RecipeEntity
import com.kam666.mealplanner.data.local.entity.RecipeIngredientEntity
import kotlinx.serialization.json.Json
import javax.inject.Inject

class ImportBackupUseCase @Inject constructor(
    private val database: MealPlannerDatabase
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend operator fun invoke(jsonString: String): Int =
        restore(json.decodeFromString<BackupData>(jsonString))

    suspend fun restore(backup: BackupData): Int {
        database.clearAllTables()
        database.withTransaction { insertAll(backup) }
        return backup.recipes.size
    }

    private suspend fun insertAll(backup: BackupData) {
        backup.recipes.forEach { r ->
            database.recipeDao().insert(
                RecipeEntity(r.id, r.name, r.category, r.servings, r.imageUri, r.preparationTimeMinutes, r.preparationSteps)
            )
        }
        backup.ingredients.forEach { i ->
            database.ingredientDao().insert(
                IngredientEntity(i.id, i.name, i.unit, i.supermarketCategory)
            )
        }
        backup.recipeIngredients.forEach { l ->
            database.recipeIngredientDao().insert(
                RecipeIngredientEntity(l.recipeId, l.ingredientId, l.quantity)
            )
        }
        backup.mealPlans.forEach { m ->
            database.mealPlanDao().insert(
                MealPlanEntity(m.id, m.date, m.recipeId, m.peopleCount, m.mealType)
            )
        }
    }
}

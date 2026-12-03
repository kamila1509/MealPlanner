package com.kam666.mealplanner.domain.usecase.backup

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupDataTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun versionOneBackupWithoutMealPlansStillDecodes() {
        val v1 = """
            {"version":1,"exportDate":"2026-01-01",
             "recipes":[{"id":1,"name":"Tortilla","category":"LUNCH","servings":2}],
             "ingredients":[{"id":1,"name":"huevo","unit":"UNIT"}],
             "recipeIngredients":[{"recipeId":1,"ingredientId":1,"quantity":4.0}]}
        """.trimIndent()

        val backup = json.decodeFromString(BackupData.serializer(), v1)

        assertEquals(1, backup.recipes.size)
        assertTrue(backup.mealPlans.isEmpty())
        assertFalse(backup.isEmpty)
    }

    @Test
    fun mealPlansSurviveARoundTrip() {
        val original = BackupData(
            exportDate = "2026-12-03",
            recipes = listOf(RecipeBackup(1, "Tortilla", "LUNCH", 2)),
            ingredients = emptyList(),
            recipeIngredients = emptyList(),
            mealPlans = listOf(MealPlanBackup(id = 7, date = 20_000, recipeId = 1, peopleCount = 2, mealType = "LUNCH"))
        )

        val decoded = json.decodeFromString(
            BackupData.serializer(),
            Json.encodeToString(BackupData.serializer(), original)
        )

        assertEquals(original, decoded)
    }

    @Test
    fun backupWithNoDataIsEmpty() {
        val backup = BackupData(exportDate = "", recipes = emptyList(), ingredients = emptyList(), recipeIngredients = emptyList())
        assertTrue(backup.isEmpty)
    }
}

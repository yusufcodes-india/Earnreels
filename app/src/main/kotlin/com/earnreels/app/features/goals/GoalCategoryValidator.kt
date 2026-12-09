package com.earnreels.app.features.goals

import com.earnreels.app.domain.model.StudyGoalCategory

object GoalCategoryValidator {
    const val MAX_CUSTOM_CATEGORIES = 10
    const val MAX_CATEGORY_LENGTH = 24

    fun validateCustomCategoryInput(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return "Enter a category name"
        }
        if (trimmed.length > MAX_CATEGORY_LENGTH) {
            return "Max $MAX_CATEGORY_LENGTH characters"
        }
        val matchesDefault = StudyGoalCategory.DEFAULT_OPTIONS.any {
            it.displayName.equals(trimmed, ignoreCase = true) || it.name.equals(trimmed, ignoreCase = true)
        }
        if (matchesDefault || trimmed.equals("Custom", ignoreCase = true) || trimmed.equals("Custom...", ignoreCase = true)) {
            return "Already in default categories"
        }
        return null
    }

    fun validateCustomCategory(
        rawInput: String,
        existingCustomCategories: List<String>
    ): String? {
        validateCustomCategoryInput(rawInput)?.let { return it }
        val trimmed = rawInput.trim()
        val matchesCustom = existingCustomCategories.any { it.equals(trimmed, ignoreCase = true) }
        if (matchesCustom) {
            return "Category already exists"
        }
        if (existingCustomCategories.size >= MAX_CUSTOM_CATEGORIES) {
            return "Maximum $MAX_CUSTOM_CATEGORIES custom categories reached"
        }
        return null
    }
}

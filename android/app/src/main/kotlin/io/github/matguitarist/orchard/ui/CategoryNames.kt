package io.github.matguitarist.orchard.ui

import android.content.Context
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.Category

/** A category's name in the current language: the App Library's tiles and new folders (S-012, S-015). */
fun categoryName(category: Category, context: Context): String = context.getString(
    when (category) {
        Category.Utilities -> R.string.category_utilities
        Category.Productivity -> R.string.category_productivity
        Category.Social -> R.string.category_social
        Category.Creativity -> R.string.category_creativity
        Category.Entertainment -> R.string.category_entertainment
        Category.Reading -> R.string.category_reading
        Category.Shopping -> R.string.category_shopping
        Category.Health -> R.string.category_health
        Category.Travel -> R.string.category_travel
        Category.Games -> R.string.category_games
        Category.Other -> R.string.category_other
    },
)

package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.ObsessionRepository
import com.example.data.repository.V402Repository

/**
 * Lightweight, zero-dependency application container centralizing singleton access to
 * [AppDatabase], [UserPreferences], [V402Repository], and [ObsessionRepository].
 *
 * Replaces repeated inline `remember { AppDatabase.getInstance(...) }` and repository
 * construction scattered across Composables.
 */
class LifeOsContainer private constructor(appContext: Context) {
    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val preferences: UserPreferences = UserPreferences(appContext)
    val v402Repository: V402Repository = V402Repository(database, preferences)
    val obsessionRepository: ObsessionRepository = ObsessionRepository(database)

    companion object {
        @Volatile
        private var INSTANCE: LifeOsContainer? = null

        fun get(context: Context): LifeOsContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LifeOsContainer(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

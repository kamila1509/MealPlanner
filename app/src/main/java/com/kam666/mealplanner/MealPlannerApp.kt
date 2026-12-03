package com.kam666.mealplanner

import android.app.Application
import com.google.firebase.FirebaseApp
import com.kam666.mealplanner.appcheck.AppCheckInstaller
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MealPlannerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // initializeApp returns null when google-services.json is missing.
        if (FirebaseApp.initializeApp(this) != null) {
            AppCheckInstaller.install()
        }
    }
}

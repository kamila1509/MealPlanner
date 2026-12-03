package com.kam666.mealplanner

import android.app.Application
import com.google.firebase.FirebaseApp
import com.kam666.mealplanner.appcheck.AppCheckInstaller
import com.kam666.mealplanner.data.sync.CloudSyncManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MealPlannerApp : Application() {

    @Inject lateinit var cloudSyncManager: CloudSyncManager

    override fun onCreate() {
        super.onCreate()
        // initializeApp returns null when google-services.json is missing.
        if (FirebaseApp.initializeApp(this) != null) {
            AppCheckInstaller.install()
            cloudSyncManager.start()
        }
    }
}

package com.rupayflow.app

import android.app.Application
import com.rupayflow.app.data.local.RupayFlowDatabase
import com.rupayflow.app.data.preferences.UserPreferences
import com.rupayflow.app.data.repository.RupayFlowRepository
import com.rupayflow.app.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RupayFlowApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: RupayFlowDatabase
        private set
    lateinit var preferences: UserPreferences
        private set
    lateinit var repository: RupayFlowRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = RupayFlowDatabase.getInstance(this)
        preferences = UserPreferences(this)
        repository = RupayFlowRepository(this, database, preferences)
        NotificationHelper.createChannels(this)
        applicationScope.launch {
            repository.ensureInitialized()
        }
    }
}

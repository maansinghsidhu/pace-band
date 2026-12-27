package com.northfield.paceband

import android.app.Application
import com.northfield.paceband.data.RacePlanRepository
import com.northfield.paceband.data.local.PaceBandDatabase
import com.northfield.paceband.data.local.PreferencesRepository
import com.northfield.paceband.platform.CloudSyncRepository
import com.northfield.paceband.platform.CourseAiParser
import com.northfield.paceband.platform.EntitlementRepository
import com.northfield.paceband.platform.PlayBillingEntitlementRepository

class PaceBandApp : Application() {
    lateinit var database: PaceBandDatabase
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var racePlanRepository: RacePlanRepository
        private set
    lateinit var entitlementRepository: EntitlementRepository
        private set
    lateinit var courseAiParser: CourseAiParser
        private set
    lateinit var cloudSyncRepository: CloudSyncRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = PaceBandDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        racePlanRepository = RacePlanRepository(database.paceBandDao(), preferencesRepository)
        entitlementRepository = PlayBillingEntitlementRepository(this, preferencesRepository).also {
            it.start()
        }
        courseAiParser = CourseAiParser(this)
        cloudSyncRepository = CloudSyncRepository(this, racePlanRepository, preferencesRepository).also {
            it.refreshAuthState()
        }
    }
}

package com.rideos

import android.app.Application
import androidx.room.Room
import com.mappls.sdk.maps.Mappls
import com.mappls.sdk.services.account.MapplsAccountManager
import com.rideos.data.RideDatabase

class RideOSApp : Application() {

    companion object {
        lateinit var database: RideDatabase
        private const val API_KEY       = "80cb9f26ce1ed177736b033cd04ee518"
        private const val CLIENT_ID     = "96dHZVzsAuvjqBKkIzcwXyUcoC8M6KrIWXzU6LcAkz-sSeDLur_KJMAaRLb_sTk8ze7-HJS3q-h7CTXCEJgjqw=="
        private const val CLIENT_SECRET = "lrFxI-iSEg9wpV44679azT44C7hYAAYnBwznQuKODFx4EWqy3lkebQAMCbXLKtSfdBEFoUtrtq_JDau0spItncGc1Ps9IJIs"
    }

    override fun onCreate() {
        super.onCreate()

        MapplsAccountManager.getInstance().restAPIKey        = API_KEY
        MapplsAccountManager.getInstance().mapSDKKey         = API_KEY
        MapplsAccountManager.getInstance().atlasClientId     = CLIENT_ID
        MapplsAccountManager.getInstance().atlasClientSecret = CLIENT_SECRET
        Mappls.getInstance(applicationContext)

        database = Room.databaseBuilder(
            applicationContext,
            RideDatabase::class.java, "rideos-db"
        )
            // No migrations defined yet — when the schema changes, add proper
            // Migration objects via .addMigrations(...). For now, fall back to a
            // destructive recreate on downgrade so older debug builds don't crash.
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()
    }
}

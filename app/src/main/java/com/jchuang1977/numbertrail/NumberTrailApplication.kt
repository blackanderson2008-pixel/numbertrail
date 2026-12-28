package com.jchuang1977.numbertrail

import android.app.Application
import com.jchuang1977.numbertrail.data.ads.AdMobRewardedAdGateway
import com.jchuang1977.numbertrail.data.ads.RewardedAdGateway
import com.jchuang1977.numbertrail.data.audio.SynthesizedSoundEngine
import com.jchuang1977.numbertrail.data.local.AppPreferencesStore

class AppContainer(application: Application) {
    val preferencesStore = AppPreferencesStore(application.applicationContext)
    val soundEngine = SynthesizedSoundEngine()
    val rewardedAdGateway: RewardedAdGateway = AdMobRewardedAdGateway(application.applicationContext)
}

class NumberTrailApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

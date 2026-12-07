package site.mannysys.sofiareborn

import android.app.Application
import site.mannysys.sofiareborn.data.Api
import site.mannysys.sofiareborn.ui.SoundFx
import site.mannysys.sofiareborn.ui.Updater

class SofiaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Api.init(this)
        SoundFx.init(this)
        Updater.maybeNotify(this)
    }
}

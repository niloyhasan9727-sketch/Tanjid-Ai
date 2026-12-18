package com.example

import android.app.Application
import com.example.automation.DeviceActionExecutor
import com.example.data.repository.AiContentRepository
import com.example.data.repository.TanjidRepository

class AppContainer(private val app: Application) {
    val tanjidRepository: TanjidRepository by lazy {
        TanjidRepository(app.applicationContext)
    }

    val aiContentRepository: AiContentRepository by lazy {
        AiContentRepository()
    }

    val deviceActionExecutor: DeviceActionExecutor by lazy {
        DeviceActionExecutor(app.applicationContext, tanjidRepository)
    }
}

class TanjidApplication : Application() {
    val appContainer: AppContainer by lazy {
        AppContainer(this)
    }
}

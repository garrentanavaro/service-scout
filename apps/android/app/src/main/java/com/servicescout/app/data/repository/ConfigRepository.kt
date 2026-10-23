package com.servicescout.app.data.repository

import com.servicescout.app.data.remote.AppConfig
import com.servicescout.app.data.remote.ConfigApi
import javax.inject.Inject
import javax.inject.Singleton

/** The rules the app currently uses (fee, check fee, limits): the API's values once loaded, the defaults before. */
object RemoteConfig {
    @Volatile
    var current: AppConfig = AppConfig()
        internal set
}

@Singleton
class ConfigRepository @Inject constructor(private val api: ConfigApi) {
    /** Loads the rules from the API; on failure the last known values stay. */
    suspend fun refresh() {
        runCatching { api.get() }.onSuccess { RemoteConfig.current = it }
    }
}

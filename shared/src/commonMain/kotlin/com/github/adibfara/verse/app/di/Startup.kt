package com.github.adibfara.verse.app.di

import com.github.adibfara.verse.app.ExternalOpenRequests
import com.github.adibfara.verse.app.StartupPreloader
import com.github.adibfara.verse.core.persistence.SettingsStore
import com.github.adibfara.verse.core.persistence.WorkspaceSessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

class AppLifecycleFlusher {

    private val hooks = MutableStateFlow<Map<String, suspend () -> Unit>>(emptyMap())

    fun register(key: String, hook: suspend () -> Unit) {
        hooks.update { it + (key to hook) }
    }

    fun unregister(key: String) {
        hooks.update { it - key }
    }

    suspend fun flushAll() {
        hooks.value.values.forEach { hook ->
            runCatching { hook() }
        }
    }
}

fun initializeDependencies() {
    if (GlobalContext.getOrNull() != null) return
    startKoin { modules(appModule) }
}

fun externalOpenRequests(): ExternalOpenRequests = GlobalContext.get().get()

fun startupPreloader(): StartupPreloader = GlobalContext.get().get()

suspend fun flushApplicationState() {
    val koin = GlobalContext.getOrNull() ?: return
    runCatching { koin.get<AppLifecycleFlusher>().flushAll() }
    runCatching { koin.get<WorkspaceSessionRepository>().flush() }
    runCatching { koin.get<SettingsStore>().flush() }
}

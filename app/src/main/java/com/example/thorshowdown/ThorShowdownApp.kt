package com.example.thorshowdown

import android.app.Application
import android.os.Build
import com.example.thorshowdown.data.ShowdownRepository
import com.example.thorshowdown.data.diagnostics.CrashRecorder
import com.example.thorshowdown.data.diagnostics.DiagnosticEvent
import com.example.thorshowdown.data.diagnostics.FileDiagnosticLog
import com.example.thorshowdown.data.diagnostics.LogHeader
import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.data.local.StorageResets
import com.example.thorshowdown.data.moves.AssetMoveDex
import com.example.thorshowdown.data.names.AssetAbilityDex
import com.example.thorshowdown.data.names.AssetItemDex
import com.example.thorshowdown.data.types.AssetTypeDex
import com.example.thorshowdown.showdown.DefaultShowdownClient
import com.example.thorshowdown.showdown.ShowdownConfig
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds app-lifetime objects so they outlive any Activity. */
class ThorShowdownApp : Application() {
    /** Lives as long as the process; the Showdown connection runs here. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val config = ShowdownConfig()

    /** Damaged files, passed from the stores that replace them to the [LocalDataSource] that reports them. */
    private val storageResets = StorageResets()

    /** Created here rather than in the [AppContainer]: crashes are recorded before a container is chosen. */
    private val diagnosticLog by lazy {
        FileDiagnosticLog(filesDir.resolve(DIAGNOSTICS_DIRECTORY), cacheDir.resolve(SHARED_LOG_DIRECTORY), logHeader())
    }

    private val graph = AppGraph { DefaultAppContainer(this, config, storageResets) }

    /** Bundled move data, loaded in the background at first use. */
    val moveDex by lazy { AssetMoveDex(assets, applicationScope) }

    /** Bundled item and ability names, loaded in the background at first use. */
    val itemDex by lazy { AssetItemDex(assets, applicationScope) }
    val abilityDex by lazy { AssetAbilityDex(assets, applicationScope) }

    /** Bundled type charts and species types, loaded in the background at first use. */
    val typeDex by lazy { AssetTypeDex(assets, applicationScope) }

    val repository by lazy {
        val container = graph.container
        val client = DefaultShowdownClient(config, container.transport, container.loginApi, applicationScope)
        ShowdownRepository(
            client,
            LocalDataSource(container.credentialStore, container.formatPreferences, container.teamStore, storageResets),
            container.webSession,
            TeamImporter.create(container.pasteFetcher),
            applicationScope,
            diagnostics = diagnosticLog,
        )
    }

    override fun onCreate() {
        super.onCreate()
        CrashRecorder.install(diagnosticLog)
        diagnosticLog.record(DiagnosticEvent.AppStarted)
        if (isDebuggable()) ProtocolTrace.install()
    }

    /**
     * Replaces the network and device storage, for workflow tests. Must be called before
     * anything uses the repository (that is, before the Activity starts); throws otherwise.
     */
    fun installContainer(container: AppContainer) {
        graph.install(container)
    }

    private fun logHeader() =
        LogHeader(
            appVersion = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty(),
            debuggable = isDebuggable(),
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
        )

    private companion object {
        /** In the app's private files; excluded from backups (see res/xml). */
        const val DIAGNOSTICS_DIRECTORY = "diagnostics"

        /** In the cache; the only folder the app's FileProvider can share (see res/xml/shared_files.xml). */
        const val SHARED_LOG_DIRECTORY = "shared-log"
    }
}

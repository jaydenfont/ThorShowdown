package com.example.thorshowdown

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.thorshowdown.data.local.CredentialStore
import com.example.thorshowdown.data.local.DataStoreFormatPreferences
import com.example.thorshowdown.data.local.DataStoreTeamStore
import com.example.thorshowdown.data.local.FormatPreferences
import com.example.thorshowdown.data.local.KeystoreCredentialStore
import com.example.thorshowdown.data.local.StorageResets
import com.example.thorshowdown.data.local.StoreKind
import com.example.thorshowdown.data.local.TeamStore
import com.example.thorshowdown.data.local.resettingDataStore
import com.example.thorshowdown.data.web.CookieManagerWebSession
import com.example.thorshowdown.data.web.WebSession
import com.example.thorshowdown.showdown.LoginApi
import com.example.thorshowdown.showdown.OkHttpLoginApi
import com.example.thorshowdown.showdown.OkHttpTransport
import com.example.thorshowdown.showdown.ShowdownConfig
import com.example.thorshowdown.showdown.Transport
import com.example.thorshowdown.teams.OkHttpPasteFetcher
import com.example.thorshowdown.teams.PasteFetcher

/** DataStore file holding the saved login; excluded from backups (see res/xml). */
private const val CREDENTIALS_STORE_NAME = "credentials"

/** DataStore file holding the recently picked formats. */
private const val FORMATS_STORE_NAME = "formats"

/** DataStore file holding the saved teams. */
private const val TEAMS_STORE_NAME = "teams"

/**
 * What the network and the device provide to the app. Everything above these (client,
 * repository, ViewModel, UI) is real in every build; workflow tests swap only these.
 */
interface AppContainer {
    val transport: Transport
    val loginApi: LoginApi
    val credentialStore: CredentialStore
    val formatPreferences: FormatPreferences
    val teamStore: TeamStore
    val pasteFetcher: PasteFetcher
    val webSession: WebSession
}

/**
 * The real network and device storage. Create one per process: DataStore allows one instance per file.
 * A damaged file starts empty again, and is marked in [resets].
 */
class DefaultAppContainer(
    context: Context,
    config: ShowdownConfig,
    resets: StorageResets,
) : AppContainer {
    override val transport: Transport = OkHttpTransport(config)
    override val loginApi: LoginApi = OkHttpLoginApi(config)
    override val credentialStore: CredentialStore =
        KeystoreCredentialStore(context.dataStore(CREDENTIALS_STORE_NAME, StoreKind.Login, resets))
    override val formatPreferences: FormatPreferences =
        DataStoreFormatPreferences(context.dataStore(FORMATS_STORE_NAME, StoreKind.Formats, resets))
    override val teamStore: TeamStore =
        DataStoreTeamStore(context.dataStore(TEAMS_STORE_NAME, StoreKind.Teams, resets))
    override val pasteFetcher: PasteFetcher = OkHttpPasteFetcher(userAgent = config.userAgent)
    override val webSession: WebSession = CookieManagerWebSession()
}

/** The DataStore file [name], where `preferencesDataStore` has always kept it, so existing data is found. */
private fun Context.dataStore(
    name: String,
    store: StoreKind,
    resets: StorageResets,
): DataStore<Preferences> = resettingDataStore(preferencesDataStoreFile(name), onReset = { resets.mark(store, it) })

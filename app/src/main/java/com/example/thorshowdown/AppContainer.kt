package com.example.thorshowdown

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.thorshowdown.data.local.CredentialStore
import com.example.thorshowdown.data.local.DataStoreFormatPreferences
import com.example.thorshowdown.data.local.DataStoreTeamStore
import com.example.thorshowdown.data.local.FormatPreferences
import com.example.thorshowdown.data.local.KeystoreCredentialStore
import com.example.thorshowdown.data.local.TeamStore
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

private val Context.credentialsDataStore: DataStore<Preferences> by preferencesDataStore(CREDENTIALS_STORE_NAME)

/** DataStore file holding the recently picked formats. */
private const val FORMATS_STORE_NAME = "formats"

private val Context.formatsDataStore: DataStore<Preferences> by preferencesDataStore(FORMATS_STORE_NAME)

/** DataStore file holding the saved teams. */
private const val TEAMS_STORE_NAME = "teams"

private val Context.teamsDataStore: DataStore<Preferences> by preferencesDataStore(TEAMS_STORE_NAME)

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

/** The real network and device storage. */
class DefaultAppContainer(
    context: Context,
    config: ShowdownConfig,
) : AppContainer {
    override val transport: Transport = OkHttpTransport(config)
    override val loginApi: LoginApi = OkHttpLoginApi(config)
    override val credentialStore: CredentialStore = KeystoreCredentialStore(context.credentialsDataStore)
    override val formatPreferences: FormatPreferences = DataStoreFormatPreferences(context.formatsDataStore)
    override val teamStore: TeamStore = DataStoreTeamStore(context.teamsDataStore)
    override val pasteFetcher: PasteFetcher = OkHttpPasteFetcher(userAgent = config.userAgent)
    override val webSession: WebSession = CookieManagerWebSession()
}

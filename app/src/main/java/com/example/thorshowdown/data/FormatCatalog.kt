package com.example.thorshowdown.data

import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.ShowdownEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import java.util.logging.Logger

/**
 * The ladder formats to pick from. [formats] is the server's searchable catalogue in its order, null
 * until it arrives. [selected] is the format a search uses; [recent] are the last picks still in the
 * catalogue, most recent first.
 */
data class FormatsState(
    val formats: List<FormatInfo>? = null,
    val selected: FormatInfo? = null,
    val recent: List<FormatInfo> = emptyList(),
)

/**
 * Keeps the server's format catalogue and the user's pick. The pick is the most recent playable
 * format the user chose, saved through [local]; without one it's Random Battle.
 */
class FormatCatalog(
    private val local: LocalDataSource,
) {
    /** What the state is built from: the raw catalogue and the saved IDs, even ones not in it. */
    private data class Inputs(
        val catalogue: List<FormatInfo>? = null,
        val recentIds: List<String> = emptyList(),
    )

    private val inputs = MutableStateFlow(Inputs())
    private val _state = MutableStateFlow(FormatsState())
    val state: StateFlow<FormatsState> = _state.asStateFlow()

    /** Takes the catalogue from `|formats|`. It's kept across disconnects; the server resends it on connect. */
    fun handle(event: ShowdownEvent) {
        if (event !is ShowdownEvent.Formats) return
        inputs.update { it.copy(catalogue = event.formats.filter(FormatInfo::searchable)) }
        publish()
    }

    /** Reads the saved picks. */
    suspend fun load() {
        val saved = local.recentFormatIds()
        inputs.update { it.copy(recentIds = saved) }
        publish()
    }

    /** The catalogued format with [id], or null. */
    fun find(id: String): FormatInfo? = inputs.value.catalogue?.firstOrNull { it.id == id }

    /** Picks format [id] and saves it first among the recent picks. Ignored unless it's catalogued and playable. */
    suspend fun select(id: String) {
        val format = find(id)
        if (format == null || format.support() != FormatSupport.Playable) {
            logger.warning { "Ignoring pick of format '$id': ${format?.support() ?: "not in the catalogue"}" }
            return
        }
        val updated = inputs.updateAndGet { it.copy(recentIds = (listOf(id) + (it.recentIds - id)).take(MAX_RECENT)) }
        publish()
        local.saveRecentFormatIds(updated.recentIds)
    }

    private fun publish() {
        _state.value = stateOf(inputs.value)
    }

    private fun stateOf(inputs: Inputs): FormatsState {
        val catalogue = inputs.catalogue ?: return FormatsState()
        val byId = catalogue.associateBy(FormatInfo::id)
        val recent = inputs.recentIds.mapNotNull(byId::get).filter { it.support() == FormatSupport.Playable }
        val selected = recent.firstOrNull() ?: byId[DEFAULT_FORMAT_ID] ?: catalogue.firstOrNull { it.support() == FormatSupport.Playable }
        return FormatsState(formats = catalogue, selected = selected, recent = recent)
    }

    private companion object {
        val logger: Logger = Logger.getLogger(FormatCatalog::class.java.name)
        const val DEFAULT_FORMAT_ID = "gen9randombattle"
        const val MAX_RECENT = 3
    }
}

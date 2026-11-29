package com.example.thorshowdown.fakes

import com.example.thorshowdown.data.names.AbilityDex
import com.example.thorshowdown.data.names.ItemDex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** An [ItemDex] holding exactly [names], already loaded. */
class FakeItemDex(
    names: Map<String, String> = emptyMap(),
) : ItemDex {
    override val names: StateFlow<Map<String, String>> = MutableStateFlow(names)
}

/** An [AbilityDex] holding exactly [names], already loaded. */
class FakeAbilityDex(
    names: Map<String, String> = emptyMap(),
) : AbilityDex {
    override val names: StateFlow<Map<String, String>> = MutableStateFlow(names)
}

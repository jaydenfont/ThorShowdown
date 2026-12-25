package com.example.thorshowdown.fakes

import com.example.thorshowdown.data.types.TypeData
import com.example.thorshowdown.data.types.TypeDex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A [TypeDex] holding exactly [types], already loaded. */
class FakeTypeDex(
    types: TypeData = TypeData.EMPTY,
) : TypeDex {
    override val types: StateFlow<TypeData> = MutableStateFlow(types)
}

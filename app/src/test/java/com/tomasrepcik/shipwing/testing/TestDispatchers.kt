package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.DispatchersProvider
import kotlinx.coroutines.CoroutineDispatcher

class TestDispatchers(override val io: CoroutineDispatcher) : DispatchersProvider {
    override val default = io
}

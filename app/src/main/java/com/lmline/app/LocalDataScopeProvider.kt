package com.lmline.app

/**
 * Supplies the namespace for local data operations.
 * A future authenticated session provider may replace the device-local default.
 */
fun interface LocalDataScopeProvider {
    fun currentScopeId(): String

    /** Emits the active namespace; static providers keep their original behavior. */
    fun observeScopeId(): kotlinx.coroutines.flow.Flow<String> =
        kotlinx.coroutines.flow.flowOf(currentScopeId())
}

object DeviceLocalDataScopeProvider : LocalDataScopeProvider {
    override fun currentScopeId(): String = LocalDataScope.DEVICE_LOCAL
}

package io.github.kotaooka.lyricz.ui

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SharedViewModels(private val scope: CoroutineScope, private val keepMs: Long = 5_000) : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    private var users = 0
    private var clearing: Job? = null

    fun acquire() {
        users++
        clearing?.cancel()
        clearing = null
    }

    fun release() {
        users = (users - 1).coerceAtLeast(0)
        if (users > 0) return
        clearing?.cancel()
        clearing = scope.launch {
            delay(keepMs)
            if (users == 0) viewModelStore.clear()
        }
    }
}

package io.github.kotaooka.lyricz.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SharedViewModelsTest {
    class Probe : ViewModel() {
        var cleared = false
        override fun onCleared() {
            cleared = true
        }
    }

    private val scope = TestScope(StandardTestDispatcher())
    private val shared = SharedViewModels(scope)
    private val factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = Probe() as T
    }
    private fun probe() = ViewModelProvider(shared, factory)[Probe::class.java]

    @Test
    fun `使う画面があいだは同じものを渡し全部閉じて少し経つと捨てる`() {
        shared.acquire()
        val first = probe()
        shared.acquire()
        shared.release()
        scope.advanceTimeBy(10_000)
        scope.runCurrent()
        assertSame(first, probe())
        shared.release()
        scope.advanceTimeBy(4_000)
        scope.runCurrent()
        assertFalse(first.cleared)
        scope.advanceTimeBy(2_000)
        scope.runCurrent()
        assertTrue(first.cleared)
    }

    @Test
    fun `閉じてすぐ開き直したときは捨てない`() {
        shared.acquire()
        val first = probe()
        shared.release()
        scope.advanceTimeBy(1_000)
        shared.acquire()
        scope.advanceTimeBy(10_000)
        scope.runCurrent()
        assertFalse(first.cleared)
        assertSame(first, probe())
    }
}

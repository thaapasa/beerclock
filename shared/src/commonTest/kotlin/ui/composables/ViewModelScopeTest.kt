package fi.tuska.beerclock.ui.composables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ViewModelScopeTest {

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @BeforeTest
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @AfterTest
    fun teardown() {
        Dispatchers.resetMain()
    }

    /**
     * Regression test for BUG-03: a failing child coroutine must not cancel
     * the whole ViewModel scope (previously a plain Job meant one DB error
     * silently killed e.g. the periodic BAC refresh loop). The launch helper
     * also logs the failure instead of crashing the app.
     */
    @Test
    fun childFailureDoesNotKillTheScope() {
        val vm = object : ViewModel() {}
        vm.launch { throw RuntimeException("boom") }

        var ran = false
        vm.launch { ran = true }
        assertTrue(ran, "scope must stay usable after a child failure")
        vm.viewModelScope.cancel()
    }

    @Test
    fun cancelledScopeRunsNoNewCoroutines() {
        val vm = object : ViewModel() {}
        vm.viewModelScope.cancel()
        var ran = false
        vm.launch { ran = true }
        assertFalse(ran, "cancelled scope must not run new coroutines")
    }
}

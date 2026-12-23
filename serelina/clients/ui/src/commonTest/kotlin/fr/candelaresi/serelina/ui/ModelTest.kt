package fr.candelaresi.serelina.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext

/** La base des tests d'un `ViewModel` : son `viewModelScope` a besoin d'un fil principal. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ModelTest {
    @BeforeTest
    fun installMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun removeMain() = Dispatchers.resetMain()

    /** Ktor peut finir une réponse sur un autre fil : on attend pour de vrai. */
    protected suspend fun await(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        var left = 500
        while (!condition()) {
            check(left-- > 0) { "Jamais arrivé" }
            delay(10)
        }
    }

    /**
     * Attend que [model] ait fini ses appels : un test qui le laisserait travailler ferait échouer le suivant. [loops] : ses
     * boucles sans fin, comme celles d'une `LiveResource`.
     */
    protected suspend fun awaitIdle(model: ViewModel, loops: Int) =
        await { model.viewModelScope.coroutineContext.job.children.count() == loops }
}

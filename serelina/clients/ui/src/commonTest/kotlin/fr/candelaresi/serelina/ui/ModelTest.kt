package fr.candelaresi.serelina.ui

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
}

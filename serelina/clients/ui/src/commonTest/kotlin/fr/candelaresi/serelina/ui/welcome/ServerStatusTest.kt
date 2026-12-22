package fr.candelaresi.serelina.ui.welcome

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ServerStatusTest {
    @Test
    fun le_serveur_repond() = runTest {
        assertEquals(ServerStatus.Reachable("1.2.3"), checkServer { "1.2.3" })
    }

    @Test
    fun une_panne_devient_injoignable_meme_sous_forme_d_Error() = runTest {
        assertEquals(ServerStatus.Unreachable, checkServer { throw IllegalStateException("panne") })
        assertEquals(ServerStatus.Unreachable, checkServer { throw Error("Failed to fetch") })
    }

    @Test
    fun une_annulation_n_est_pas_une_panne() = runTest {
        assertFailsWith<CancellationException> { checkServer { throw CancellationException("écran fermé") } }
    }
}

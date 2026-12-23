package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.Sending

/** Un envoi qui aboutit toujours, tout de suite. */
internal abstract class SampleSending<T> : Sending<T> {
    override val sending = false
    override val problem: ApiProblem? = null
    override var done by mutableStateOf<T?>(null)
        protected set

    override fun consumeDone() {
        done = null
    }

    override fun opened(sheet: String) = consumeDone()

    override fun closed(sheet: String) = Unit
}

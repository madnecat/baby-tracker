package fr.candelaresi.serelina.ui.trends

import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.trends_30_days
import fr.candelaresi.serelina.ui.resources.trends_3_months
import fr.candelaresi.serelina.ui.resources.trends_7_days
import org.jetbrains.compose.resources.StringResource

/** Les périodes glissantes : elles finissent aujourd'hui, à la différence du calendrier du Journal. [code] : la valeur de l'API. */
internal enum class TrendPeriod(val code: String, val label: StringResource) {
    Week("7d", Res.string.trends_7_days),
    Month("30d", Res.string.trends_30_days),
    Quarter("3m", Res.string.trends_3_months),
}

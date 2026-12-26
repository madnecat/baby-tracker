package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.freezer.stock.FreezerSession
import fr.candelaresi.serelina.ui.freezer.stock.StockView
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.ListDetail
import fr.candelaresi.serelina.ui.navigation.LocalBesideDetail
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.household_freezer
import fr.candelaresi.serelina.ui.resources.household_people
import fr.candelaresi.serelina.ui.resources.household_pick
import fr.candelaresi.serelina.ui.resources.tab_household
import org.jetbrains.compose.resources.stringResource

/** Les deux vues du Foyer. */
internal enum class HouseholdView { People, Freezer }



/** Le Foyer (planches H5.1, H5.9 et H10.5 à H10.7) : les personnes, ou le congélateur. */
@Composable
internal fun HouseholdScreen(navigator: Navigator, people: People, session: HouseholdSession, freezer: FreezerSession, view: HouseholdView, onView: (HouseholdView) -> Unit, onAddChild: () -> Unit) =
    AppScreen(stringResource(Res.string.tab_household), householdOverline(people)) {
        val switch = @Composable {
            SegmentedControl(
                listOf(stringResource(Res.string.household_people), stringResource(Res.string.household_freezer)),
                view.ordinal,
                {
                    // La fiche ouverte à côté de la liste n'a pas de place à côté du congélateur.
                    navigator.show(Tab.Household)
                    onView(HouseholdView.entries[it])
                },
                Modifier.fillMaxWidth(),
                fill = true,
            )
        }
        when (view) {
            HouseholdView.People -> ListDetail(placeholder = { Card(Modifier.fillMaxWidth()) { CardHint(stringResource(Res.string.household_pick)) } }) {
                ScrollingColumn {
                    switch()
                    ChildrenCard(navigator, people, onAddChild)
                    MembersCard(navigator, people, session)
                }
            }
            HouseholdView.Freezer -> StockView(navigator, freezer, canManage = true, top = switch)
        }
    }

/** Cette fiche est ouverte, à côté de la liste. */
@Composable
internal fun Navigator.isBeside(screen: Screen) = LocalBesideDetail.current && screen in stack(Tab.Household)

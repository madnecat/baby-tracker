package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.contract.AdminActionsResponse
import fr.candelaresi.serelina.contract.AdminHouseholdsResponse
import fr.candelaresi.serelina.contract.AdminOverviewResponse
import fr.candelaresi.serelina.contract.AdminServerResponse
import fr.candelaresi.serelina.domain.admin.HouseholdsOverview
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.countAccounts
import fr.candelaresi.serelina.persistence.admin.databaseSizeBytes
import fr.candelaresi.serelina.persistence.admin.latestBackup
import fr.candelaresi.serelina.persistence.admin.listAdminActions
import fr.candelaresi.serelina.persistence.admin.listHouseholdCounts
import java.time.Clock
import java.time.Instant

/** Ce que l'administration lit (B-114, H10.17 à H10.19) : des comptages, l'état du serveur, le journal des actions. */
class AdminStatsService(private val database: Database, private val version: String, private val clock: Clock) {
    fun overview(): AdminOverviewResponse {
        val now = Instant.now(clock)
        return database.central {
            val overview = HouseholdsOverview.of(listHouseholdCounts(), now)
            AdminOverviewResponse(
                households = overview.households,
                householdsThisMonth = overview.newThisMonth,
                householdsActiveLast7Days = overview.activeLast7Days,
                accounts = countAccounts(now).verified,
                caregivers = overview.caregivers,
                databaseBytes = databaseSizeBytes(),
            )
        }
    }

    fun households(): AdminHouseholdsResponse =
        AdminHouseholdsResponse(database.central { listHouseholdCounts() }.map { it.toResponse() })

    fun server(): AdminServerResponse = database.central {
        val accounts = countAccounts(Instant.now(clock))
        AdminServerResponse(
            version = version,
            lastBackup = latestBackup()?.toResponse(),
            lastSuccessfulBackup = latestBackup(onlySucceeded = true)?.toResponse(),
            unverifiedAccounts = accounts.unverified,
            unverifiedAccountsExpired = accounts.unverifiedExpired,
        )
    }

    fun actions(): AdminActionsResponse =
        AdminActionsResponse(database.central { listAdminActions(ACTIONS_MAX) }.map { it.toResponse() })

    private companion object {
        /** Quelques actions par an (base-de-donnees.md) : pas de pagination. */
        const val ACTIONS_MAX = 200
    }
}

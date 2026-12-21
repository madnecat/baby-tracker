package fr.candelaresi.serelina.app.account

import fr.candelaresi.serelina.app.account.AccountDeletion.deleteAccountAndSettleHousehold
import fr.candelaresi.serelina.app.auth.PasswordService
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.contract.DeleteAccountRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.Database
import java.time.Clock
import java.time.Instant

/**
 * `POST /me/delete` (B-113, H6.11) : immédiat et définitif, confirmé par le mot de passe. Le retrait du
 * consentement santé passe aussi par ici, après l'export (base-de-donnees.md). Ce qui part : [AccountDeletion].
 */
class AccountDeletionService(
    private val database: Database,
    private val passwords: PasswordService,
    private val clock: Clock,
) {
    fun deleteOwn(accountId: AccountId, request: DeleteAccountRequest) {
        passwords.confirmPassword(accountId, request.password, "password")
        // Déjà supprimé par une autre demande au même moment : rien à noter, la réponse est la même.
        val deleted = database.central { deleteAccountAndSettleHousehold(accountId, Instant.now(clock)) } ?: return
        withAccount(accountId) {
            AppLog.info(LogEvent.ACCOUNT_DELETED)
            deleted.endedHousehold?.let { AppLog.info(LogEvent.HOUSEHOLD_DELETED, LogField.HOUSEHOLD_ID to it.value) }
        }
    }
}

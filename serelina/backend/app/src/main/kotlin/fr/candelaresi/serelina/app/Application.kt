package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.app.account.AccountDeletionService
import fr.candelaresi.serelina.app.account.ProfileService
import fr.candelaresi.serelina.app.account.accountSettingsRoutes
import fr.candelaresi.serelina.app.admin.AdminAccess
import fr.candelaresi.serelina.app.admin.AdminAccountService
import fr.candelaresi.serelina.app.admin.AdminStatsService
import fr.candelaresi.serelina.app.admin.adminAccountRoutes
import fr.candelaresi.serelina.app.admin.adminStatsRoutes
import fr.candelaresi.serelina.app.announcement.AnnouncementService
import fr.candelaresi.serelina.app.announcement.announcementRoutes
import fr.candelaresi.serelina.app.display.DisplayPreferencesService
import fr.candelaresi.serelina.app.display.displayPreferencesRoutes
import fr.candelaresi.serelina.app.export.ExportService
import fr.candelaresi.serelina.app.export.exportRoutes
import fr.candelaresi.serelina.app.journal.JournalService
import fr.candelaresi.serelina.app.journal.journalRoutes
import fr.candelaresi.serelina.app.today.TodayService
import fr.candelaresi.serelina.app.today.todayRoutes
import fr.candelaresi.serelina.app.trends.TrendsService
import fr.candelaresi.serelina.app.trends.trendsRoutes
import fr.candelaresi.serelina.app.auth.AttemptKeys
import fr.candelaresi.serelina.app.auth.AttemptLimiter
import fr.candelaresi.serelina.app.auth.ClientAddress
import fr.candelaresi.serelina.app.auth.MeService
import fr.candelaresi.serelina.app.auth.PasswordHasher
import fr.candelaresi.serelina.app.auth.PasswordResetService
import fr.candelaresi.serelina.app.auth.PasswordService
import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.SignupService
import fr.candelaresi.serelina.app.auth.authRoutes
import fr.candelaresi.serelina.app.auth.meRoutes
import fr.candelaresi.serelina.app.auth.passwordResetRoutes
import fr.candelaresi.serelina.app.contraction.ContractionService
import fr.candelaresi.serelina.app.contraction.contractionRoutes
import fr.candelaresi.serelina.app.event.EventService
import fr.candelaresi.serelina.app.event.TimerService
import fr.candelaresi.serelina.app.event.eventRoutes
import fr.candelaresi.serelina.app.freezer.FreezerService
import fr.candelaresi.serelina.app.freezer.freezerRoutes
import fr.candelaresi.serelina.app.growth.GrowthService
import fr.candelaresi.serelina.app.growth.growthRoutes
import fr.candelaresi.serelina.app.health.ReadinessCheck
import fr.candelaresi.serelina.app.health.ShutdownState
import fr.candelaresi.serelina.app.health.healthRoutes
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.HouseholdService
import fr.candelaresi.serelina.app.household.InvitationLinks
import fr.candelaresi.serelina.app.household.InvitationService
import fr.candelaresi.serelina.app.household.JoinService
import fr.candelaresi.serelina.app.household.MemberService
import fr.candelaresi.serelina.app.household.householdRoutes
import fr.candelaresi.serelina.app.household.invitationRoutes
import fr.candelaresi.serelina.app.http.apiDocs
import fr.candelaresi.serelina.app.http.installErrorHandling
import fr.candelaresi.serelina.app.http.installRequestLogging
import fr.candelaresi.serelina.app.http.installRequestProtection
import fr.candelaresi.serelina.app.http.versionRoutes
import fr.candelaresi.serelina.app.live.LiveHub
import fr.candelaresi.serelina.app.live.LiveService
import fr.candelaresi.serelina.app.live.liveRoutes
import fr.candelaresi.serelina.app.mail.TransactionalEmails
import fr.candelaresi.serelina.app.medication.MedicationService
import fr.candelaresi.serelina.app.medication.medicationRoutes
import fr.candelaresi.serelina.app.person.ChildService
import fr.candelaresi.serelina.app.person.FeatureService
import fr.candelaresi.serelina.app.person.personRoutes
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.live.LiveListener
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.application.install
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.localPort
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Ce dont l'app a besoin, fourni de l'extérieur : en prod par main(), dans les tests par le test. */
class AppDependencies(
    val version: String,
    val httpPort: Int,
    val healthPort: Int,
    val webOrigin: String,
    val readiness: ReadinessCheck,
    /** Les e-mails de confirmation et de mot de passe oublié (B-115), utilisés par B-103 et B-104. */
    val emails: TransactionalEmails,
    /** La base, avec le compte applicatif (B-102). */
    val database: Database,
    /** La clé secrète des compteurs de tentatives (`attemptsKey` des options, B-103). */
    val attemptsKey: ByteArray,
    /** Les relais dont on croit `CF-Connecting-IP` (`trustedProxies` des options). */
    val trustedProxies: List<String> = emptyList(),
    /** La page `/docs` (`apiDocs` des options). */
    val apiDocs: Boolean = false,
    /** Argon2id ; les tests le règlent plus léger. */
    val passwordHasher: PasswordHasher = PasswordHasher(),
    val shutdown: ShutdownState = ShutdownState(),
    val clock: Clock = Clock.systemUTC(),
    /** Le temps réel revérifie les droits d'une connexion ouverte au moins à ce rythme (B-107). */
    val liveRecheck: Duration = 60.seconds,
)

/** Le module Ktor de Serelina : plugins puis routes. */
fun Application.serelina(deps: AppDependencies) {
    install(CallId) {
        // Toujours tiré au hasard : un X-Request-Id envoyé par le client est ignoré (logs.md).
        generate { UUID.randomUUID().toString() }
        replyToHeader(ApiHeaders.REQUEST_ID)
    }
    installRequestLogging(deps.version)
    installErrorHandling()
    installRequestProtection(deps.webOrigin)
    install(ContentNegotiation) {
        json(ApiJson)
    }
    // Le temps réel (B-107). Un ping toutes les 30 s garde la connexion ouverte à travers le tunnel Cloudflare ;
    // l'app n'envoie rien d'utile, d'où des messages minuscules.
    install(WebSockets) {
        pingPeriod = 30.seconds
        timeout = 60.seconds
        maxFrameSize = 1_024
    }

    // Les services de comptes et de connexion, câblés à la main (pas de conteneur d'injection).
    val limiter = AttemptLimiter(deps.database, AttemptKeys(deps.attemptsKey), deps.clock)
    val me = MeService(deps.database)
    val sessions = SessionService(deps.database, deps.passwordHasher, limiter, deps.clock)
    val signup = SignupService(deps.database, deps.emails, deps.passwordHasher, limiter, sessions, deps.clock)
    val passwords = PasswordService(deps.database, deps.passwordHasher, limiter, deps.clock)
    val passwordReset = PasswordResetService(deps.database, deps.emails, deps.passwordHasher, limiter, sessions, deps.clock)
    val clientAddress = ClientAddress(deps.trustedProxies)
    // Le foyer, ses membres et ses invitations (B-105).
    val access = HouseholdAccess(deps.database)
    val households = HouseholdService(access, deps.clock)
    val members = MemberService(deps.database, access, deps.clock)
    val invitations = InvitationService(deps.database, access, InvitationLinks(deps.webOrigin), deps.clock)
    val joins = JoinService(deps.database, limiter, deps.clock)
    // Les enfants et les fonctions à la carte (B-106).
    val children = ChildService(access, deps.clock)
    val features = FeatureService(access, deps.clock)
    // Les saisies, les minuteurs et le temps réel (B-107).
    val events = EventService(access, deps.clock)
    val medications = MedicationService(access, deps.clock)
    val timers = TimerService(access, deps.clock)
    // La croissance (B-109).
    val growth = GrowthService(access, deps.clock)
    val freezer = FreezerService(access, deps.clock)
    // Les contractions (B-111).
    val contractions = ContractionService(access, deps.clock)
    val today = TodayService(access, deps.clock)
    val trends = TrendsService(access, deps.clock)
    val journal = JournalService(access, deps.clock)
    val displayPreferences = DisplayPreferencesService(access, deps.clock)
    // Les réglages, l'export et la suppression du compte (B-113).
    val profiles = ProfileService(deps.database, deps.clock)
    val deletions = AccountDeletionService(deps.database, passwords, deps.clock)
    val exports = ExportService(access, limiter, deps.clock)
    // L'administration et l'annonce (B-114).
    val adminAccess = AdminAccess(deps.database, sessions, passwords)
    val adminAccounts = AdminAccountService(deps.database, adminAccess, deps.clock)
    val adminStats = AdminStatsService(deps.database, deps.version, deps.clock)
    val announcements = AnnouncementService(deps.database, deps.clock)
    val live = LiveService(sessions, access, deps.webOrigin)
    val hub = LiveHub(LiveListener(deps.database))
    hub.start()
    monitor.subscribe(ApplicationStopping) { hub.stop() }

    routing {
        healthRoutes(deps.healthPort, deps.readiness, deps.shutdown)
        localPort(deps.httpPort) {
            versionRoutes(deps.version, deps.clock)
            authRoutes(signup, sessions, me, clientAddress)
            passwordResetRoutes(passwordReset, me, clientAddress)
            meRoutes(sessions, passwords, me)
            accountSettingsRoutes(sessions, profiles, deletions, me)
            householdRoutes(sessions, households, members)
            invitationRoutes(sessions, invitations, joins, me, clientAddress)
            personRoutes(sessions, children, features)
            eventRoutes(sessions, events, timers)
            medicationRoutes(sessions, medications)
            growthRoutes(sessions, growth)
            freezerRoutes(sessions, freezer)
            contractionRoutes(sessions, contractions)
            todayRoutes(sessions, today)
            trendsRoutes(sessions, trends)
            journalRoutes(sessions, journal)
            displayPreferencesRoutes(sessions, displayPreferences)
            exportRoutes(sessions, exports)
            announcementRoutes(adminAccess, announcements)
            adminStatsRoutes(adminAccess, adminStats)
            adminAccountRoutes(adminAccess, adminAccounts)
            liveRoutes(live, hub, deps.liveRecheck)
            if (deps.apiDocs) apiDocs(deps.version)
        }
    }
}

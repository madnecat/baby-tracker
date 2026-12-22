package fr.candelaresi.serelina.legacy.testing

import java.nio.file.Path
import java.time.Instant
import java.util.UUID

/**
 * Le foyer 0.20 fictif des tests de l'import : Alice (« Maman »), Bob et leur fille Zoé, avec tous les cas de
 * `migration-0.20.md`. L'import a lieu à [NOW]. Les identifiants et les adresses changent à chaque foyer : les tests
 * partagent une base.
 */
class AliceAndBob(folder: Path, passwordHash: String = LegacyFile.FAKE_BCRYPT) {
    private val suffix = UUID.randomUUID().toString().take(8)
    val file = LegacyFile.create(folder)
    val aliceEmail = "alice.$suffix@example.test"
    val bobEmail = "bob.$suffix@example.test"
    val aliceUsername = "alice-$suffix"
    val bobUsername = "bob-$suffix"

    /** Ce que Thomas colle le jour J. */
    val mapping = "$aliceUsername $aliceEmail\n$bobUsername $bobEmail\n"

    /** Ce qui ne doit jamais sortir de la commande. */
    val privateValues = listOf(suffix, "alice", "bob", "zoé", "paracetamol", "gaviscon", "vitamin", "parc", "2026-08-02", "example.test")

    init {
        file.user(aliceUsername, "Alice", passwordHash, language = "fr", theme = "dark")
        file.user(bobUsername, "Bob", passwordHash)
        file.child()
        file.settings(momUserId = 1)
        feeds()
        careEvents()
        momEvents()
        medications()
        file.growth("2026-08-02", kg = 3.45, cm = 50.5, headCm = 34.2, notes = "Naissance")
        file.growth("2026-09-15", kg = 4.35, by = 2)
        file.bag(1, status = "used", usedAt = "2026-09-20T07:00:00.000Z")
        // `expired` avec une date limite à venir : la 0.20 écrit cela pour une poche jetée.
        file.bag(2, status = "expired", by = null)
        file.bag(3, notes = "Fond du tiroir", by = 2)
        // Une poche encore au congélateur, mais périmée : elle le reste, la v1.0 le calcule à la lecture.
        file.bag(4, expires = "2026-10-01")
        file.bag(5, status = "expired", expires = "2026-10-02")
        file.exec("INSERT INTO milestone_completions (milestone_key, completed_at) VALUES ('first_smile', '2026-09-10T10:00:00.000Z')")
    }

    private fun feeds() {
        file.event("breastfeeding", "2026-12-20T06:00:00.000Z", "2026-12-20T06:18:00.000Z", """{"side":"left","tags":["efficient","hard_latch"],"afterFeed":"satisfied"}""")
        file.event(
            "breastfeeding", "2026-12-20T09:30:00.000Z", "2026-12-20T09:52:00.000Z",
            """{"side":"both","firstSide":"right","pauses":[{"from":"2026-12-20T09:40:00.000Z","to":"2026-12-20T09:42:00.000Z"}]}""", by = 2,
        )
        // Une pause fermée de 2 minutes, et une restée ouverte sur les 3 dernières.
        file.event(
            "breastfeeding", "2026-12-19T09:00:00.000Z", "2026-12-19T09:20:00.000Z",
            """{"side":"right","pauses":[{"from":"2026-12-19T09:05:00.000Z","to":"2026-12-19T09:07:00.000Z"},{"from":"2026-12-19T09:17:00.000Z"}]}""",
        )
        file.event("bottle", "2026-12-20T07:15:00.000Z", details = """{"volumeMl":120.4,"contents":"formula"}""")
        file.event("bottle", "2026-12-19T22:00:00.000Z", details = """{"volumeMl":90,"contents":"breast_milk"}""", by = 2)
    }

    private fun careEvents() {
        file.event("diaper", "2026-12-20T08:05:00.000Z", details = """{"wet":true,"dirty":true,"consistency":"soft"}""")
        // Consistance choisie, puis « selles » décoché.
        file.event("diaper", "2026-12-20T10:00:00.000Z", details = """{"wet":true,"dirty":false,"consistency":"soft"}""")
        file.event("sleep", "2026-12-19T23:00:00.000Z", "2026-12-20T03:30:00.000Z")
        file.event("outing", "2026-12-18T14:00:00.000Z", "2026-12-18T15:00:00.000Z", """{"location":"Parc","notes":"Beau temps"}""")
        // Sans `who` : à l'enfant.
        file.event("temperature", "2026-12-18T18:00:00.000Z", details = """{"valueC":37.8,"notes":"Après la sieste"}""")
    }

    private fun momEvents() {
        file.event("contraction", "2026-08-01T20:00:00.000Z", "2026-08-01T20:01:00.000Z", """{"intensity":"strong"}""")
        file.event("contraction", "2026-08-01T20:10:00.000Z", "2026-08-01T20:11:00.000Z", """{"intensity":null}""")
        file.event("temperature", "2026-08-10T18:00:00.000Z", details = """{"who":"mom","valueC":38.25}""")
    }

    private fun medications() {
        // Sans `who`, d'avant les médicaments du bébé : à Maman. Deux écritures du même nom, une seule fiche.
        file.event("medication", "2026-12-19T08:00:00.000Z", details = """{"name":"Paracetamol","doseAmount":1,"doseUnit":"g","intervalHours":6}""")
        file.event("medication", "2026-12-20T08:00:00.000Z", details = """{"who":"mom","name":"paracetamol","doseAmount":0.5,"doseUnit":"g","intervalHours":4}""")
        // « Autre », sans dose ni unité, plus pris depuis longtemps.
        file.event("medication", "2026-09-19T21:30:00.000Z", details = """{"who":"mom","name":"Gaviscon (sachet)","doseAmount":null,"doseUnit":null,"intervalHours":0}""", by = 2)
        // L'enfant : un nom suggéré, et une vitamine donnée une fois par jour.
        file.event("medication", "2026-12-15T09:00:00.000Z", details = """{"who":"baby","name":"Paracetamol","doseAmount":2.5,"doseUnit":"ml","intervalHours":6}""")
        file.event("medication", "2026-12-20T07:00:00.000Z", details = """{"who":"baby","name":"Vitamin D","doseAmount":3,"doseUnit":"drops","intervalHours":24}""", by = 2)
    }

    companion object {
        val NOW: Instant = Instant.parse("2026-12-20T14:00:00Z")
        const val EVENTS = 18
        const val MOM_EVENTS = 6
        const val MEDICATIONS = 4
    }
}

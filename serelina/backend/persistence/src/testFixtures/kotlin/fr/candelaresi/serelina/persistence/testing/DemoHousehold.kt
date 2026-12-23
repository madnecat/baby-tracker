package fr.candelaresi.serelina.persistence.testing

import fr.candelaresi.serelina.persistence.DatabaseSettings
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/**
 * Le foyer de démo (docs/v1/tests.md, « Données de test ») : pour essayer l'app à la main et
 * pour la démo de chaque carte. Entièrement fictif, construit avec les builders des tests.
 *
 * Il va dans la base de docker compose (serelina/README.md), jamais ailleurs :
 *     cd serelina && docker compose up -d
 *     ./gradlew :backend:persistence:loadDemoHousehold
 * Pour repartir de zéro : `docker compose down -v`, puis les deux commandes ci-dessus.
 *
 * Contenu : deux parents et un aidant, un bébé de 7 semaines, 7 jours de tétées, couches,
 * sommeils et biberons, une fiche de vitamine D, 6 poches au congélateur, 3 mesures.
 * Les fiches des deux parents sont vides, comme juste après une inscription.
 * Les heures sont relatives à maintenant, pour que l'écran Aujourd'hui ait de quoi afficher.
 *
 * Les trois comptes se connectent avec le mot de passe de démo [DEMO_PASSWORD] (B-103, comptes et
 * connexion par e-mail) : camille.demo@, dany.demo@ (parents) et gaby.demo@example.test (aidant).
 */
fun main() {
    val settings = DatabaseSettings(
        jdbcUrl = System.getenv("SERELINA_DEMO_JDBC_URL") ?: "jdbc:postgresql://127.0.0.1:5433/serelina",
        user = "serelina_app",
        // Le mot de passe fictif de docker compose (serelina/compose.yaml), pas celui d'une vraie base.
        password = System.getenv("SERELINA_DEMO_PASSWORD") ?: "local-app-password",
    )
    require(settings.jdbcUrl.contains("127.0.0.1") || settings.jdbcUrl.contains("localhost")) {
        "Le foyer de démo ne se charge que dans une base locale."
    }

    TestData(settings, seed = 2026).use { data ->
        val already = data.central { conn ->
            conn.prepareStatement("SELECT 1 FROM accounts WHERE email = ?").use {
                it.setString(1, DEMO_EMAIL)
                it.executeQuery().use { rs -> rs.next() }
            }
        }
        if (already) {
            println(
                "Le foyer de démo est déjà là ($DEMO_EMAIL). S'il est incomplet (chargement interrompu) ou pour le recréer : " +
                    "docker compose down -v, docker compose up -d, puis relancer cette commande.",
            )
            return
        }

        val zone = ZoneId.of("Europe/Paris")
        val today = LocalDate.now(zone)
        val foyer = data.unFoyer(fuseau = zone.id, parent = data.unCompte(prenom = "Camille", email = DEMO_EMAIL, motDePasseHachage = DEMO_PASSWORD_HASH), fonctions = TestData.FONCTIONS_PARENT)
        data.unMembre(foyer, role = "parent", compte = data.unCompte(prenom = "Dany", email = "dany.demo@example.test", motDePasseHachage = DEMO_PASSWORD_HASH), fonctions = TestData.FONCTIONS_PARENT)
        data.unMembre(foyer, role = "caregiver", compte = data.unCompte(prenom = "Gaby", email = "gaby.demo@example.test", motDePasseHachage = DEMO_PASSWORD_HASH))
        val bebe = data.unEnfant(foyer, prenom = "Ilona", naissance = today.minusWeeks(7))

        val random = Random(2026)
        val now = Instant.now().truncatedTo(ChronoUnit.MINUTES)
        // La semaine se déroule à rebours depuis maintenant : la dernière tétée est d'il y a 3 h, donc elle tombe
        // aujourd'hui (sauf chargement entre minuit et 3 h, où elle tombe la veille) et rien ne dépasse l'heure actuelle. Sans ça, les dernières saisies
        // pouvaient dater d'hier et l'écran Aujourd'hui serait vide.
        val debutSemaine = now.minus(Duration.ofDays(7))
        var t = now.minus(Duration.ofHours(3))
        var cote = "left"
        while (t.isAfter(debutSemaine)) {
            data.uneTetee(foyer, bebe, debut = t, fin = t.plusSeconds((10 + random.nextInt(15)) * 60L), premierCote = cote)
            cote = if (cote == "left") "right" else "left"
            if (random.nextInt(3) == 0) data.uneCouche(foyer, bebe, debut = t.plusSeconds(25 * 60), sale = random.nextBoolean())
            if (random.nextInt(4) == 0) data.unBiberon(foyer, bebe, debut = t.plusSeconds(60 * 60), volumeMl = 60 + 10 * random.nextInt(6))
            data.unSommeil(foyer, bebe, debut = t.plusSeconds(35 * 60), fin = t.plusSeconds((35 + 40 + random.nextInt(80)) * 60L))
            t = t.minus(Duration.ofMinutes(150L + random.nextInt(60)))
        }

        val vitamineD = data.unMedicament(foyer, bebe, nom = "Vitamine D", intervalleMinutes = null, max24h = null, quotidien = true)
        for (d in 1L..6L) data.unePrise(foyer, bebe, vitamineD, debut = now.minus(Duration.ofDays(d)).truncatedTo(ChronoUnit.DAYS).plusSeconds(8 * 3600))

        for (n in 1..6) data.unePoche(foyer, numero = n, quantiteMl = 90 + 15 * n, congeleeLe = today.minusDays(40L - 5 * n))

        data.uneMesure(foyer, bebe, le = today.minusWeeks(7), poidsG = 3350, tailleMm = 500)
        data.uneMesure(foyer, bebe, le = today.minusWeeks(4), poidsG = 4100, tailleMm = 535)
        data.uneMesure(foyer, bebe, le = today.minusWeeks(1), poidsG = 4900, tailleMm = 560)

        println("Foyer de démo chargé : ${foyer.id} (parents Camille et Dany, aidant Gaby, bébé Ilona).")
        println("Connexion : $DEMO_EMAIL, dany.demo@example.test ou gaby.demo@example.test, mot de passe « $DEMO_PASSWORD ».")
    }
}

private const val DEMO_EMAIL = "camille.demo@example.test"

/** Le mot de passe des comptes de démo : fictif, connu, seulement pour la base locale. */
const val DEMO_PASSWORD = "serelina-demo-2026"

/**
 * Son hachage Argon2id, aux réglages de la prod (m = 19 Mio, t = 2, p = 1). Calculé une fois par une
 * autre bibliothèque (argon2-cffi) : le test `LoginTest` vérifie que l'app le reconnaît.
 */
const val DEMO_PASSWORD_HASH = "\$argon2id\$v=19\$m=19456,t=2,p=1\$WCXLt8+Uli72RkRaqi5lOA\$XX0+O/IVIKSjeuzhLzLxstaG+aqLkdyqF2acehee7Y0"

package fr.candelaresi.serelina.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import kotlin.test.Test

/**
 * Les règles de dépendance de docs/v1/architecture.md (« Règles de dépendance »).
 *
 * Gradle empêche déjà un client d'utiliser les modules du backend ; ces tests vérifient le reste du tableau,
 * à partir des imports de chaque fichier.
 */
class ArchitectureTest {
    private val project = Konsist.scopeFromProject()

    // Chemins normalisés avec « / » : les tests tournent aussi sous Windows.
    private fun filesOf(module: String) = project.files.filter {
        val path = it.path.replace('\\', '/')
        path.contains("/$module/src/") && !path.contains("/src/test") && !path.contains("Test/")
    }

    private fun importsOf(module: String) = filesOf(module).flatMap { f -> f.imports.map { f.path to it.name } }

    @Test
    fun `api-contract ne depend que de kotlinx serialization`() {
        val bad = importsOf("shared/api-contract").filterNot { (_, name) ->
            name.startsWith("kotlinx.serialization.") || name.startsWith("kotlin.") || name.startsWith("fr.candelaresi.serelina.contract.")
        }
        check(bad.isEmpty()) { "api-contract importe : $bad" }
    }

    @Test
    fun `api-contract ne contient que des classes de donnees, des enumerations et des constantes`() {
        val files = filesOf("shared/api-contract")
        files.flatMap { it.functions() }.assertFalse(testName = "pas de fonction dans api-contract") { true }
        files.flatMap { it.classes() }.assertTrue(testName = "classes de données ou énumérations") {
            it.hasDataModifier || it.hasEnumModifier
        }
        // Les objets ne portent que des constantes (`const val`). ApiJson, hors objet, est un réglage de sérialisation.
        files.flatMap { it.objects() }.flatMap { it.properties() }.assertTrue(testName = "objets : seulement des constantes") {
            it.hasConstModifier
        }
        files.flatMap { it.classes() }.flatMap { it.functions() }.assertFalse(testName = "pas de méthode dans les classes du contrat") { true }
    }

    @Test
    fun `domain ne depend ni de la base, ni de Ktor, ni des autres modules du backend`() {
        val bad = importsOf("backend/domain").filter { (_, name) ->
            name.startsWith("io.ktor.") || name.startsWith("org.jetbrains.exposed.") || name.startsWith("java.sql.") ||
                name.startsWith("org.postgresql.") || name.startsWith("com.zaxxer.") ||
                name.startsWith("fr.candelaresi.serelina.persistence.") || name.startsWith("fr.candelaresi.serelina.app.")
        }
        check(bad.isEmpty()) { "domain importe : $bad" }
    }

    @Test
    fun `persistence ne depend ni de l'app ni de Ktor`() {
        val bad = importsOf("backend/persistence").filter { (_, name) ->
            name.startsWith("io.ktor.") || name.startsWith("fr.candelaresi.serelina.app.")
        }
        check(bad.isEmpty()) { "persistence importe : $bad" }
    }

    @Test
    fun `l'import de la 0_20 ne depend pas de l'app, et rien ne depend de lui`() {
        val bad = importsOf("backend/import-0-20").filter { (_, name) ->
            name.startsWith("io.ktor.") || name.startsWith("fr.candelaresi.serelina.app.") || name.startsWith("fr.candelaresi.serelina.contract.")
        }
        check(bad.isEmpty()) { "import-0-20 importe : $bad" }
        val users = listOf("backend/domain", "backend/persistence", "backend/app").flatMap(::importsOf)
            .filter { (_, name) -> name.startsWith("fr.candelaresi.serelina.legacy.") }
        check(users.isEmpty()) { "dépend de import-0-20, qui sera supprimé après la bascule : $users" }
    }

    @Test
    fun `les apps ne connaissent que le contrat d'API et clients-ui`() {
        val allowed = listOf("contract", "ui", "android", "web").map { "fr.candelaresi.serelina.$it." }
        val bad = listOf("clients/ui", "clients/android", "clients/web").flatMap(::importsOf).filter { (_, name) ->
            name.startsWith("fr.candelaresi.serelina.") && allowed.none(name::startsWith)
        }
        check(bad.isEmpty()) { "une app importe : $bad" }
        val shell = importsOf("clients/ui").filter { (_, name) ->
            name.startsWith("fr.candelaresi.serelina.android.") || name.startsWith("fr.candelaresi.serelina.web.")
        }
        check(shell.isEmpty()) { "clients/ui importe une des apps qui l'affichent : $shell" }
    }

    @Test
    fun `chaque module garde son paquet`() {
        mapOf(
            "shared/api-contract" to "fr.candelaresi.serelina.contract",
            "backend/domain" to "fr.candelaresi.serelina.domain",
            "backend/persistence" to "fr.candelaresi.serelina.persistence",
            "backend/app" to "fr.candelaresi.serelina.app",
            "backend/import-0-20" to "fr.candelaresi.serelina.legacy",
            "clients/ui" to "fr.candelaresi.serelina.ui",
            "clients/android" to "fr.candelaresi.serelina.android",
            "clients/web" to "fr.candelaresi.serelina.web",
        ).forEach { (module, pkg) ->
            filesOf(module).assertTrue(testName = "paquet de $module") { (it.packagee?.name ?: "").startsWith(pkg) }
        }
    }
}

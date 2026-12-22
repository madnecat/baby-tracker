package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.persistence.Database
import java.nio.file.Path

/** Ce que fait la commande avec le foyer. */
enum class ImportMode(val word: String) {
    /** Sur chaque foyer, avant la migration : adresses fictives, « Maman » supposée, rien n'est gardé. */
    REHEARSAL("repetition"),

    /** Le soir de la bascule, avec les vraies adresses : rien n'est gardé. */
    TRIAL("essai"),

    /** Pour de bon. */
    IMPORT("import"),
}

/**
 * La commande lue par Thomas : elle écrit un compte rendu avec [print], des nombres et des raisons, jamais une donnée du
 * foyer (ni prénom, ni adresse, ni identifiant, ni nom de médicament). Rend le code de sortie.
 */
class ImportCommand(private val database: Database, private val import: LegacyImport, private val print: (String) -> Unit) {
    fun run(mode: ImportMode, file: Path, input: () -> String): Int = try {
        if (!database.isReady()) {
            print("ARRÊT : la base de la v1.0 ne répond pas, ou n'a pas joué toutes les migrations de cette version.")
            FAILED
        } else {
            val legacy = LegacyDatabase.read(file)
            val mapping = if (mode == ImportMode.REHEARSAL) ParentMapping.rehearsal(legacy) else ParentMapping.parse(input())
            show(mode, legacy, import.run(legacy, mapping, save = mode == ImportMode.IMPORT))
        }
    } catch (e: InvalidMapping) {
        print("REFUSÉ, rien n'a été écrit : ce qui a été collé ne va pas, ${e.message}")
        INVALID_INPUT
    } catch (e: UnsupportedLegacyFile) {
        print("REFUSÉ, rien n'a été écrit : ce fichier n'est pas une base de la 0.20 à la version ${LegacyDatabase.SCHEMA_VERSION} (trouvé : ${e.found ?: "illisible"}).")
        REFUSED
    } catch (e: Exception) {
        // Le message d'une exception peut contenir une valeur (logs.md) : seulement sa classe et son code SQL.
        val sqlState = generateSequence<Throwable>(e) { it.cause }.filterIsInstance<java.sql.SQLException>().firstOrNull()?.sqlState
        print("ARRÊT : erreur inattendue (${e.javaClass.simpleName}${sqlState?.let { ", SQL $it" }.orEmpty()}).")
        // Seule une coupure pendant l'enregistrement laisse un doute : le script regarde alors dans la base.
        FAILED
    }

    private fun show(mode: ImportMode, legacy: LegacyHousehold, result: ImportResult): Int = when (result) {
        is ImportResult.Refused -> {
            print("REFUSÉ, rien n'a été écrit. À corriger (${result.problems.size}) :")
            result.problems.take(MAX_SHOWN).forEach { print("  - $it") }
            if (result.problems.size > MAX_SHOWN) print("  … et ${result.problems.size - MAX_SHOWN} de plus")
            REFUSED
        }
        is ImportResult.Done -> {
            if (mode == ImportMode.REHEARSAL && legacy.momUserId == null && result.report.momEvents > 0) {
                print("À SAVOIR : « Maman » n'est pas désignée dans la 0.20. Le jour J, ajouter la ligne maman=<identifiant>.")
            }
            show(result.report)
            // « IMPORTÉ. Foyer v1.0 : … » est lue par scripts/migrate-020.sh : ne pas la reformuler.
            print(if (mode == ImportMode.IMPORT) "IMPORTÉ. Foyer v1.0 : ${result.report.household}" else "ESSAI RÉUSSI, rien n'a été gardé.")
            OK
        }
    }

    private fun show(report: ImportReport) {
        print("Fuseau du foyer : ${report.timezone}")
        print("Parents repris : ${report.parents} ; enfant : ${if (report.hasChild) "oui" else "non"}")
        print("Saisies : ${report.counts.events}, dont ${report.momEvents} pour « Maman »")
        report.counts.eventsByType.toSortedMap().forEach { (type, count) -> print("  $type : $count") }
        print("Fiches de médicament créées : ${report.medications}, dont ${report.archivedMedications} retirées (plus prises depuis 30 jours, délai passé)")
        print("Mesures de croissance : ${report.counts.growth} ; poches de lait : ${report.counts.bags}")
        report.tolerances.forEach { (tolerance, count) -> print("À savoir : $count ${tolerance.label}") }
        print("Premières fois laissées dans l'archive : ${report.milestonesLeft}")
        print("Les nombres relus dans la v1.0 sont ceux de la 0.20.")
    }

    companion object {
        const val OK = 0
        const val REFUSED = 1
        const val INVALID_INPUT = 2
        const val FAILED = 3
        private const val MAX_SHOWN = 100
    }
}

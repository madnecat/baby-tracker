package fr.candelaresi.serelina.domain.event

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigDecimal

/**
 * Le contenu `details` d'une saisie, une classe par type (base-de-donnees.md, « Saisies » : les seules à
 * écrire dans `details`). Lu strictement depuis le JSON du client ou de la base ([read]), écrit par [toJson].
 *
 * Les champs que le client peut envoyer sont dans [clientKeys] ; les autres (l'état d'un minuteur de tétée)
 * ne sont écrits que par l'objet métier [Timer].
 */
sealed interface EventDetails {
    fun toJson(): JsonObject

    companion object {
        /** Les champs de `details` que le client envoie pour ce type (`PUT`, `PATCH`). */
        fun clientKeys(type: EventType): Set<String> = when (type) {
            EventType.BREASTFEEDING -> BreastfeedingDetails.CLIENT_KEYS
            EventType.BOTTLE -> setOf("volumeMl", "contents")
            EventType.DIAPER -> setOf("wet", "dirty", "consistency")
            EventType.SLEEP, EventType.TUMMY_TIME -> emptySet()
            EventType.OUTING -> setOf("location")
            EventType.MEDICATION -> setOf("doseAmount", "doseUnit")
            EventType.TEMPERATURE -> setOf("tenthsC")
            EventType.CONTRACTION -> setOf("intensity")
        }

        /** Le `details` complet d'une saisie de ce type (envoyé par le client, déjà filtré, ou relu en base). */
        internal fun read(type: EventType, json: JsonObject): EventDetails {
            val reader = DetailsReader(json)
            return when (type) {
                EventType.BREASTFEEDING -> BreastfeedingDetails.read(reader)
                EventType.BOTTLE -> BottleDetails.read(reader)
                EventType.DIAPER -> DiaperDetails.read(reader)
                EventType.SLEEP, EventType.TUMMY_TIME -> NoDetails.also { reader.allowOnly(emptySet()) }
                EventType.OUTING -> OutingDetails.read(reader)
                EventType.MEDICATION -> MedicationDetails.read(reader)
                EventType.TEMPERATURE -> TemperatureDetails.read(reader)
                EventType.CONTRACTION -> ContractionDetails.read(reader)
            }
        }

        /** Le `details` relu en base : déjà vérifié à l'écriture. Une valeur cassée est une erreur du serveur. */
        fun trusted(type: EventType, json: JsonObject): EventDetails = when (val outcome = checked { read(type, json) }) {
            is EventOutcome.Accepted -> outcome.value
            is EventOutcome.Refused -> error("invalid details in database: ${outcome.refusal.field}")
        }

        /** Refuse un champ que le client n'a pas le droit d'envoyer pour ce type. */
        internal fun checkClientKeys(type: EventType, json: JsonObject) = DetailsReader(json).allowOnly(clientKeys(type))

        /** Les champs de [patch] remplacent ceux de [stored] ; un champ à `null` est retiré (`PATCH`). */
        internal fun merge(stored: JsonObject, patch: JsonObject): JsonObject = JsonObject(
            (stored + patch).filterValues { it != JsonNull },
        )
    }
}

/** Sommeil, tummy time : rien en v1.0 (l'algorithme de sommeil est un chantier séparé). */
data object NoDetails : EventDetails {
    override fun toJson() = JsonObject(emptyMap())
}

enum class BottleContents(override val code: String) : DetailCode { FORMULA("formula"), BREAST_MILK("breast_milk"), MIXED("mixed") }

/** Biberon (H2.8) : le volume, obligatoire, et ce qu'il contient (facultatif). */
data class BottleDetails(val volumeMl: Int, val contents: BottleContents?) : EventDetails {
    override fun toJson() = buildJsonObject {
        put("volumeMl", volumeMl)
        putCode("contents", contents)
    }

    companion object {
        val VOLUME_ML = 1..1000

        internal fun read(r: DetailsReader): BottleDetails {
            r.allowOnly(setOf("volumeMl", "contents"))
            return BottleDetails(r.int("volumeMl", VOLUME_ML) ?: r.refuse("volumeMl", "Volume is required"), r.code("contents", BottleContents.entries))
        }
    }
}

/** Consistance des selles (H2.7), valeurs de la 0.20. */
enum class Consistency(override val code: String) : DetailCode { WATERY("watery"), SOFT("soft"), NORMAL("normal"), HARD("hard") }

/** Couche (H2.7) : pipi, selles ou les deux ; la consistance, facultative, seulement avec des selles. */
data class DiaperDetails(val wet: Boolean, val dirty: Boolean, val consistency: Consistency?) : EventDetails {
    override fun toJson() = buildJsonObject {
        put("wet", wet)
        put("dirty", dirty)
        putCode("consistency", consistency)
    }

    companion object {
        internal fun read(r: DetailsReader): DiaperDetails {
            r.allowOnly(setOf("wet", "dirty", "consistency"))
            val wet = r.bool("wet") ?: false
            val dirty = r.bool("dirty") ?: false
            if (!wet && !dirty) r.refuse("wet", "A diaper is wet, dirty or both")
            val consistency = r.code("consistency", Consistency.entries)
            if (consistency != null && !dirty) r.refuse("consistency", "Consistency goes with a dirty diaper")
            return DiaperDetails(wet, dirty, consistency)
        }
    }
}

/** Sortie : le lieu, facultatif (texte libre, donnée de santé : jamais dans les logs). */
data class OutingDetails(val location: String?) : EventDetails {
    override fun toJson() = buildJsonObject { location?.let { put("location", it) } }

    companion object {
        const val LOCATION_MAX = 100

        internal fun read(r: DetailsReader): OutingDetails {
            r.allowOnly(setOf("location"))
            return OutingDetails(r.shortText("location", LOCATION_MAX))
        }
    }
}

/**
 * Prise de médicament (H2.14) : la dose et l'unité, copiées de la fiche au moment de la prise (sauf si la
 * feuille les a changées), pour que l'historique ne change pas si la fiche change.
 */
data class MedicationDetails(val doseAmount: BigDecimal?, val doseUnit: String?) : EventDetails {
    override fun toJson() = buildJsonObject {
        doseAmount?.let { put("doseAmount", it.stripTrailingZeros().toPlainString().toBigDecimal()) }
        doseUnit?.let { put("doseUnit", it) }
    }

    companion object {
        private val MAX_DOSE = BigDecimal("9999999.999")
        const val UNIT_MAX = 20

        internal fun read(r: DetailsReader): MedicationDetails {
            r.allowOnly(setOf("doseAmount", "doseUnit"))
            val amount = r.decimal("doseAmount")
            if (amount != null && (amount.signum() <= 0 || amount > MAX_DOSE || amount.stripTrailingZeros().scale() > 3)) {
                r.refuse("doseAmount", "Dose must be positive, with at most 3 decimals")
            }
            return MedicationDetails(amount, r.shortText("doseUnit", UNIT_MAX))
        }
    }
}

/** Température (H2.18), en dixièmes de degré : 37,8 °C est stocké 378. */
data class TemperatureDetails(val tenthsC: Int) : EventDetails {
    override fun toJson() = buildJsonObject { put("tenthsC", tenthsC) }

    companion object {
        /** De 30,0 °C à 45,0 °C : au-delà, c'est une faute de frappe. */
        val TENTHS_C = 300..450

        internal fun read(r: DetailsReader): TemperatureDetails {
            r.allowOnly(setOf("tenthsC"))
            return TemperatureDetails(r.int("tenthsC", TENTHS_C) ?: r.refuse("tenthsC", "Temperature is required"))
        }
    }
}

/** Intensité d'une contraction (H8.3), facultative ; valeurs de la 0.20. */
enum class Intensity(override val code: String) : DetailCode { MILD("mild"), MODERATE("moderate"), STRONG("strong") }

data class ContractionDetails(val intensity: Intensity?) : EventDetails {
    override fun toJson() = buildJsonObject { putCode("intensity", intensity) }

    companion object {
        internal fun read(r: DetailsReader): ContractionDetails {
            r.allowOnly(setOf("intensity"))
            return ContractionDetails(r.code("intensity", Intensity.entries))
        }
    }
}

internal fun JsonObjectBuilder.putCode(key: String, value: DetailCode?) {
    value?.let { put(key, it.code) }
}

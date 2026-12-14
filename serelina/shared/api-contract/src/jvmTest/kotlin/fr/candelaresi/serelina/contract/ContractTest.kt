package fr.candelaresi.serelina.contract

import kotlin.test.Test
import kotlin.test.assertEquals

class ContractTest {
    @Test
    fun `une reponse avec un champ inconnu se lit quand meme, comme dans une app plus ancienne`() {
        val json = """{"version":"1.2.0","serverNow":"2026-03-29T01:30:00Z","nouveauChamp":{"a":1}}"""
        assertEquals(VersionResponse("1.2.0", "2026-03-29T01:30:00Z"), ApiJson.decodeFromString<VersionResponse>(json))
    }

    @Test
    fun `une erreur sans champ en cause ne contient pas de field`() {
        val json = ApiJson.encodeToString(ApiError(ErrorCode.NOT_FOUND, "Not found"))
        assertEquals("""{"code":"NOT_FOUND","message":"Not found"}""", json)
    }
}

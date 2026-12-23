package fr.candelaresi.serelina.ui.platform

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import kotlin.test.Test
import kotlin.test.assertFailsWith

class AppPlatformTest {
    private fun platform(url: String, testBuild: Boolean) =
        AppPlatform(url, testBuild, clientName = null, NoTokenStore, MemorySettings(), FakeDevice()) { HttpClient(MockEngine { respondOk() }) }

    @Test
    fun une_version_de_test_refuse_l_api_en_ligne() {
        assertFailsWith<IllegalArgumentException> { platform(PRODUCTION_API, testBuild = true) }
        assertFailsWith<IllegalArgumentException> { platform("$PRODUCTION_API/", testBuild = true) }
        platform(PRODUCTION_API, testBuild = false)
        platform("http://localhost:8090", testBuild = true)
    }
}

package fr.candelaresi.serelina.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.UpdateMeRequest
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.ui.api.MemoryTokenStore
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.api.me
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.platform.FakeDevice
import fr.candelaresi.serelina.ui.platform.MemorySettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import fr.candelaresi.serelina.ui.theme.DarkColors
import fr.candelaresi.serelina.ui.theme.LightColors
import fr.candelaresi.serelina.ui.theme.NightColors
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test

/** Dans l'app entière : un choix des Réglages se voit tout de suite, sans la relancer. */
@OptIn(ExperimentalTestApi::class)
class AppearanceTest : ModelTest() {
    private val before = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(before)

    private var account = me().run { copy(theme = "dark", household = household?.copy(persons = listOf(MePerson("lea", "child", "Léa", birthDate = "2026-01-10")))) }

    private fun platform() = AppPlatform(
        "https://api.example.test",
        testBuild = true,
        clientName = null,
        MemoryTokenStore("jeton"),
        MemorySettings().apply {
            write(SettingKeys.THEME, "dark")
            write(SettingKeys.NIGHT_RANGE, farFromNow())
        },
        FakeDevice(),
    ) {
        HttpClient(
            MockEngine { request ->
                if (request.url.encodedPath != ApiPaths.ME) return@MockEngine error(HttpStatusCode.ServiceUnavailable, "INTERNAL")
                if (request.method == HttpMethod.Patch) {
                    val changes = ApiJson.decodeFromString<UpdateMeRequest>(request.body.toByteArray().decodeToString())
                    account = account.copy(theme = changes.theme ?: account.theme, language = changes.language ?: account.language, units = changes.units ?: account.units)
                }
                json(ApiJson.encodeToString(account))
            },
        )
    }

    /** Une plage de nuit loin d'ici : le test donne la même chose à toute heure. */
    private fun farFromNow() = (LocalTime.now(ZoneOffset.UTC).hour + 12).mod(24).toString().padStart(2, '0').let { "$it:00 $it:30 UTC" }

    private fun ComposeUiTest.press(text: String) {
        onAllNodes(hasClickAction() and hasText(text)).onLast().performClick()
        waitForIdle()
    }

    /** Le coin en bas à droite : le fond de la page. */
    private fun ComposeUiTest.waitForGround(expected: Color) =
        waitUntil("fond $expected", timeoutMillis = 5_000) { onRoot().captureToImage().toPixelMap().run { this[width - 3, height - 3] } == expected }

    private fun ComposeUiTest.openSettings() {
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("Tendances")).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasContentDescription("Léa", substring = true) and hasClickAction()).performClick()
        waitForIdle()
        press("Réglages")
    }

    @Test
    fun l_apparence_change_sur_place() = runDesktopComposeUiTest(width = 768, height = 1600) {
        setContent { SerelinaApp(platform()) }
        openSettings()
        press("Apparence")
        waitForGround(DarkColors.page.background)
        press("Clair")
        waitForGround(LightColors.page.background)
        press("Sombre")
        waitForGround(DarkColors.page.background)
    }

    /** Pendant la nuit, ses couleurs passent avant ; le choix fait entre-temps se voit à la fin. */
    @Test
    fun le_choix_fait_la_nuit_se_voit_ensuite() = runDesktopComposeUiTest(width = 768, height = 1600) {
        setContent { SerelinaApp(platform()) }
        openSettings()
        press("Toujours")
        waitForGround(NightColors.page.background)
        press("Apparence")
        press("Clair")
        waitForGround(NightColors.page.background)
        press("Selon l’heure")
        waitForGround(LightColors.page.background)
        press("Sombre")
        waitForGround(DarkColors.page.background)
    }

    // LocalSystemTheme : le seul moyen, dans un test, de changer le thème de l'appareil.
    @OptIn(InternalComposeUiApi::class)
    @Suppress("DEPRECATION")
    @Test
    fun en_auto_l_app_suit_l_appareil() = runDesktopComposeUiTest(width = 768, height = 1600) {
        var device by mutableStateOf(SystemTheme.Light)
        setContent { CompositionLocalProvider(LocalSystemTheme provides device) { SerelinaApp(platform()) } }
        openSettings()
        press("Apparence")
        press("Auto")
        waitForGround(LightColors.page.background)
        device = SystemTheme.Dark
        waitForGround(DarkColors.page.background)
        device = SystemTheme.Light
        waitForGround(LightColors.page.background)
    }

    @Test
    fun la_langue_et_les_unites_changent_sur_place() = runDesktopComposeUiTest(width = 768, height = 1600) {
        setContent { SerelinaApp(platform()) }
        openSettings()
        press("Unités")
        press("Impérial")
        waitUntil("unités", timeoutMillis = 5_000) { onAllNodes(hasText("oz", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        press("Langue")
        press("English")
        waitUntil("langue", timeoutMillis = 5_000) { onAllNodes(hasText("Trends")).fetchSemanticsNodes().isNotEmpty() }
        press("Appearance")
        press("Light")
        waitForGround(LightColors.page.background)
    }
}

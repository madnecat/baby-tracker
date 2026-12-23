// L'app Android : une coquille autour de clients/ui.
import com.android.build.api.dsl.ApplicationBuildType

plugins {
    id("serelina.android-app")
}

fun ApplicationBuildType.apiUrl(url: String) = buildConfigField("String", "API_URL", "\"$url\"")

android {
    namespace = "fr.candelaresi.serelina.android"

    defaultConfig {
        // À confirmer avant la première publication (HB-002, identifiant d'app) : ensuite, il ne change plus jamais.
        applicationId = "fr.candelaresi.serelina"
        versionCode = 1
        versionName = version.toString()
    }

    // Donne `BuildConfig` au code : le type de build et l'adresse de l'API.
    buildFeatures { buildConfig = true }

    buildTypes {
        release {
            apiUrl("https://api-serelina.candelaresi.fr")
        }
        debug {
            // Jamais l'API en ligne : un essai d'inscription y créerait un vrai compte. 10.0.2.2 est l'ordinateur, vu de
            // l'émulateur. Sur un vrai téléphone : `serelina.testApiUrl` dans ~/.gradle/gradle.properties (README).
            apiUrl(providers.gradleProperty("serelina.testApiUrl").getOrElse("http://10.0.2.2:8090"))
            // À côté de l'app publiée sur le même téléphone, et sans réserver l'identifiant final.
            applicationIdSuffix = ".dev"
        }
    }
}

dependencies {
    implementation(projects.clients.ui)
    implementation(libs.androidx.activity.compose)
}

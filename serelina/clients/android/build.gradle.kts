// L'app Android : une coquille autour de clients/ui.
plugins {
    id("serelina.android-app")
}

android {
    namespace = "fr.candelaresi.serelina.android"

    defaultConfig {
        // À confirmer avant la première publication (HB-002, identifiant d'app) : ensuite, il ne change plus jamais.
        applicationId = "fr.candelaresi.serelina"
        versionCode = 1
        versionName = version.toString()
    }

    buildTypes {
        debug {
            // À côté de l'app publiée sur le même téléphone, et sans réserver l'identifiant final.
            applicationIdSuffix = ".dev"
        }
    }
}

dependencies {
    implementation(projects.clients.ui)
    implementation(libs.androidx.activity.compose)
}

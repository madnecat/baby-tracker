// L'app web (Kotlin compilé en WebAssembly, en bêta) : une coquille autour de clients/ui.
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig

plugins {
    id("serelina.compose-multiplatform")
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "serelina"
        browser {
            commonWebpackConfig {
                outputFileName = "serelina.js"
                // L'adresse que l'API locale autorise (`webOrigin` de local/options.json).
                devServer = (devServer ?: KotlinWebpackConfig.DevServer()).copy(port = 8092)
            }
        }
        binaries.executable()
    }
    sourceSets {
        wasmJsMain.dependencies {
            implementation(projects.clients.ui)
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
            implementation(libs.compose.foundation)
        }
    }
}

package fr.candelaresi.serelina.app

import java.util.Properties

/** La version du backend, écrite au build depuis serelina/gradle.properties. */
object AppVersion {
    val value: String by lazy {
        val props = Properties()
        AppVersion::class.java.getResourceAsStream("/serelina-version.properties")?.use(props::load)
        props.getProperty("version") ?: "dev"
    }
}

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Les niveaux d'API Android, communs à clients/ui et clients/android (docs/v1/veille.md : à relever avant chaque fin août).

/** Celui avec lequel on compile et qu'on cible. Compose Multiplatform 1.13 exige au moins 37.1. */
const val ANDROID_COMPILE_SDK = 37
const val ANDROID_COMPILE_SDK_MINOR = 1

/** Android 8 : la première version avec les icônes adaptatives. */
const val ANDROID_MIN_SDK = 26

/** Java 17, pas 25 comme le backend : les outils d'Android ne lisent pas encore les classes de Java 25. */
val ANDROID_JVM_TARGET = JvmTarget.JVM_17

package fr.candelaresi.serelina.ui.platform

import android.content.res.Resources

/** Celui du système : `Locale.getDefault()` devient la langue choisie dans l'app, sans pays (`provideLanguage`). */
internal actual fun deviceRegion(): String? = Resources.getSystem().configuration.locales[0].country.ifEmpty { null }

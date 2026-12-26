package fr.candelaresi.serelina.ui.time

import android.icu.text.TimeZoneNames
import android.icu.util.ULocale

internal actual fun localizedCity(timeZone: String, language: String): String? =
    TimeZoneNames.getInstance(ULocale(language)).getExemplarLocationName(timeZone)

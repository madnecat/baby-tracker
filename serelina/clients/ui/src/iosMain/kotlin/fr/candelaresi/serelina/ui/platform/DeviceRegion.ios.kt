package fr.candelaresi.serelina.ui.platform

import platform.Foundation.NSLocale
import platform.Foundation.countryCode
import platform.Foundation.currentLocale

internal actual fun deviceRegion(): String? = NSLocale.currentLocale.countryCode

package fr.candelaresi.serelina.ui.time

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.timeZoneWithName

/** « VVV » : la ville type du fuseau, dans la norme des formats de date (UTS 35). */
internal actual fun localizedCity(timeZone: String, language: String): String? {
    val zone = NSTimeZone.timeZoneWithName(timeZone) ?: return null
    val format = NSDateFormatter().apply {
        locale = NSLocale(localeIdentifier = language)
        this.timeZone = zone
        dateFormat = "VVV"
    }
    return format.stringFromDate(NSDate()).ifEmpty { null }
}

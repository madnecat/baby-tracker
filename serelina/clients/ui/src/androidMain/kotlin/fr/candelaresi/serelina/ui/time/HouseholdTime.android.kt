package fr.candelaresi.serelina.ui.time

import kotlinx.datetime.TimeZoneContext

internal actual fun deviceTimeZone(): String = timeZones.currentTimeZone().id

internal actual val timeZones: TimeZoneContext = TimeZoneContext.System

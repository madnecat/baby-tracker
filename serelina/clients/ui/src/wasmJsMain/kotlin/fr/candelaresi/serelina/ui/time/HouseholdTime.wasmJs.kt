@file:OptIn(ExperimentalWasmJsInterop::class)

package fr.candelaresi.serelina.ui.time

import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.zoneinfo.Bundled

private fun browserTimeZone(): String = js("Intl.DateTimeFormat().resolvedOptions().timeZone")

internal actual fun deviceTimeZone(): String = browserTimeZone()

internal actual val timeZones: TimeZoneContext = TimeZoneContext.Bundled

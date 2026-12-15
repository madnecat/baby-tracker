package fr.candelaresi.serelina.app

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Une horloge que le test fait avancer (expiration des liens et des sessions), sans attendre. */
class TestClock(@Volatile var now: Instant = FIXED_CLOCK.instant()) : Clock() {
    fun advance(duration: Duration) {
        now = now.plus(duration)
    }

    override fun instant(): Instant = now

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this
}

package fr.candelaresi.serelina.domain.event

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Le minuteur (B-107) : deux au plus, une tétée à la fois, pauses et côtés tenus par le serveur. */
class TimerTest {
    private fun feed(start: String = "13:00:00", side: String = "left") =
        create(draft(EventType.BREASTFEEDING, start, details = """{"firstSide":"$side"}""")).ok()

    private fun Event.then(action: TimerAction, time: String): Event = Timer.act(this, action, at(time), NOW).ok()

    @Test
    fun `deux minuteurs au plus, jamais deux du meme type`() {
        val sleep = create(draft(EventType.SLEEP)).ok()
        val feed = feed()
        Timer.checkCanStart(EventType.BREASTFEEDING, listOf(sleep)).ok()
        assertEquals(EventProblem.TIMER_LIMIT_REACHED, Timer.checkCanStart(EventType.BREASTFEEDING, listOf(feed)).refusal().problem)
        assertEquals(EventProblem.TIMER_LIMIT_REACHED, Timer.checkCanStart(EventType.OUTING, listOf(sleep, feed)).refusal().problem)
    }

    @Test
    fun `une tetee demarre du cote choisi`() {
        val started = feed()
        assertEquals(Side.LEFT, started.feed.currentSide)
        assertEquals(at("13:00:00"), started.feed.sideSince)
        assertEquals(SideTimes.ZERO, started.feed.sides)
        assertEquals("details.firstSide", create(draft(EventType.BREASTFEEDING)).refusal().field)
    }

    @Test
    fun `pause, reprise, changement de cote, arret`() {
        val done = feed()
            .then(TimerAction.PAUSE, "13:05:00")
            .then(TimerAction.RESUME, "13:07:00")
            .then(TimerAction.SWITCH_SIDE, "13:15:00")
            .then(TimerAction.STOP, "13:27:00")
        assertEquals(at("13:27:00"), done.endedAt)
        // Gauche : 5 min + 8 min ; droite : 12 min ; la pause de 2 min ne compte pas.
        assertEquals(SideTimes(13 * 60, 12 * 60), done.feed.sides)
        assertEquals(listOf(Pause(at("13:05:00"), at("13:07:00"))), done.feed.pauses)
        assertNull(done.feed.currentSide)
        assertNull(done.feed.sideSince)
    }

    @Test
    fun `deux telephones - une pause deja faite ne fait rien, une heure en retard compte comme le dernier changement`() {
        val paused = feed().then(TimerAction.PAUSE, "13:05:00")
        assertEquals(paused, Timer.act(paused, TimerAction.PAUSE, at("13:05:30"), NOW).ok())
        val resumed = paused.then(TimerAction.RESUME, "13:04:00")
        assertEquals(Pause(at("13:05:00"), at("13:05:00")), resumed.feed.pauses.single())
        assertEquals(at("13:05:00"), resumed.feed.sideSince)
    }

    @Test
    fun `un cote voulu deja en cours ne change rien, sinon il prend la suite`() {
        val right = Timer.act(feed(), TimerAction.SWITCH_SIDE, at("13:05:00"), NOW, Side.RIGHT).ok()
        assertEquals(Side.RIGHT, right.feed.currentSide)
        assertEquals(right, Timer.act(right, TimerAction.SWITCH_SIDE, at("13:06:00"), NOW, Side.RIGHT).ok())
    }

    @Test
    fun `arreter en pause ferme la pause, changer de cote en pause garde la pause`() {
        val done = feed()
            .then(TimerAction.PAUSE, "13:10:00")
            .then(TimerAction.SWITCH_SIDE, "13:11:00")
            .then(TimerAction.STOP, "13:12:00")
        assertEquals(SideTimes(600, 0), done.feed.sides)
        assertEquals(Pause(at("13:10:00"), at("13:12:00")), done.feed.pauses.single())
    }

    @Test
    fun `un sommeil ne fait que s'arreter, et une saisie terminee n'a plus de minuteur`() {
        val sleep = create(draft(EventType.SLEEP)).ok()
        assertEquals("action", Timer.act(sleep, TimerAction.PAUSE, at("13:10:00"), NOW).refusal().field)
        val woke = sleep.then(TimerAction.STOP, "13:50:00")
        assertEquals(EventProblem.TIMER_NOT_RUNNING, Timer.act(woke, TimerAction.STOP, at("13:55:00"), NOW).refusal().problem)
        assertEquals("at", Timer.act(sleep, TimerAction.STOP, at("12:00:00"), NOW).refusal().field)
        assertEquals("at", Timer.act(sleep, TimerAction.STOP, at("14:06:00"), NOW).refusal().field)
    }

    @Test
    fun `corriger le cote juste apres le depart (H2_3)`() {
        val corrected = feed().correct(EventChanges(null, null, json("""{"firstSide":"right"}""")), NOW).ok()
        assertEquals(Side.RIGHT, corrected.feed.firstSide)
        assertEquals(Side.RIGHT, corrected.feed.currentSide)
        assertEquals("details.sides", feed().correct(EventChanges(null, null, json("""{"sides":{"left":1}}""")), NOW).refusal().field)
    }

    @Test
    fun `corriger le debut d'une tetee en cours coupe les pauses d'avant`() {
        val moved = feed().then(TimerAction.PAUSE, "13:05:00").then(TimerAction.RESUME, "13:10:00")
            .correct(EventChanges(at("13:07:00"), null, null), NOW).ok()
        assertEquals(Pause(at("13:07:00"), at("13:10:00")), moved.feed.pauses.single())
        assertTrue(moved.isRunning)
    }

    @Test
    fun `raccourcir une tetee terminee garde la repartition des cotes`() {
        val done = feed().then(TimerAction.SWITCH_SIDE, "13:10:00").then(TimerAction.STOP, "13:30:00")
        assertEquals(SideTimes(600, 1200), done.feed.sides)
        val shorter = done.correct(EventChanges(null, at("13:15:00"), null), NOW).ok()
        assertEquals(SideTimes(300, 600), shorter.feed.sides)
    }

    @Test
    fun `pas plus de 20 pauses`() {
        var event = feed()
        repeat(BreastfeedingDetails.MAX_PAUSES) { i ->
            event = event.then(TimerAction.PAUSE, "13:%02d:00".format(i * 2 + 1)).then(TimerAction.RESUME, "13:%02d:30".format(i * 2 + 1))
        }
        assertEquals("action", Timer.act(event, TimerAction.PAUSE, at("13:50:00"), NOW).refusal().field)
    }
}

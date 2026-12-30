package app.pagewalker.domain

import kotlinx.serialization.Serializable

/**
 * Everything the app keeps about the walker, as one small JSON document. How far each route has gone is not stored:
 * [Engine] works it out from the steps per hour and from which route was in hand at that hour.
 */
@Serializable
data class World(
    /** The first day steps count from; -1 before onboarding. */
    val start: Long = -1,
    val days: Map<Long, Day> = emptyMap(),
    /** Every route ever taken out, in order; a finished one stays as the formular's record. */
    val runs: List<Run> = emptyList(),
    /** What was in hand from when (epoch ms); an empty run id means nothing in hand. */
    val hand: List<Hold> = emptyList(),
    /** Stages already opened per run (count from the start, the start page included). */
    val opened: Map<String, Int> = emptyMap(),
    /** How far the run in hand had gone when the walker last looked (km), for «while you were away». */
    val seenKm: Map<String, Double> = emptyMap(),
    /** Stages already told of in a notification, per run. */
    val told: Map<String, Int> = emptyMap(),
    val counter: Counter = Counter(),
    val settings: Settings = Settings(),
    /** Routes to walk next, in order (#16): when the one in hand is walked to the end, the first of them is taken up at that very minute. */
    val queue: List<Queued> = emptyList(),
) {
    fun day(d: Long): Day = days[d] ?: Day()
    fun steps(d: Long): Int = day(d).total

    /** The run in hand now, or null. */
    val inHand: Run? get() = hand.lastOrNull()?.run?.let { id -> runs.firstOrNull { it.id == id } }
    fun run(id: String) = runs.firstOrNull { it.id == id }
}

/**
 * One day's steps from both sources. The day counts the larger of the two, never their sum: a watch and the phone
 * counting the same walk would otherwise count it twice.
 */
@Serializable
data class Day(
    val phone: Int = 0,
    val health: Int = 0,
    val ph: List<Int> = emptyList(),
    val hh: List<Int> = emptyList(),
) {
    val total: Int get() = maxOf(phone, health)
    val hours: List<Int> get() = if (health > phone) hh else ph
}

/** The phone's step counter at the last reading: it counts from the last reboot. */
@Serializable
data class Counter(val value: Long = -1, val at: Long = 0)

/** One walk of a route: started at [startedAt]; scale 10 or 100 for the shorter editions of very long routes. */
@Serializable
data class Run(
    val id: String,
    val route: String,
    val startedAt: Long,
    val scale: Int = 1,
    /** Put aside for good («начать заново» makes a new run). */
    val dropped: Boolean = false,
)

@Serializable
data class Hold(val run: String, val from: Long)

/** A route waiting its turn, in the edition chosen for it. */
@Serializable
data class Queued(val route: String, val scale: Int = 1)

@Serializable
data class Settings(
    val onboarded: Boolean = false,
    /** Height in cm; the stride is taken from it. */
    val height: Int = 170,
    val miles: Boolean = false,
    /** Health Connect is read as well as the phone, from this day; -1 = not used. */
    val healthFrom: Long = -1,
    /** Count with the screen off through a quiet notification. */
    val background: Boolean = true,
    val notify: Boolean = true,
    /** The background note shows today's steps and the way to the next stage; off – one still line, never updated (#6). */
    val liveNote: Boolean = true,
    /** Screens whose one-line first-visit note has been dismissed. */
    val hints: Set<String> = emptySet(),
    /** Steps a day that keep the streak going. */
    val goal: Int = Stats.GOAL,
    /** 0 – dusk (dark), 1 – day (light), 2 – as the phone has it. */
    val theme: Int = 0,
    /** A stage's passage is written on its postcard; off – it goes along as the message (#28). */
    val cardText: Boolean = true,
) {
    /** Metres per step: 0.415 × height, the usual walking estimate. */
    val stride: Double get() = 0.415 * height / 100.0
}

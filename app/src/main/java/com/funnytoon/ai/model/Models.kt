package com.funnytoon.ai.model

import java.util.UUID

enum class Bg(val label: String) {
    SKY("☀️ Sunny Sky"), BEACH("🏖️ Beach"), SPACE("🚀 Space"), KITCHEN("🍳 Kitchen"), FOREST("🌳 Forest")
}

enum class Toon(val label: String, val emoji: String, val pitch: Float) {
    CAT("Captain Whiskers", "🐱", 1.2f),
    ROBOT("Bolt the Robot", "🤖", 0.6f),
    DUCK("Quacky", "🦆", 1.7f),
    MONSTER("Blobby", "👾", 0.5f),
    ALIEN("Zorp", "👽", 1.4f)
}

enum class Anim(val label: String) {
    NONE("None"), BOUNCE("Bounce"), SHAKE("Shake"), WOBBLE("Wobble"), GROW("Grow")
}

enum class Transition(val label: String) {
    NONE("Cut"), FADE("Fade in"), SLIDE("Slide in")
}

enum class Sfx(val label: String) {
    NONE("None"), BOING("Boing"), POP("Pop"), HONK("Honk"), DING("Ding")
}

data class Scene(
    val id: String = UUID.randomUUID().toString(),
    val bg: Bg = Bg.SKY,
    val left: Toon? = Toon.CAT,
    val right: Toon? = null,
    val caption: String = "",
    val dialogue: String = "",
    val speaker: Int = 0,              // 0 = left character talks, 1 = right character talks
    val durationMs: Int = 4000,
    val anim: Anim = Anim.BOUNCE,
    val transition: Transition = Transition.FADE,
    val sfx: Sfx = Sfx.NONE,
    val voicePath: String? = null,     // user's own recording (overrides phone voice)
    val useTts: Boolean = true         // speak dialogue with Android Text-to-Speech
)

data class Project(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "My Funny Cartoon",
    val scenes: List<Scene> = listOf(Scene()),
    val musicPath: String? = null,
    val musicName: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val totalMs: Int get() = scenes.sumOf { it.durationMs }

    /** Which scene is playing at [ms], and how far into that scene we are. */
    fun locate(ms: Int): Pair<Int, Int> {
        var acc = 0
        scenes.forEachIndexed { i, s ->
            if (ms < acc + s.durationMs) return i to (ms - acc)
            acc += s.durationMs
        }
        return scenes.lastIndex to scenes.last().durationMs
    }
}

package elpollo.cats.paint

enum class Outcome { NONE, OK, BAD }

enum class Cats { BOTH, IRINA, HANI }

/** [thickness] i [speed] su isti klizači kao u design/longcat.html. */
data class Look(
    val thickness: Double = 11.0,
    val speed: Double = 5.0,
    val mainCats: Cats = Cats.BOTH,
    val dark: Boolean = true,
)

/** Sve što painter treba da nacrta jedan kadar. Vrijeme [time] je u sekundama. */
sealed interface Scene {
    /** Progres je 0..1, ili null kad IDE ne zna postotak. */
    data class Main(val progress: Double?) : Scene
    data class Build(val progress: Double?, val outcome: Outcome = Outcome.NONE) : Scene
    data object Indexing : Scene
    data class Sync(val progress: Double?, val outcome: Outcome = Outcome.NONE) : Scene

    /** [sinceEvent] je koliko sekundi je prošlo od zadnjeg završenog testa. */
    data class Tests(
        val passed: Int,
        val failed: Int,
        val total: Int,
        val sinceEvent: Double,
        val lastPassed: Boolean,
        val outcome: Outcome = Outcome.NONE,
    ) : Scene

    /** [age] je sekundi od pokretanja aplikacije. */
    data class Run(val age: Double) : Scene
    data class Push(val age: Double, val outcome: Outcome = Outcome.NONE) : Scene
    data class Pull(val age: Double, val outcome: Outcome = Outcome.NONE) : Scene

    /** [waking] je null dok spavaju, inače sekundi od klika. */
    data class Sleep(val waking: Double? = null) : Scene
    data object LongBuild : Scene
}

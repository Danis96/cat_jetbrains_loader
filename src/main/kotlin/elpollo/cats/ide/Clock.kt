package elpollo.cats.ide

/** Vrijeme animacije. Kad je animacija pauzirana stoji na kadru u kojem su mačke vidljive. */
internal object Clock {
    private const val PAUSED_AT = 2.0
    const val FRAME_MS = 33
    private val start = System.nanoTime()

    fun now() = (System.nanoTime() - start) / 1e9
    fun animation() = if (CatSettings.data.paused) PAUSED_AT else now()
}

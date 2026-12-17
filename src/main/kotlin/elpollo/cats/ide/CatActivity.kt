package elpollo.cats.ide

import com.intellij.notification.Notification
import com.intellij.notification.NotificationType
import com.intellij.notification.Notifications
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.WindowManager
import com.intellij.openapi.wm.ex.StatusBarEx
import com.intellij.util.messages.Topic
import elpollo.cats.paint.Outcome
import elpollo.cats.paint.Scene
import javax.swing.Timer

fun interface CatActivityListener {
    fun changed()

    companion object {
        @Topic.AppLevel
        val TOPIC = Topic(CatActivityListener::class.java, Topic.BroadcastDirection.NONE)
    }
}

/** Šta se trenutno dešava u projektu. Stanje se mijenja i čita samo na EDT-u. */
@Service(Service.Level.PROJECT)
class CatActivity(private val project: Project) : Disposable {
    private class Job(val scenario: Scenario, val startedAt: Double)
    private class Result(val outcome: Outcome, val at: Double)
    private class TestRun {
        var passed = 0
        var failed = 0
        var total = 0
        var lastEventAt = -10.0
        var lastPassed = true
        var finishedAt: Double? = null
    }

    private val jobs = LinkedHashMap<Any, Job>()
    private val results = HashMap<Scenario, Result>()
    private var tests: TestRun? = null
    private var launchedAt: Double? = null
    private var asleep = false
    private var wokenAt: Double? = null
    private val slowTick = Timer(1000) { tick() }

    init {
        val bus = project.messageBus.connect(this)
        bus.subscribe(DumbService.DUMB_MODE, object : DumbService.DumbModeListener {
            override fun enteredDumbMode() = started(DumbService.DUMB_MODE, Scenario.INDEXING)
            override fun exitDumbMode() = finished(DumbService.DUMB_MODE, Outcome.NONE)
        })
        bus.subscribe(Notifications.TOPIC, object : Notifications {
            override fun notify(notification: Notification) = gitNotification(notification)
        })
        onEdt { if (DumbService.isDumb(project)) jobs[DumbService.DUMB_MODE] = Job(Scenario.INDEXING, Clock.now()) }
        slowTick.start()
    }

    // ---- Događaji, sa bilo koje niti ----

    fun started(key: Any, scenario: Scenario) = change {
        jobs[key] = Job(scenario, Clock.now())
        results.remove(scenario)
    }

    fun finished(key: Any, outcome: Outcome) = change {
        val job = jobs.remove(key) ?: return@change
        // Pad jednog posla se ne smije izgubiti ako se preklopi s uspjehom omotača istog posla.
        val previous = results[job.scenario]?.takeIf { it.at >= job.startedAt }
        if (outcome != Outcome.NONE && previous?.outcome != Outcome.BAD) results[job.scenario] = Result(outcome, Clock.now())
    }

    fun testsStarted() = change { tests = TestRun() }
    fun testsCounted(count: Int) = change { tests?.let { it.total += count } }
    fun testFinished(passed: Boolean) = change {
        val run = tests ?: return@change
        if (passed) run.passed++ else run.failed++
        run.lastPassed = passed
        run.lastEventAt = Clock.now()
    }
    fun testsFinished() = change { tests?.finishedAt = Clock.now() }
    fun applicationLaunched() = change { launchedAt = Clock.now() }

    /** Git ne javlja neuspjeh kroz Task, nego samo kroz notifikaciju, nekad i nakon kraja Taska. */
    private fun gitNotification(notification: Notification) {
        val id = notification.displayId ?: return
        // Update Project nema Task, pa mu je uspjeh poznat samo odavde.
        if (id in UPDATED) return change {
            jobs.remove(UPDATE_KEY)
            results[Scenario.PULL] = Result(Outcome.OK, Clock.now())
        }
        if (!id.startsWith("git.") || notification.type == NotificationType.INFORMATION) return
        if (notification.type != NotificationType.ERROR && id != "git.push.result" && "conflict" !in id) return
        change {
            for (scenario in listOf(Scenario.PUSH, Scenario.PULL)) {
                val running = jobs.values.any { it.scenario == scenario }
                val justEnded = results[scenario]?.let { Clock.now() - it.at < GIT_GRACE } ?: false
                if (running || justEnded) results[scenario] = Result(Outcome.BAD, Clock.now())
            }
        }
    }

    // ---- Upiti, na EDT-u ----

    /** Scenariji za trake (bez onih iz status bara) koji upravo traju. */
    fun running(): Set<Scenario> = jobs.values.mapTo(mutableSetOf()) { it.scenario }.filterTo(mutableSetOf()) { !it.inStatusBar }

    fun recentOutcome(scenario: Scenario): Outcome =
        results[scenario]?.takeIf { Clock.now() - it.at < RESULT_SECONDS }?.outcome ?: Outcome.NONE

    /** Scena za status bar, ili null kad nema šta da se pokaže. */
    fun widgetScene(): Scene? {
        val now = Clock.now()
        val settings = CatSettings.data
        fun shows(s: Scenario) = settings.shows(s)

        tests?.let { run ->
            val end = run.finishedAt
            val any = run.passed + run.failed > 0
            if (shows(Scenario.TESTS) && (end == null || any && now - end < RESULT_SECONDS)) {
                val outcome = when {
                    end == null -> Outcome.NONE
                    run.failed > 0 -> Outcome.BAD
                    else -> Outcome.OK
                }
                return Scene.Tests(run.passed, run.failed, run.total, now - run.lastEventAt, run.lastPassed, outcome)
            }
        }
        launchedAt?.let { if (shows(Scenario.RUN) && now - it < RESULT_SECONDS) return Scene.Run(now - it) }
        for (scenario in listOf(Scenario.PUSH, Scenario.PULL)) {
            if (!shows(scenario)) continue
            val age = jobs.values.firstOrNull { it.scenario == scenario }?.let { now - it.startedAt }
            val outcome = if (age == null) recentOutcome(scenario) else Outcome.NONE
            if (age == null && outcome == Outcome.NONE) continue
            return if (scenario == Scenario.PUSH) Scene.Push(age ?: 0.0, outcome) else Scene.Pull(age ?: 0.0, outcome)
        }
        val build = jobs.values.filter { it.scenario == Scenario.BUILD }.minOfOrNull { it.startedAt }
        if (build != null) {
            if (shows(Scenario.LONG_BUILD) && now - build > LONG_BUILD_SECONDS) return Scene.LongBuild
        } else if (shows(Scenario.BUILD)) {
            recentOutcome(Scenario.BUILD).let { if (it != Outcome.NONE) return Scene.Build(null, it) }
        }
        if (shows(Scenario.SYNC) && jobs.values.none { it.scenario == Scenario.SYNC }) {
            recentOutcome(Scenario.SYNC).let { if (it != Outcome.NONE) return Scene.Sync(null, it) }
        }
        if (shows(Scenario.SLEEP)) {
            if (asleep) return Scene.Sleep()
            wokenAt?.let { if (now - it < WAKE_SECONDS) return Scene.Sleep(now - it) }
        }
        return null
    }

    fun wake() {
        if (!asleep) return
        asleep = false
        wokenAt = Clock.now()
        publish()
    }

    /** Update Project je korutina bez događaja za početak, pa ga tražimo među pozadinskim procesima. */
    private fun watchUpdate() {
        val statusBar = WindowManager.getInstance().getStatusBar(project) as? StatusBarEx ?: return
        val updating = statusBar.backgroundProcesses.any { it.first.title.startsWith("Update Project") || it.first.title.startsWith("Updating") }
        if (updating) jobs.getOrPut(UPDATE_KEY) { Job(Scenario.PULL, Clock.now()) } else jobs.remove(UPDATE_KEY)
    }

    private fun tick() {
        watchUpdate()
        if (!asleep && service<IdleWatch>().idleSeconds() > IDLE_SECONDS) asleep = true
        publish()
    }

    private fun change(action: () -> Unit) = onEdt {
        action()
        publish()
    }

    private fun publish() = ApplicationManager.getApplication().messageBus.syncPublisher(CatActivityListener.TOPIC).changed()

    private fun onEdt(action: () -> Unit) =
        ApplicationManager.getApplication().invokeLater(action, ModalityState.any()) { project.isDisposed }

    override fun dispose() = slowTick.stop()

    companion object {
        private const val RESULT_SECONDS = 5.0
        private const val WAKE_SECONDS = 2.5
        private const val GIT_GRACE = 3.0
        private const val UPDATE_KEY = "update-project"
        private val UPDATED = setOf("git.project.updated", "git.update.nothing.to.update")

        // Sistemski propertyji služe samo da se scene provjere bez čekanja.
        private val IDLE_SECONDS = Integer.getInteger("irina.hani.idle.seconds", 5 * 60)
        private val LONG_BUILD_SECONDS = Integer.getInteger("irina.hani.long.build.seconds", 2 * 60)

        fun getInstance(project: Project): CatActivity = project.service()
    }
}

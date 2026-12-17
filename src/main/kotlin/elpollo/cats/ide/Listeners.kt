package elpollo.cats.ide

import com.android.tools.idea.gradle.project.build.BuildContext
import com.android.tools.idea.gradle.project.build.BuildStatus
import com.android.tools.idea.gradle.project.build.GradleBuildListener
import com.intellij.execution.ExecutionListener
import com.intellij.execution.process.ProcessHandler
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.execution.testframework.sm.runner.SMTRunnerEventsListener
import com.intellij.execution.testframework.sm.runner.SMTestProxy
import com.intellij.ide.AppLifecycleListener
import com.intellij.ide.ui.LafManager
import com.intellij.ide.ui.LafManagerListener
import com.intellij.openapi.externalSystem.model.task.ExternalSystemTaskId
import com.intellij.openapi.externalSystem.model.task.ExternalSystemTaskNotificationListener
import com.intellij.openapi.externalSystem.model.task.ExternalSystemTaskType
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManagerListener
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import elpollo.cats.paint.Outcome

internal class CatStartup : ProjectActivity {
    override suspend fun execute(project: Project) {
        CatProgressBars.getInstance().start()
        CatActivity.getInstance(project)
    }
}

internal class CatAppListener : AppLifecycleListener {
    override fun appFrameCreated(commandLineArgs: MutableList<String>) = CatProgressBars.getInstance().start()
}

internal class CatLafListener : LafManagerListener {
    override fun lookAndFeelChanged(source: LafManager) = CatProgressBars.getInstance().start()
}

/** Sync i Gradle zadaci koje IDE pokreće kroz External System (npr. testovi). */
internal class GradleTaskListener : ExternalSystemTaskNotificationListener {
    override fun onStart(projectPath: String, id: ExternalSystemTaskId) {
        val scenario = when (id.type) {
            ExternalSystemTaskType.RESOLVE_PROJECT -> Scenario.SYNC
            ExternalSystemTaskType.EXECUTE_TASK -> Scenario.BUILD
            else -> return
        }
        activity(id)?.started(id, scenario)
    }

    override fun onSuccess(projectPath: String, id: ExternalSystemTaskId) = finish(id, Outcome.OK)
    override fun onFailure(projectPath: String, id: ExternalSystemTaskId, exception: Exception) = finish(id, Outcome.BAD)
    override fun onCancel(projectPath: String, id: ExternalSystemTaskId) = finish(id, Outcome.NONE)
    override fun onEnd(projectPath: String, id: ExternalSystemTaskId) = finish(id, Outcome.NONE)

    private fun finish(id: ExternalSystemTaskId, outcome: Outcome) {
        activity(id)?.finished(id, outcome)
    }

    private fun activity(id: ExternalSystemTaskId) = id.findProject()?.takeUnless { it.isDisposed }?.let(CatActivity::getInstance)
}

/** Build iz Android Studija (Make, Run, Assemble). */
internal class AndroidBuildListener(private val project: Project) : GradleBuildListener {
    override fun buildStarted(context: BuildContext) = CatActivity.getInstance(project).started(KEY, Scenario.BUILD)

    override fun buildFinished(status: BuildStatus, context: BuildContext) = CatActivity.getInstance(project).finished(
        KEY,
        when (status) {
            BuildStatus.SUCCESS -> Outcome.OK
            BuildStatus.FAILED -> Outcome.BAD
            else -> Outcome.NONE
        },
    )

    private companion object {
        const val KEY = "android-build"
    }
}

internal class TestListener(project: Project) : SMTRunnerEventsListener {
    private val activity = CatActivity.getInstance(project)

    override fun onTestingStarted(root: SMTestProxy.SMRootTestProxy) = activity.testsStarted()
    override fun onTestingFinished(root: SMTestProxy.SMRootTestProxy) = activity.testsFinished()
    override fun onTestsCountInSuite(count: Int) = activity.testsCounted(count)
    override fun onTestFinished(test: SMTestProxy) {
        if (!test.isIgnored) activity.testFinished(!test.isDefect)
    }

    override fun onTestStarted(test: SMTestProxy) = Unit
    override fun onTestFailed(test: SMTestProxy) = Unit
    override fun onTestIgnored(test: SMTestProxy) = Unit
    override fun onSuiteFinished(suite: SMTestProxy) = Unit
    override fun onSuiteStarted(suite: SMTestProxy) = Unit
    override fun onCustomProgressTestsCategory(categoryName: String?, testCount: Int) = Unit
    override fun onCustomProgressTestStarted() = Unit
    override fun onCustomProgressTestFailed() = Unit
    override fun onCustomProgressTestFinished() = Unit
    override fun onSuiteTreeNodeAdded(testProxy: SMTestProxy) = Unit
    override fun onSuiteTreeStarted(suite: SMTestProxy) = Unit
}

/** Pokretanje aplikacije. Testovi i Gradle zadaci imaju svoje scene. */
internal class LaunchListener(private val project: Project) : ExecutionListener {
    override fun processStarted(executorId: String, env: ExecutionEnvironment, handler: ProcessHandler) {
        val profile = env.runProfile.javaClass.name
        if (NOT_APPS.none { it in profile }) CatActivity.getInstance(project).applicationLaunched()
    }

    private companion object {
        val NOT_APPS = listOf("ExternalSystem", "Gradle", "Test", "JUnit")
    }
}

/** Push i pull prepoznajemo po klasi Taska, jer naslov zavisi od jezika, a Git nema događaj za početak. */
internal class GitTaskListener : ProgressManagerListener {
    override fun beforeTaskStart(task: Task, indicator: ProgressIndicator) {
        activity(task)?.started(System.identityHashCode(task), scenario(task) ?: return)
    }

    override fun afterTaskFinished(task: Task) {
        if (scenario(task) != null) activity(task)?.finished(System.identityHashCode(task), Outcome.OK)
    }

    private fun activity(task: Task) = task.project?.takeUnless { it.isDisposed }?.let(CatActivity::getInstance)

    private fun scenario(task: Task): Scenario? {
        val type = task.javaClass.name
        return when {
            !task.isModal && type.startsWith("com.intellij.dvcs.push.") -> Scenario.PUSH
            type.startsWith("git4idea.") && task.title.startsWith("Pushing") -> Scenario.PUSH
            type.startsWith("git4idea.actions.GitMergeAction") && task.title.startsWith("Pulling") -> Scenario.PULL
            else -> null
        }
    }
}

package elpollo.cats.ide

import com.intellij.ide.ui.laf.darcula.ui.DarculaProgressBarUI
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.wm.IdeFrame
import com.intellij.util.ui.JBUI
import elpollo.cats.paint.CatPainter
import elpollo.cats.paint.Outcome
import elpollo.cats.paint.Scene
import java.awt.Component
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.Window
import javax.swing.JComponent
import javax.swing.JProgressBar
import javax.swing.SwingConstants
import javax.swing.SwingUtilities
import javax.swing.plaf.ComponentUI

class CatProgressBarUI : DarculaProgressBarUI() {
    private var shown = 0.0
    private var lastScenario = Scenario.MAIN
    private val startedAt = System.currentTimeMillis()

    override fun installUI(c: JComponent) {
        super.installUI(c)
        CatProgressBars.getInstance().track(c as JProgressBar)
    }

    // Animira nas zajednički tajmer iz CatProgressBars.
    override fun startAnimationTimer() = Unit
    override fun stopAnimationTimer() = Unit

    override fun getPreferredSize(c: JComponent): Dimension {
        val size = super.getPreferredSize(c)
        if (progressBar.orientation == SwingConstants.HORIZONTAL && scenario() != null) {
            size.height = maxOf(size.height, JBUI.scale(HEIGHT) + c.insets.run { top + bottom })
        }
        return size
    }

    override fun paint(g: Graphics, c: JComponent) {
        CatProgressBars.getInstance().painted()
        val insets = c.insets
        val width = c.width - insets.left - insets.right
        val height = c.height - insets.top - insets.bottom
        val scenario = scenario()
        if (scenario == null || progressBar.orientation != SwingConstants.HORIZONTAL || height < CatPainter.MIN_HEIGHT) {
            if (progressBar.isIndeterminate) updateIndeterminateAnimationIndex(startedAt)
            super.paint(g, c)
            return
        }
        if (c.isOpaque) {
            g.color = c.parent?.background ?: c.background
            g.fillRect(0, 0, c.width, c.height)
        }
        // Visoka traka ne pravi ogromnu mačku; crta se u sredini.
        val drawn = minOf(height, JBUI.scale(MAX_HEIGHT))
        val copy = g.create(insets.left, insets.top + (height - drawn) / 2, width, drawn) as Graphics2D
        CatPainter.paint(copy, width, drawn, scene(scenario), Clock.animation(), CatSettings.data.look())
        copy.dispose()
    }

    private fun scene(scenario: Scenario): Scene {
        val progress = if (progressBar.isIndeterminate) null else smooth(progressBar.percentComplete)
        val outcome = outcome(scenario)
        return when (scenario) {
            Scenario.BUILD -> Scene.Build(progress, outcome)
            Scenario.SYNC -> Scene.Sync(progress, outcome)
            Scenario.INDEXING -> Scene.Indexing
            else -> Scene.Main(progress)
        }
    }

    /** IDE postotak mijenja u skokovima, a tijelo se isteže glatko. */
    private fun smooth(target: Double): Double {
        shown = if (target < shown || target - shown < .004 || CatSettings.data.paused) target else shown + (target - shown) * .2
        return shown
    }

    /** Null znači da crta originalna traka. */
    private fun scenario(): Scenario? {
        val settings = CatSettings.data
        val activities = projects().map(CatActivity::getInstance)
        val running = activities.flatMapTo(mutableSetOf()) { it.running() }
        val scenario = when {
            running.size == 1 -> running.single()
            // Posao je gotov a traka još stoji: pokaži ishod istog scenarija.
            running.isEmpty() && activities.any { it.recentOutcome(lastScenario) != Outcome.NONE } -> lastScenario
            else -> Scenario.MAIN
        }
        lastScenario = scenario
        return scenario.takeIf(settings::shows) ?: Scenario.MAIN.takeIf(settings::shows)
    }

    private fun outcome(scenario: Scenario): Outcome {
        val activities = projects().map(CatActivity::getInstance)
        if (activities.any { scenario in it.running() }) return Outcome.NONE
        return activities.map { it.recentOutcome(scenario) }.firstOrNull { it != Outcome.NONE } ?: Outcome.NONE
    }

    private fun projects(): List<Project> {
        var window: Component? = progressBar?.let(SwingUtilities::getWindowAncestor)
        while (window is Window) {
            (window as? IdeFrame)?.project?.let { return if (it.isDisposed) emptyList() else listOf(it) }
            window = window.owner
        }
        return ProjectManager.getInstance().openProjects.filterNot { it.isDisposed }
    }

    companion object {
        private const val HEIGHT = 30
        private const val MAX_HEIGHT = 40
    }
}

/** UIManager traži statički createUI. Odvojeno je jer Kotlin ne može sakriti onaj iz Darcula klase. */
object CatProgressBarUIFactory {
    @JvmStatic
    fun createUI(@Suppress("UNUSED_PARAMETER") c: JComponent): ComponentUI = CatProgressBarUI()
}

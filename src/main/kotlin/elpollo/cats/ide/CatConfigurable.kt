package elpollo.cats.ide

import com.intellij.openapi.components.service
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.Panel
import com.intellij.ui.dsl.builder.RowLayout
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.dsl.listCellRenderer.textListCellRenderer
import com.intellij.util.ui.JBUI
import elpollo.cats.paint.CatPainter
import elpollo.cats.paint.Cats
import elpollo.cats.paint.Outcome
import elpollo.cats.paint.Scene
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import javax.swing.JComponent
import javax.swing.JSlider
import javax.swing.Timer

class CatConfigurable : Configurable {
    private var draft = CatSettings.data.deepCopy()
    private var loading = false

    private val enabled = JBCheckBox("Uključeno")
    private val paused = JBCheckBox("Pauziraj animaciju")
    private val cats = ComboBox(Cats.entries.toTypedArray()).apply {
        renderer = textListCellRenderer("") {
            when (it) {
                Cats.BOTH -> "Obje"
                Cats.IRINA -> "Samo Irina"
                Cats.HANI -> "Samo Hani"
            }
        }
    }
    private val speed = JSlider(1, 10)
    private val thickness = JSlider(6, 14)
    private val scenarios = Scenario.entries.associateWith { JBCheckBox(it.title) }
    private val previews = Scenario.entries.map(::Preview)
    private val timer = Timer(Clock.FRAME_MS) { previews.forEach { it.repaint() } }

    override fun getDisplayName() = "Irina & Hani"

    override fun createComponent(): JComponent {
        for (box in scenarios.values + enabled + paused) box.addActionListener { changed() }
        cats.addActionListener { changed() }
        speed.addChangeListener { changed() }
        thickness.addChangeListener { changed() }
        reset()
        timer.start()
        return panel {
            row { cell(enabled); cell(paused) }
            row("Glavni loader:") { cell(cats) }
            row("Brzina:") { cell(speed) }
            row("Debljina:") { cell(thickness) }
            group("Trake") {
                for (s in Scenario.entries.filterNot { it.inStatusBar }) scenarioRow(s)
            }
            group("Status bar") {
                for (s in Scenario.entries.filter { it.inStatusBar }) scenarioRow(s)
            }
        }
    }

    private fun Panel.scenarioRow(scenario: Scenario) {
        row {
            cell(scenarios.getValue(scenario))
            cell(previews[scenario.ordinal]).align(AlignX.LEFT)
        }.layout(RowLayout.PARENT_GRID)
    }

    private fun changed() {
        if (loading) return
        draft = CatSettings.Data(
            enabled.isSelected,
            cats.item,
            speed.value,
            thickness.value,
            paused.isSelected,
            scenarios.filterValues { !it.isSelected }.keys.toMutableSet(),
        )
        showState()
    }

    private fun showState() {
        for (box in scenarios.values) box.isEnabled = draft.enabled
        previews.forEach { it.repaint() }
    }

    override fun isModified() = draft != CatSettings.data

    override fun apply() = service<CatSettings>().update(draft)

    override fun reset() {
        loading = true
        draft = CatSettings.data.deepCopy()
        enabled.isSelected = draft.enabled
        paused.isSelected = draft.paused
        cats.item = draft.mainCats
        speed.value = draft.speed
        thickness.value = draft.thickness
        for ((scenario, box) in scenarios) box.isSelected = scenario !in draft.disabledScenarios
        loading = false
        showState()
    }

    override fun disposeUIResources() = timer.stop()

    /** Scenarij u petlji, sa još neprimijenjenim postavkama. */
    private inner class Preview(private val scenario: Scenario) : JComponent() {
        override fun getPreferredSize() = Dimension(JBUI.scale(if (scenario.inStatusBar) 150 else 300), JBUI.scale(30))
        override fun getMinimumSize(): Dimension = preferredSize

        override fun paintComponent(g: Graphics) {
            if (!draft.shows(scenario)) return
            val time = if (draft.paused) 2.0 else Clock.now()
            val copy = g.create() as Graphics2D
            CatPainter.paint(copy, width, height, sample(time), time, draft.look())
            copy.dispose()
        }

        private fun sample(time: Double): Scene {
            val cycle = time % 12
            val progress = (cycle / 8).coerceAtMost(1.0)
            val bad = time % 24 > 12
            val end = if (cycle < 8) Outcome.NONE else if (bad) Outcome.BAD else Outcome.OK
            return when (scenario) {
                Scenario.MAIN -> Scene.Main(progress)
                Scenario.BUILD -> Scene.Build(progress, end)
                Scenario.INDEXING -> Scene.Indexing
                Scenario.SYNC -> Scene.Sync(progress, end)
                Scenario.TESTS -> {
                    val count = cycle.toInt().coerceAtMost(8)
                    val failed = if (bad) count / 3 else 0
                    Scene.Tests(count - failed, failed, 8, if (cycle < 9) cycle % 1 else 1.0, !bad || count % 3 != 0, end)
                }
                Scenario.RUN -> Scene.Run(time % 4)
                Scenario.PUSH -> Scene.Push(cycle, end)
                Scenario.PULL -> Scene.Pull(cycle, end)
                Scenario.SLEEP -> Scene.Sleep(if (cycle < 9.5) null else cycle - 9.5)
                Scenario.LONG_BUILD -> Scene.LongBuild
            }
        }
    }
}

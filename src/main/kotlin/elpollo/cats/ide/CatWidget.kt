package elpollo.cats.ide

import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.CustomStatusBarWidget
import com.intellij.openapi.wm.StatusBar
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.StatusBarWidgetFactory
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.util.Disposer
import com.intellij.util.ui.JBUI
import elpollo.cats.paint.CatPainter
import elpollo.cats.paint.Scene
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.JComponent
import javax.swing.Timer

internal class CatWidgetFactory : StatusBarWidgetFactory {
    override fun getId() = ID
    override fun getDisplayName() = "Irina & Hani"
    override fun createWidget(project: Project): StatusBarWidget = CatWidget(project)

    companion object {
        const val ID = "elpollo.irina-hani"
    }
}

/** Mala scena u status baru. Nevidljiva je dok se ništa ne dešava. */
private class CatWidget(project: Project) : CustomStatusBarWidget {
    private val activity = CatActivity.getInstance(project)
    private var scene: Scene? = null
    private val timer = Timer(Clock.FRAME_MS) { refresh() }

    private val view = object : JComponent() {
        init {
            isVisible = false
            toolTipText = "Irina & Hani"
            addMouseListener(object : MouseAdapter() {
                override fun mouseClicked(e: MouseEvent) = activity.wake()
            })
        }

        override fun getPreferredSize() = Dimension(JBUI.scale(WIDTH), JBUI.scale(HEIGHT))
        override fun getMinimumSize(): Dimension = preferredSize
        override fun getMaximumSize(): Dimension = preferredSize

        override fun paintComponent(g: Graphics) {
            val current = scene ?: return
            val drawn = minOf(height, JBUI.scale(HEIGHT))
            val copy = g.create(0, (height - drawn) / 2, width, drawn) as Graphics2D
            CatPainter.paint(copy, width, drawn, current, Clock.animation(), CatSettings.data.look())
            copy.dispose()
        }
    }

    override fun ID() = CatWidgetFactory.ID
    override fun getComponent(): JComponent = view

    override fun install(statusBar: StatusBar) {
        val connection = ApplicationManager.getApplication().messageBus.connect()
        Disposer.register(this, connection)
        connection.subscribe(CatActivityListener.TOPIC, CatActivityListener { refresh() })
        refresh()
    }

    private fun refresh() {
        scene = activity.widgetScene()
        val visible = scene != null
        if (view.isVisible != visible) {
            view.isVisible = visible
            view.parent?.revalidate()
        }
        if (visible && view.isShowing && !CatSettings.data.paused) timer.start() else timer.stop()
        view.repaint()
    }

    override fun dispose() = timer.stop()

    private companion object {
        const val WIDTH = 150
        const val HEIGHT = 30
    }
}

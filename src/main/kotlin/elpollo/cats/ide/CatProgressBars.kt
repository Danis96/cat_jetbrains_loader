package elpollo.cats.ide

import com.intellij.ide.ui.laf.darcula.ui.DarculaProgressBarUI
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.util.ui.UIUtil
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.AWTEventListener
import java.awt.event.WindowEvent
import java.util.Collections
import java.util.WeakHashMap
import javax.swing.JProgressBar
import javax.swing.Timer
import javax.swing.UIManager

/** Registruje [CatProgressBarUI] umjesto originala, animira vidljive trake i pri gašenju vraća sve kako je bilo. */
@Service(Service.Level.APP)
class CatProgressBars : Disposable {
    private val bars: MutableSet<JProgressBar> = Collections.newSetFromMap(WeakHashMap())
    private var installed = false
    private var original: Any? = null
    private val timer = Timer(Clock.FRAME_MS) { frame() }

    /** Neki prozori (npr. modalni progress) sami postave Darcula UI, mimo UIManagera. */
    private val windows = AWTEventListener { event ->
        if (installed && event is WindowEvent && event.id == WindowEvent.WINDOW_OPENED) adopt(event.window)
    }

    init {
        Toolkit.getDefaultToolkit().addAWTEventListener(windows, AWTEvent.WINDOW_EVENT_MASK)
    }

    /** Sigurno je zvati više puta; nakon promjene teme ponovo preuzima registraciju. */
    fun start() = ApplicationManager.getApplication().invokeLater({ apply() }, ModalityState.any())

    fun settingsChanged() {
        apply()
        bars.toList().forEach {
            it.revalidate()
            it.repaint()
        }
    }

    private fun apply() = if (CatSettings.data.enabled) install() else uninstall()

    private fun install() {
        val current = UIManager.get(UI_ID)
        if (current != FACTORY.name) original = current
        installed = true
        // Klasa ide i pod svojim imenom, jer je UIManager inače ne bi našao u classloaderu plugina.
        UIManager.put(FACTORY.name, FACTORY)
        UIManager.put(UI_ID, FACTORY.name)
        Window.getWindows().forEach(::adopt)
    }

    private fun uninstall() {
        if (!installed) return
        installed = false
        timer.stop()
        if (UIManager.get(UI_ID) == FACTORY.name) {
            UIManager.put(UI_ID, null)
            if (UIManager.get(UI_ID) != original) UIManager.put(UI_ID, original)
        }
        UIManager.put(FACTORY.name, null)
        UIManager.put(FACTORY as Any, null)
        bars.toList().forEach {
            if (it.ui is CatProgressBarUI) it.updateUI()
            it.revalidate()
            it.repaint()
        }
        bars.clear()
    }

    private fun adopt(window: Window) {
        for (bar in UIUtil.findComponentsOfType(window.let { it as? javax.swing.RootPaneContainer }?.rootPane, JProgressBar::class.java)) {
            if (bar.ui?.javaClass != DarculaProgressBarUI::class.java) continue
            bar.setUI(CatProgressBarUI())
            bar.revalidate()
        }
    }

    internal fun track(bar: JProgressBar) {
        bars += bar
    }

    /** Zove se iz paint-a: tajmer radi samo dok se neka traka stvarno crta. */
    internal fun painted() {
        if (!timer.isRunning && !CatSettings.data.paused) timer.start()
    }

    private fun frame() {
        val visible = bars.filter { it.isShowing && it.ui is CatProgressBarUI }
        if (visible.isEmpty() || CatSettings.data.paused) timer.stop() else visible.forEach { it.repaint() }
    }

    override fun dispose() {
        Toolkit.getDefaultToolkit().removeAWTEventListener(windows)
        uninstall()
    }

    companion object {
        private const val UI_ID = "ProgressBarUI"
        private val FACTORY = CatProgressBarUIFactory::class.java
        fun getInstance(): CatProgressBars = service()
    }
}

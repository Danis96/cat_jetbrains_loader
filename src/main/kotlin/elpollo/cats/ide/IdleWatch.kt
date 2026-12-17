package elpollo.cats.ide

import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.event.AWTEventListener

/** Pamti kad je korisnik zadnji put dirnuo miš ili tastaturu u IDE-u. */
@Service(Service.Level.APP)
class IdleWatch : Disposable {
    private var lastInput = Clock.now()
    private val listener = AWTEventListener { lastInput = Clock.now() }

    init {
        Toolkit.getDefaultToolkit().addAWTEventListener(
            listener,
            AWTEvent.KEY_EVENT_MASK or AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK or AWTEvent.MOUSE_WHEEL_EVENT_MASK,
        )
    }

    fun idleSeconds() = Clock.now() - lastInput

    override fun dispose() = Toolkit.getDefaultToolkit().removeAWTEventListener(listener)
}

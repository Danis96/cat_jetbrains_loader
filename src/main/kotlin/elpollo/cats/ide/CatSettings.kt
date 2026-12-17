package elpollo.cats.ide

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.util.ui.StartupUiUtil
import elpollo.cats.paint.Cats
import elpollo.cats.paint.Look

enum class Scenario(val title: String, val inStatusBar: Boolean = false) {
    MAIN("Glavni loader"),
    BUILD("Gradle build (Irina)"),
    INDEXING("Indexing (Hani)"),
    SYNC("Gradle sync (Hani)"),
    TESTS("Testovi (Irina)", true),
    RUN("Pokretanje aplikacije (Hani)", true),
    PUSH("Git push (Irina)", true),
    PULL("Git pull (Hani)", true),
    SLEEP("Miruješ 5 min (obje)", true),
    LONG_BUILD("Build duži od 2 min (Irina)", true),
}

@Service(Service.Level.APP)
@State(name = "IrinaHaniLoader", storages = [Storage("irina-hani-loader.xml")])
class CatSettings : PersistentStateComponent<CatSettings.Data> {
    data class Data(
        var enabled: Boolean = true,
        var mainCats: Cats = Cats.BOTH,
        var speed: Int = 5,
        var thickness: Int = 11,
        var paused: Boolean = false,
        var disabledScenarios: MutableSet<Scenario> = mutableSetOf(),
    ) {
        fun deepCopy() = copy(disabledScenarios = disabledScenarios.toMutableSet())
        fun shows(scenario: Scenario) = enabled && scenario !in disabledScenarios
        fun look() = Look(thickness.toDouble(), speed.toDouble(), mainCats, StartupUiUtil.isDarkTheme)
    }

    @Volatile
    private var data = Data()

    override fun getState() = data

    override fun loadState(state: Data) {
        data = state
    }

    fun update(new: Data) {
        data = new.deepCopy()
        CatProgressBars.getInstance().settingsChanged()
        ApplicationManager.getApplication().messageBus.syncPublisher(CatActivityListener.TOPIC).changed()
    }

    companion object {
        val data: Data get() = service<CatSettings>().data
    }
}

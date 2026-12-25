package com.example.thorshowdown.qa

import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.thorshowdown.MainActivity
import com.example.thorshowdown.ThorShowdownApp
import com.example.thorshowdown.qa.robots.BattleRobot
import com.example.thorshowdown.qa.robots.LoginRobot
import com.example.thorshowdown.qa.robots.MenuRobot
import com.example.thorshowdown.qa.robots.TeamsRobot
import com.example.thorshowdown.showdown.fakes.FakeShowdownServer
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * Sets up one workflow scenario: installs a [FakeAppContainer] before anything uses the app,
 * launches [MainActivity] (both screens), and hands the test its robots and the fake server.
 */
class QaRule(
    private val container: FakeAppContainer = FakeAppContainer(),
) : TestRule {
    private val compose: ComposeTestRule = createEmptyComposeRule()

    /** The scripted Showdown server the app is connected to. */
    val server: FakeShowdownServer get() = container.server

    /** Records the WebView cookie changes the app asked for. */
    val webSession: RecordingWebSession get() = container.webSession

    val login = LoginRobot(compose)
    val menu = MenuRobot(compose)
    val battle = BattleRobot(compose)
    val teams = TeamsRobot(compose)

    /** Logs in as the canary player through the form and waits for the menu. */
    fun logInToMenu() {
        login.assertFormShown()
        login.logIn(Canaries.USERNAME, Canaries.PASSWORD)
        menu.assertShownFor(Canaries.USERNAME)
    }

    private lateinit var scenario: ActivityScenario<MainActivity>

    /**
     * Presses Home on the top screen and waits for the app to go to the background. Home goes to the
     * display that has focus, so the key names the top display: after a tap on the bottom screen,
     * a plain Home would go to the bottom display's own home instead.
     */
    fun pressHomeOnTopScreen() {
        shell(HOME_ON_TOP_SCREEN)
        awaitState(Lifecycle.State.CREATED)
    }

    /** Brings the app back to the front, as the launcher or recents would, and waits until it is resumed. */
    fun returnToApp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.startActivity(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
        )
        awaitState(Lifecycle.State.RESUMED)
    }

    private fun awaitState(state: Lifecycle.State) {
        val deadline = System.currentTimeMillis() + STATE_TIMEOUT_MILLIS
        while (scenario.state != state) {
            check(System.currentTimeMillis() < deadline) { "$STATE_NOT_REACHED $state" }
            Thread.sleep(STATE_POLL_MILLIS)
        }
        compose.waitForIdle()
    }

    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    /** Moments the QA runner screenshots; see [QaCheckpoints]. */
    private val checkpoints = QaCheckpoints(compose)

    fun checkpoint(checkpoint: Enum<*>) = checkpoints.checkpoint(checkpoint)

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement = RuleChain.outerRule(compose).apply(launchingApp(base), description)

    private fun launchingApp(base: Statement): Statement =
        object : Statement() {
            override fun evaluate() {
                ApplicationProvider.getApplicationContext<ThorShowdownApp>().installContainer(container)
                ActivityScenario.launch(MainActivity::class.java).use {
                    scenario = it
                    base.evaluate()
                }
            }
        }

    private companion object {
        const val HOME_ON_TOP_SCREEN = "input -d 0 keyevent KEYCODE_HOME"
        const val STATE_NOT_REACHED = "MainActivity never reached"
        const val STATE_TIMEOUT_MILLIS = 10_000L
        const val STATE_POLL_MILLIS = 100L
    }
}

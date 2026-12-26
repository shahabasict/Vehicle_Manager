package com.vehiclemanager.app.e2e

import android.app.Application
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider

import com.vehiclemanager.app.E2EEntryPoint
import com.vehiclemanager.app.MainActivity
import com.vehiclemanager.domain.logic.InviteCode
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleDraft
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * End-to-end tests: the real app against the Firebase emulators (build with -PuseEmulator=true, emulators running,
 * `adb reverse tcp:8080 tcp:8080` and `adb reverse tcp:9099 tcp:9099`). Data is arranged through the app's own
 * repositories; actions and checks go through the UI.
 */
fun entryPoint(): E2EEntryPoint =
    EntryPointAccessors.fromApplication(ApplicationProvider.getApplicationContext<Application>(), E2EEntryPoint::class.java)

/** Signs out and wipes the emulators before the activity starts. */
class EmulatorResetRule : ExternalResource() {
    override fun before() {
        val ep = entryPoint()
        runBlocking { ep.authRepository().signOut() }
        val app = ApplicationProvider.getApplicationContext<Application>()
        val project = app.getString(com.vehiclemanager.app.R.string.project_id)
        delete("http://127.0.0.1:8080/emulator/v1/projects/$project/databases/(default)/documents")
        delete("http://127.0.0.1:9099/emulator/v1/projects/$project/accounts")
    }

    /** The emulator can answer 499 while the previous test's listeners are still closing, so retry briefly. */
    private fun delete(url: String) {
        var code = 0
        repeat(5) { attempt ->
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = "DELETE"
            code = conn.responseCode
            conn.disconnect()
            if (code == 200) return
            Thread.sleep(500L * (attempt + 1))
        }
        error("DELETE $url -> $code")
    }
}

abstract class E2ETest {
    val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val chain: RuleChain = RuleChain.outerRule(EmulatorResetRule()).around(compose)
    val ep get() = entryPoint()
    val today: LocalDate = LocalDate.now()

    fun signInAs(key: String) = runBlocking { ep.emulatorAuth().signInTestUser(key) }
    fun signOut() = runBlocking { ep.authRepository().signOut() }
    fun me() = ep.authRepository().currentUser.value!!

    fun createVehicle(name: String = "Test Swift", reg: String = "KL01AA0001", fuel: FuelType = FuelType.PETROL, km: Long = 12_000): Vehicle =
        runBlocking {
            val id = ep.vehicleRepository().createVehicle(VehicleDraft(name, reg, VehicleCategory.CAR, fuel, km), InviteCode.generate(), me()).id
            withTimeout(15_000) { ep.vehicleRepository().observeVehicle(id).first { it != null }!! }
        }

    fun addRecord(vehicleId: String, type: DocType, validUntil: LocalDate) = runBlocking {
        ep.complianceRepository().addRecord(vehicleId, ComplianceDraft(type, "POL-TEST-001", "", null, validUntil, ""), me())
    }

    fun addLog(vehicleId: String, title: String, costPaise: Long) = runBlocking {
        ep.logRepository().addLog(vehicleId, LogDraft(LogCategory.SERVICE, title, today, null, costPaise, "", ""), me(), null)
    }
}

private const val TIMEOUT = 20_000L

fun ComposeContentTestRule.waitForTag(tag: String, timeout: Long = TIMEOUT) =
    waitUntil(timeout) { onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

fun ComposeContentTestRule.waitForText(text: String, timeout: Long = TIMEOUT) =
    waitUntil(timeout) { onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

fun ComposeContentTestRule.node(tag: String): SemanticsNodeInteraction {
    waitForTag(tag)
    return onNodeWithTag(tag, useUnmergedTree = true)
}

fun ComposeContentTestRule.tap(tag: String) {
    val n = node(tag)
    runCatching { n.performScrollTo() }
    n.performClick()
}

fun ComposeContentTestRule.type(tag: String, text: String) { node(tag).performTextReplacement(text) }

fun ComposeContentTestRule.assertTagMissing(tag: String) =
    check(onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) { "Expected no node tagged $tag" }

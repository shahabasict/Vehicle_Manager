package com.vehiclemanager.app

import androidx.lifecycle.SavedStateHandle
import com.vehiclemanager.app.auth.SampleData
import com.vehiclemanager.app.auth.SignOutAction
import com.vehiclemanager.app.auth.TestSignIn
import com.vehiclemanager.app.ui.SnackbarController
import com.vehiclemanager.domain.fake.FakeAuthRepository
import com.vehiclemanager.domain.fake.FakeComplianceRepository
import com.vehiclemanager.domain.fake.FakeLogRepository
import com.vehiclemanager.domain.fake.FakeSettingsRepository
import com.vehiclemanager.domain.fake.FakeVehicleRepository
import com.vehiclemanager.domain.fake.FixedClock
import com.vehiclemanager.domain.fake.TestData
import com.vehiclemanager.domain.model.Member
import com.vehiclemanager.domain.model.Role
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

/** Shared fakes for ViewModel tests. Signed in as Test User A by default. */
abstract class VmTest {
    @get:Rule val mainRule = MainDispatcherRule()
    val clock = FixedClock()
    val auth = FakeAuthRepository(TestData.USER_A)
    val vehicles = FakeVehicleRepository(auth)
    val compliance = FakeComplianceRepository()
    val logs = FakeLogRepository()
    val settings = FakeSettingsRepository()
    val snackbar = SnackbarController()
    val owner = Member("A", "Test User A", Role.OWNER)
    val contributor = Member("B", "Test User B", Role.CONTRIBUTOR)
    val viewer = Member("B", "Test User B", Role.VIEWER)

    fun handle(vararg args: Pair<String, Any?>) = SavedStateHandle(mapOf(*args))
    suspend fun nextSnackbar(): String = withTimeout(1_000) { snackbar.messages.first() }
}

class FakeTestSignIn(override val enabled: Boolean = true) : TestSignIn {
    val keys = mutableListOf<String>()
    override suspend fun signIn(key: String) { keys += key }
}

class FakeSignOut : SignOutAction {
    var calls = 0
    override suspend fun signOut() { calls++ }
}

class FakeSampleData(override val available: Boolean = false) : SampleData {
    var loads = 0
    override suspend fun load() { loads++ }
}

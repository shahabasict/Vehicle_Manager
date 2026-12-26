package com.vehiclemanager.data

import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.vehiclemanager.data.emulator.EmulatorAuth
import com.vehiclemanager.data.repository.FirebaseAuthRepository
import com.vehiclemanager.data.repository.FirestoreComplianceRepository
import com.vehiclemanager.data.repository.FirestoreLogRepository
import com.vehiclemanager.data.repository.FirestoreVehicleRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import java.net.HttpURLConnection
import java.net.URL

/**
 * Runs the real repositories against the Firebase emulators on the development computer.
 * Needs: emulators running, `adb reverse tcp:8080 tcp:8080` and `adb reverse tcp:9099 tcp:9099`, and -PuseEmulator=true.
 */
abstract class EmulatorTestBase {
    companion object {
        private val projectId = BuildConfig.FIREBASE_PROJECT_ID
        private val app: FirebaseApp by lazy {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            FirebaseApp.getApps(context).firstOrNull { it.name == "itest" } ?: FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId(projectId)
                    .setApplicationId("1:000000000000:android:0000000000000000")
                    .setApiKey("fake-api-key-emulator-only")
                    .build(),
                "itest",
            )
        }
        val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance(app).apply { useEmulator("127.0.0.1", 9099) } }
        val db: FirebaseFirestore by lazy {
            FirebaseFirestore.getInstance(app).apply {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                    .build()
                useEmulator("127.0.0.1", 8080)
            }
        }
        val authRepo by lazy { FirebaseAuthRepository(auth) }
        val emulatorAuth by lazy { EmulatorAuth(auth, authRepo) }
        val vehicles by lazy { FirestoreVehicleRepository(db, authRepo) }
        val compliance by lazy { FirestoreComplianceRepository(db) }
        val logs by lazy { FirestoreLogRepository(db) }
    }

    @Before
    fun resetEmulators() = runBlocking {
        authRepo.signOut()
        delete("http://127.0.0.1:8080/emulator/v1/projects/$projectId/databases/(default)/documents")
        delete("http://127.0.0.1:9099/emulator/v1/projects/$projectId/accounts")
    }

    suspend fun signIn(key: String) = emulatorAuth.signInTestUser(key)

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
        assertEquals("DELETE $url", 200, code)
    }
}

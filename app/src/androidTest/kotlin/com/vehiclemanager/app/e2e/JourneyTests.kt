package com.vehiclemanager.app.e2e

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vehiclemanager.app.ui.TestTags
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.Role
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JourneyTests : E2ETest() {

    @Test fun createVehicleFromEmptyGarage() {
        compose.tap(TestTags.SIGNIN_TEST_A)
        compose.tap(TestTags.GARAGE_EMPTY_ADD)
        compose.type(TestTags.VF_NAME, "Test Swift")
        compose.type(TestTags.VF_REG, "kl01aa0001")
        compose.type(TestTags.VF_ODOMETER, "12000")
        compose.tap(TestTags.VF_SAVE)
        compose.waitForText("KL01AA0001")
        compose.node(TestTags.VD_TITLE).assert(hasText("Test Swift"))
        compose.tap(TestTags.BACK)
        compose.waitForTag(TestTags.vehicleCard("KL01AA0001"))
    }

    @Test fun documentStatusesAndAttention() {
        signInAs("a")
        val v = createVehicle()
        addRecord(v.id, DocType.INSURANCE, today.plusDays(200))
        addRecord(v.id, DocType.PUCC, today.plusDays(10))
        addRecord(v.id, DocType.TAX, today.minusDays(5))
        compose.tap(TestTags.vehicleCard("KL01AA0001"))
        compose.node(TestTags.docCard(DocType.INSURANCE)).assert(hasAnyDescendant(hasText("Valid")))
        compose.node(TestTags.docCard(DocType.PUCC)).assert(hasAnyDescendant(hasText("Expiring soon")))
        compose.node(TestTags.docCard(DocType.TAX)).assert(hasAnyDescendant(hasText("Expired")))
        compose.tap(TestTags.BACK)
        compose.node(TestTags.GARAGE_ATTENTION).assert(hasAnyDescendant(hasText("Road tax", substring = true)))
    }

    @Test fun serviceLogRaisesOdometer() {
        signInAs("a")
        createVehicle(km = 12_000)
        compose.tap(TestTags.vehicleCard("KL01AA0001"))
        compose.tap(TestTags.vdTab(1))
        compose.tap(TestTags.LOGS_FAB)
        compose.tap(TestTags.lfCategory(LogCategory.SERVICE))
        compose.type(TestTags.LF_TITLE, "Periodic service")
        compose.type(TestTags.LF_ODOMETER, "12500")
        compose.type(TestTags.LF_AMOUNT, "4500")
        compose.tap(TestTags.LF_SAVE)
        compose.waitForText("12,500 km")
        compose.waitForTag(TestTags.logRow("Periodic service"))
    }

    @Test fun secondUserJoinsWithInviteCode() {
        signInAs("a")
        val v = createVehicle()
        signOut()
        compose.tap(TestTags.SIGNIN_TEST_B)
        compose.tap(TestTags.GARAGE_EMPTY_JOIN)
        compose.type(TestTags.JOIN_CODE, v.inviteCode)
        compose.tap(TestTags.JOIN_SUBMIT)
        compose.waitForTag(TestTags.VD_TITLE)
        compose.waitForText("contributor")
        compose.assertTagMissing(TestTags.VD_EDIT)
    }

    @Test fun viewerCannotAddLogs() {
        signInAs("b")
        val bUid = me().uid
        signInAs("a")
        val v = createVehicle()
        signInAs("b")
        runBlocking { ep.vehicleRepository().joinVehicle(v.id, v.inviteCode, me()) }
        signInAs("a")
        runBlocking { ep.vehicleRepository().setMemberRole(v.id, bUid, Role.VIEWER) }
        signInAs("b")
        compose.tap(TestTags.vehicleCard("KL01AA0001"))
        compose.waitForText("viewer")
        compose.tap(TestTags.vdTab(1))
        compose.waitForTag(TestTags.LOGS_EMPTY)
        compose.assertTagMissing(TestTags.LOGS_FAB)
    }

    @Test fun garageSpendTotals() {
        signInAs("a")
        val v1 = createVehicle()
        val v2 = createVehicle(name = "Test Activa", reg = "KL01BB0002")
        addLog(v1.id, "Periodic service", 450_000)
        addLog(v1.id, "Wash", 30_000)
        addLog(v2.id, "Service", 120_000)
        compose.tap(TestTags.GARAGE_SPEND)
        compose.waitForText("₹6,000")
        compose.node(TestTags.GS_TOTAL).assert(hasAnyDescendant(hasText("₹6,000")))
    }

    @Test fun signOutReturnsToSignIn() {
        compose.tap(TestTags.SIGNIN_TEST_A)
        compose.tap(TestTags.GARAGE_SETTINGS)
        compose.tap(TestTags.SETTINGS_SIGN_OUT)
        compose.tap(TestTags.CONFIRM_OK)
        compose.waitForTag(TestTags.SIGNIN_GOOGLE)
    }
}

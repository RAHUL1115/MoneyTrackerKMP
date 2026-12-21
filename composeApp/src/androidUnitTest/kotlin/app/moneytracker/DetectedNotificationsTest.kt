package app.moneytracker

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import app.moneytracker.data.DatabaseManager
import app.moneytracker.data.MoneyRepository
import app.moneytracker.domain.Capture
import app.moneytracker.domain.CaptureStatus
import app.moneytracker.screenshots.ScreenshotRunner
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Alerts for detected payments go away once the payment is added or dismissed, over the app's real database wiring. */
@RunWith(ScreenshotRunner::class)
@Config(sdk = [34], application = Application::class)
class DetectedNotificationsTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private lateinit var repo: MoneyRepository

    @Before fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        repo = DatabaseManager(app).open()
    }

    private fun detect(amount: Int): Capture {
        val sms = "Rs.$amount.00 debited from a/c XX1234 at SWIGGY on 10-03-26"
        val capture = assertNotNull(repo.messageIntake.ingestMessage("SMS", "AD-HDFCBK", sms, 1))
        Notifications.showDetected(app, capture.id, "Spent $amount", "Tap to review and add")
        return capture
    }

    private fun alerts() = manager.activeNotifications.mapNotNull { it.tag }.toSet()

    private fun summaryShown() = manager.activeNotifications.any { it.id == Notifications.ID_DETECTED_SUMMARY }

    @Test fun dismissingRemovesOnlyThatAlertAndTheSummaryGoesWithTheLast() {
        val first = detect(250)
        val second = detect(300)
        repo.captureStore.setCaptureStatus(first.id, CaptureStatus.DISMISSED)
        assertEquals(setOf(second.id), alerts())
        assertTrue(summaryShown())
        repo.captureStore.setCaptureStatus(second.id, CaptureStatus.DISMISSED)
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test fun addingTheEntryRemovesItsAlert() {
        val capture = detect(250)
        val draft = repo.messageIntake.draftFromCapture(capture).copy(accountId = "acc_bank", categoryId = "cat_ex_0")
        repo.entryEditor.save(draft, capture = capture)
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test fun otherNotificationsStay() {
        Notifications.showReminder(app)
        val capture = detect(250)
        repo.captureStore.setCaptureStatus(capture.id, CaptureStatus.DISMISSED)
        assertEquals(listOf(Notifications.CH_REMINDER), manager.activeNotifications.map { it.notification.channelId })
    }
}

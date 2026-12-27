package app.moneytracker.screenshots

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import app.moneytracker.app.Screen
import org.junit.Assert.assertEquals
import org.junit.Test

class NewAccountScrollTest : AccountScrollTest(true)
class ClassicAccountScrollTest : AccountScrollTest(false)

abstract class AccountScrollTest(private val fresh: Boolean) : ScreenshotTest(fresh) {
    @Test fun backKeepsPosition() = checkPosition(false)
    @Test fun saveKeepsPosition() = checkPosition(true)

    private fun checkPosition(save: Boolean) {
        show(Screen.AccountDetail("acc_bank"))
        val list = compose.onAllNodes(hasScrollAction()).onLast()
        list.performTouchInput { swipeUp() }
        compose.waitForIdle()
        fun position() = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        val before = position()
        check(before > 0)
        tap("Electricity")
        if (save) {
            compose.onNode(hasText("Electricity") and hasSetTextAction()).performTextReplacement("Electricity bill")
            compose.onAllNodesWithText("Save", substring = true).onFirst().performClick()
        } else compose.onNodeWithContentDescription(if (fresh) "Close" else "Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(if (save) "Electricity bill" else "Electricity").assertIsDisplayed()
        assertEquals(before, position(), 0.001f)
    }
}

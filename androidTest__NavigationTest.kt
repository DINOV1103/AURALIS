package uz.dinov.auralis

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Onboarding -> asosiy ekran, pastki navigatsiya va til almashtirish (UZ -> EN -> UZ). */
@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @get:Rule
    val permission: GrantPermissionRule = if (Build.VERSION.SDK_INT >= 33)
        GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO) else GrantPermissionRule.grant(Manifest.permission.READ_EXTERNAL_STORAGE)

    private fun waitText(text: String, timeout: Long = 15_000) =
        compose.waitUntil(timeout) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test fun onboardingNavigationAndLanguages() {
        val app = ApplicationProvider.getApplicationContext<AuralisApp>()
        runBlocking { app.container.settings.setOnboardingDone(false); app.container.settings.setLanguage("uz") }
        ActivityScenario.launch(MainActivity::class.java).use {
            waitText("AURALIS'ga xush kelibsiz")
            compose.onAllNodesWithText("Boshlash").onFirst().performClick()
            // Skanerlash: qo'shiq topilsa avtomatik, topilmasa "O'tkazib yuborish"
            compose.waitUntil(30_000) {
                compose.onAllNodesWithText("Bosh sahifa").fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodesWithText("Oʻtkazib yuborish").fetchSemanticsNodes().isNotEmpty()
            }
            if (compose.onAllNodesWithText("Bosh sahifa").fetchSemanticsNodes().isEmpty()) {
                compose.waitUntil(30_000) { compose.onAllNodes(hasText("Oʻtkazib yuborish")).fetchSemanticsNodes().isNotEmpty() }
                compose.onAllNodesWithText("Oʻtkazib yuborish").onFirst().performClick()
            }
            waitText("Bosh sahifa")
            compose.onAllNodesWithText("Kutubxona").onFirst().performClick()
            waitText("Musiqalar")
            compose.onAllNodesWithText("Qidiruv").onFirst().performClick()
            waitText("Qoʻshiq, ijrochi, albom qidiring…")
            compose.onAllNodesWithText("Sozlamalar").onFirst().performClick()
            waitText("TIL")
            compose.onAllNodesWithText("English").onFirst().performClick()
            waitText("Home")
            waitText("LANGUAGE")
            compose.onAllNodesWithText("Русский").onFirst().performClick()
            waitText("Главная")
            compose.onAllNodesWithText("Oʻzbekcha").onFirst().performClick()
            waitText("Bosh sahifa")
            compose.onAllNodesWithText("Bosh sahifa").onFirst().performClick()
            waitText("Bugun qanday kayfiyatdasiz?")
        }
    }
}

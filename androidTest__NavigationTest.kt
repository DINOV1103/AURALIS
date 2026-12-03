package uz.dinov.auralis

import android.Manifest
import android.os.Build
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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

    private fun has(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    /** Matn paydo bo'lishini kutadi; bo'lmasa ekrandagi matnlarni xato xabariga qo'shadi (tashxis uchun). */
    private fun waitText(text: String, timeout: Long = 15_000) {
        try {
            compose.waitUntil(timeout) { has(text) }
        } catch (e: Throwable) {
            val visible = compose.onAllNodes(hasText("", substring = true)).fetchSemanticsNodes()
                .mapNotNull { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString() }
                .take(40).joinToString(" | ")
            throw AssertionError("'$text' topilmadi. Ekranda: $visible", e)
        }
    }

    /** Bosish ro'yxatga olinmasa (animatsiya/qayta kompozitsiya paytida) 3 martagacha qayta bosadi. */
    private fun clickUntil(label: String, expect: String) {
        repeat(3) {
            compose.waitForIdle()
            compose.onAllNodesWithText(label).onFirst().performClick()
            try { compose.waitUntil(5_000) { has(expect) }; return } catch (_: Throwable) {}
        }
        waitText(expect)
    }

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
            clickUntil("Kutubxona", "Musiqalar")
            clickUntil("Qidiruv", "Qoʻshiq, ijrochi, albom qidiring…")
            clickUntil("Sozlamalar", "TIL")
            clickUntil("English", "LANGUAGE")
            waitText("Home")
            clickUntil("Русский", "ЯЗЫК")
            waitText("Главная")
            clickUntil("Oʻzbekcha", "TIL")
            waitText("Bosh sahifa")
            clickUntil("Bosh sahifa", "Bugun qanday kayfiyatdasiz?")
        }
    }
}

package tv.sakura.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the code paths of the app's main journeys so they are compiled ahead of time
 * on install: faster startup and no first-scroll jank. Run `./gradlew :app:generateBaselineProfile`
 * with an emulator or device (API 33+) connected; the result lands in app/src/release/generated.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        startAndWaitForHome()
        scrollHome()
        openDetail()
        scrollExplore()
    }
}

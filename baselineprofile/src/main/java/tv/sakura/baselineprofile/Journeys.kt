package tv.sakura.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

const val PACKAGE = "tv.sakura.app"
private const val TIMEOUT = 20_000L

/** Cold start, then wait until real home content (not skeletons) is on screen. */
fun MacrobenchmarkScope.startAndWaitForHome() {
    pressHome()
    startActivityAndWait()
    device.wait(Until.hasObject(By.res("anime_card")), TIMEOUT)
    // The logo intro covers the app for about two seconds on a cold start.
    device.wait(Until.gone(By.res("intro")), TIMEOUT)
}

/** Fling the home feed down, swipe one poster row sideways, and fling back up. */
fun MacrobenchmarkScope.scrollHome() {
    fun flingList(direction: Direction) {
        val list = device.findObject(By.res("home_list")) ?: return
        list.setGestureMargin(device.displayWidth / 5)
        runCatching { list.fling(direction) }
        device.waitForIdle()
    }
    repeat(2) { flingList(Direction.DOWN) }
    // A poster row: fling it sideways and back.
    val y = device.displayHeight / 2
    repeat(2) {
        device.swipe(device.displayWidth * 4 / 5, y, device.displayWidth / 5, y, 8)
        device.waitForIdle()
    }
    device.swipe(device.displayWidth / 5, y, device.displayWidth * 4 / 5, y, 8)
    device.waitForIdle()
    repeat(3) { flingList(Direction.UP) }
}

/** Open the Explore tab and fling through a few pages of the poster grid. */
fun MacrobenchmarkScope.scrollExplore() {
    device.findObject(By.text("Explore"))?.click() ?: return
    // Genre tiles sit above the posters, so wait for the grid itself.
    device.wait(Until.hasObject(By.res("anime_grid")), TIMEOUT)
    // Look the grid up before every fling: it is rebuilt when results arrive.
    repeat(4) {
        val grid = device.findObject(By.res("anime_grid")) ?: return
        grid.setGestureMargin(device.displayWidth / 5)
        runCatching { grid.fling(Direction.DOWN) }
        device.waitForIdle()
    }
}

/** Open the first poster's detail page, switch its tabs, scroll it, and come back. */
fun MacrobenchmarkScope.openDetail() {
    device.findObject(By.res("anime_card"))?.click() ?: return
    device.wait(Until.hasObject(By.text("More Like This")), TIMEOUT)
    device.waitForIdle()
    listOf("More Like This", "Details", "Episodes").forEach { tab ->
        device.findObject(By.text(tab))?.click()
        device.waitForIdle()
    }
    device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 4, 20)
    device.waitForIdle()
    device.pressBack()
    device.waitForIdle()
}

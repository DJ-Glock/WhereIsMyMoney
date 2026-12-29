package ru.glockapps.whereismymoney.screens.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BackupPickerTest {
    // Use the same composition path so rememberSaveable restores the launcher's registration key.
    private fun ComponentActivity.showPicker(onResult: (SettingsEvent.BackupDatabase) -> Unit): () -> Unit {
        lateinit var launch: () -> Unit
        setContent {
            val action = rememberBackupAction(onResult)
            SideEffect { launch = action }
        }
        return launch
    }

    @Test
    fun `a fresh activity receives the pending save exactly once`() {
        val state = Bundle()
        val requestCode = Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val launch = controller.get().showPicker { error("Old activity received the result") }
            launch()
            val request = shadowOf(controller.get()).nextStartedActivityForResult
            assertEquals(Intent.ACTION_CREATE_DOCUMENT, request.intent.action)
            assertTrue(request.intent.getStringExtra(Intent.EXTRA_TITLE)!!.endsWith(".sqlite3"))
            controller.pause().stop().saveInstanceState(state)
            request.requestCode
        }

        val destination = Uri.parse("content://documents/backup.sqlite3")
        val results = mutableListOf<SettingsEvent.BackupDatabase>()
        Robolectric.buildActivity(ComponentActivity::class.java).setup(state).use { controller ->
            val activity = controller.get()
            assertTrue(activity.activityResultRegistry.dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(destination)))
            activity.showPicker { results.add(it) }
            assertEquals(listOf(SettingsEvent.BackupDatabase(destination, activity.applicationContext)), results)
        }
    }

    @Test
    fun `only the recreated activity handles Save after a configuration change`() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val original = controller.get()
            val launch = original.showPicker { error("Old activity received the result") }
            launch()
            val request = shadowOf(original).nextStartedActivityForResult

            controller.recreate()
            val recreated = controller.get()
            val results = mutableListOf<SettingsEvent.BackupDatabase>()
            recreated.showPicker { results.add(it) }
            val destination = Uri.parse("content://documents/backup.sqlite3")
            recreated.activityResultRegistry.dispatchResult(request.requestCode, Activity.RESULT_OK, Intent().setData(destination))
            assertEquals(listOf(SettingsEvent.BackupDatabase(destination, recreated.applicationContext)), results)
        }
    }

    @Test
    fun `cancelling the picker skips backup`() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val launch = activity.showPicker { error("Cancelled picker started a backup") }
            launch()
            val request = shadowOf(activity).nextStartedActivityForResult
            assertTrue(activity.activityResultRegistry.dispatchResult(request.requestCode, Activity.RESULT_CANCELED, null))
        }
    }
}

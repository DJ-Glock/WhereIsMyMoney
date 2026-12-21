package ru.glockapps.whereismymoney.common.composable

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.res.stringResource
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import ru.glockapps.whereismymoney.R.string as AppText

@RunWith(RobolectricTestRunner::class)
class DateFormattingTest {
    @Test
    @Config(qualifiers = "es-rES")
    fun `scheduled date and calendar heading use the Spanish resources in Compose`() {
        val date = LocalDate.of(2026, 3, 5)
        var plannedDate = ""
        var month = ""

        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            controller.get().setContent {
                val label = stringResource(AppText.planned_date)
                val shortDate = formatShortDate(date)
                val heading = formatToMonthAndYear(date)
                SideEffect {
                    plannedDate = "$label: $shortDate"
                    month = heading
                }
            }

            assertEquals("Fecha prevista: 05/03/2026", plannedDate)
            assertEquals("Marzo de 2026", month)
        }
    }
}

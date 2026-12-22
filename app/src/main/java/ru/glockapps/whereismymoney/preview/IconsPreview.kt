package ru.glockapps.whereismymoney.preview

import android.annotation.SuppressLint
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.glockapps.whereismymoney.model.defaults.AccountIcons.ACCOUNT_ICON_NAMES
import ru.glockapps.whereismymoney.R.drawable as AppIcon

/** Icons being drawn or reviewed: put the new ones here and open [IconsPreview] in Android Studio */
private val iconsToPreview = listOf(
    AppIcon.ic_btn_notifications,
    AppIcon.ic_btn_refresh,
    AppIcon.ic_not_found,
    AppIcon.ic_launcher_foreground,
    AppIcon.ic_launcher_monochrome,
    AppIcon.ic_inc_wrench,
    AppIcon.ic_inc_salary,
    AppIcon.ic_exp_desk,
    AppIcon.ic_inc_office,
    AppIcon.ic_inc_office_alt,
    AppIcon.ic_inc_exchange,
    AppIcon.ic_inc_exchange_rate,
    AppIcon.ic_inc_exchanging,
    AppIcon.ic_inc_coupon,
    AppIcon.ic_inc_contractor,
    AppIcon.ic_inc_apartments,
    AppIcon.ic_inc_acquisition,
    AppIcon.ic_exp_your_trips,
    AppIcon.ic_exp_work,
    AppIcon.ic_exp_work_alt,
    AppIcon.ic_exp_wifi,
    AppIcon.ic_exp_wifi_alt,
    AppIcon.ic_exp_weekend,
    AppIcon.ic_exp_workdays,
    AppIcon.ic_exp_wc,
    AppIcon.ic_exp_water_meter,
    AppIcon.ic_exp_wardrobe,
    AppIcon.ic_exp_wall_art,
    AppIcon.ic_exp_cigarettes,
    AppIcon.ic_exp_vape,
    AppIcon.ic_exp_utilities,
    AppIcon.ic_exp_umbrella,
    AppIcon.ic_exp_tv,
    AppIcon.ic_exp_trending_up,
    AppIcon.ic_exp_travel_luggage_and_bags,
    AppIcon.ic_exp_travel_car,
    AppIcon.ic_exp_travel,
    AppIcon.ic_exp_directions_tram,
    AppIcon.ic_exp_traffic,
    AppIcon.ic_exp_tea,
    AppIcon.ic_exp_taxes1,
    AppIcon.ic_exp_taxes2,
)

/** Background of the account icon circle on the accounts screen */
private val accountCircleColor = Color(0xFF3D4A6B)

/** Each icon large on white and small inside the account circle, as on the accounts screen */
@Preview(backgroundColor = 0xFFFFFFFF, showBackground = true, widthDp = 720)
@Composable
fun IconsPreview() {
    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            iconsToPreview.forEach { Image(painterResource(it), null, modifier = Modifier.size(150.dp)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            iconsToPreview.forEach { AccountCircleIcon(it) }
        }
    }
}

private val buttonIconsToPreview = listOf(
    AppIcon.ic_btn_accounts,
    AppIcon.ic_btn_categories,
    AppIcon.ic_btn_transactions,
    AppIcon.ic_btn_notifications,
    AppIcon.ic_btn_refresh,
    AppIcon.ic_btn_statistics,
    AppIcon.ic_btn_settings,
    AppIcon.ic_btn_help,
    AppIcon.ic_btn_app_menu,
    AppIcon.ic_btn_credits,
)

/** Single-color button icons, tinted: large and 32dp as in the navigation bar */
@Preview(backgroundColor = 0xFFFFFFFF, showBackground = true, widthDp = 720)
@Composable
fun ButtonIconsPreview() {
    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(120.dp, 32.dp).forEach { size ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                buttonIconsToPreview.forEach {
                    Image(
                        painterResource(it),
                        null,
                        modifier = Modifier.size(size),
                        colorFilter = ColorFilter.tint(accountCircleColor),
                    )
                }
            }
        }
    }
}

/** All account icons as they look in the icon picker */
@SuppressLint("DiscouragedApi")
@Preview(backgroundColor = 0xFFFFFFFF, showBackground = true, widthDp = 420)
@Composable
fun AllAccountIconsPreview() {
    val resources = LocalResources.current
    val packageName = LocalContext.current.packageName
    FlowRow(
        modifier = Modifier.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ACCOUNT_ICON_NAMES.forEach { name ->
            val id = resources.getIdentifier(name, "drawable", packageName)
            if (id != 0) AccountCircleIcon(id)
        }
    }
}

@Composable
private fun AccountCircleIcon(@DrawableRes icon: Int) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(accountCircleColor),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon), null, modifier = Modifier.size(36.dp))
    }
}

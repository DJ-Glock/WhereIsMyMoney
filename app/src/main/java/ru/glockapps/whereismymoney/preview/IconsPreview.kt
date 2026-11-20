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
    AppIcon.ic_exp_raven,
    AppIcon.ic_exp_receipt_long,
    AppIcon.ic_exp_restaurant,
    AppIcon.ic_exp_room_service,
    AppIcon.ic_exp_room_service_clean,
    AppIcon.ic_exp_save,
    AppIcon.ic_exp_scene,
    AppIcon.ic_exp_scene_cinema,
    AppIcon.ic_exp_scene_theatre,
    AppIcon.ic_acc_card1,
    AppIcon.ic_acc_card2,
    AppIcon.ic_acc_card3,
    AppIcon.ic_acc_card4,
    AppIcon.ic_exp_server,
    AppIcon.ic_exp_school,
    AppIcon.ic_exp_school_graduation,
    AppIcon.ic_exp_school_high,
    AppIcon.ic_exp_school_college,
    AppIcon.ic_exp_scuba_diving1,
    AppIcon.ic_exp_scuba_diving2,
    AppIcon.ic_exp_scuba_diving_snorkeling,
    AppIcon.ic_exp_self_improvement,
    AppIcon.ic_exp_self_improvement_stairs,
    AppIcon.ic_exp_sell,
    AppIcon.ic_exp_grocery_large,
    AppIcon.ic_exp_shopping_cart,
    AppIcon.ic_exp_shopping_bag,
    AppIcon.ic_exp_shower,
    AppIcon.ic_exp_sim_card,
    AppIcon.ic_exp_smoking_rooms,
    AppIcon.ic_exp_snowmobile,
    AppIcon.ic_exp_sofa,
    AppIcon.ic_exp_spa,
    AppIcon.ic_exp_spa_massage,
    AppIcon.ic_exp_speed,
    AppIcon.ic_exp_sports_esports,
    AppIcon.ic_exp_sports_gymnastics,
    AppIcon.ic_exp_sports_motorsports,
    AppIcon.ic_exp_stethoscope,
    AppIcon.ic_exp_subscription1,
    AppIcon.ic_exp_subscription2,
    AppIcon.ic_exp_subway,
    AppIcon.ic_exp_subway_metro,
    AppIcon.ic_exp_sushi,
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
    AppIcon.ic_btn_statistics,
    AppIcon.ic_btn_settings,
)

/** Single-color button icons, tinted: large and 32dp as in the navigation bar */
@Preview(backgroundColor = 0xFFFFFFFF, showBackground = true, widthDp = 720)
@Composable
fun ButtonIconsPreview() {
    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(120.dp, 32.dp).forEach { size ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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

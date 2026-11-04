package ru.glockapps.whereismymoney.screens.categories

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toColorLong
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.R.string as AppText

/** Duration of the animation that opens the popup */
private const val CATEGORIES_POPUP_ANIMATION_MS = 300

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun CategoriesPopup(
    onDismiss: () -> Unit,
    categories: List<Category>,
    categoryType: CategoryType,
    onSelectCategory: (Int) -> Unit,
) {
    // Starts hidden, so that the grid slides in when the popup appears
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }

    Popup(alignment = Alignment.BottomStart, onDismissRequest = { onDismiss() }) {
        BackHandler { onDismiss() }

        AnimatedVisibility(
            visibleState = visibleState,
            enter = slideInVertically(animationSpec = tween(CATEGORIES_POPUP_ANIMATION_MS)) { it } +
                fadeIn(animationSpec = tween(CATEGORIES_POPUP_ANIMATION_MS)),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .background(colorScheme.background),
                verticalArrangement = Arrangement.Top,
            ) {
                HorizontalDivider(color = colorScheme.primary)
                CategoriesGrid(
                    categories = categories,
                    editingMode = false,
                    categoryType = categoryType,
                    navigateTo = {},
                    onSelectCategory = onSelectCategory,
                )

                BasicButton(
                    text = AppText.cancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                ) {
                    onDismiss()
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun CategoriesDialogPreview() {
    WhereIsMyMoneyTheme {
        CategoriesPopup(
            onDismiss = { },
            categories =
                listOf(
                    Category(
                        name = "Home",
                        position = 1,
                        iconName = "ic_exp_home",
                        colorLong = Color.Yellow.toColorLong()
                    ),
                    Category(
                        name = "Car",
                        position = 2,
                        iconName = "ic_exp_directions_car",
                        colorLong = Color.White.toColorLong()
                    ),
                    Category(
                        name = "Transport",
                        position = 3,
                        iconName = "ic_exp_directions_subway",
                        colorLong = Color.Red.toColorLong()
                    ),
                    Category(
                        name = "Food",
                        position = 4,
                        iconName = "ic_exp_grocery",
                        colorLong = Color.Gray.toColorLong()
                    ),
                    Category(
                        name = "Utilities",
                        position = 5,
                        iconName = "ic_exp_electrical_services",
                        colorLong = Color.DarkGray.toColorLong()
                    ),
                    Category(
                        name = "Restaurants",
                        position = 6,
                        iconName = "ic_exp_restaurant",
                        colorLong = Color.Magenta.toColorLong()
                    ),
                    Category(
                        name = "Travel",
                        position = 7,
                        iconName = "ic_exp_travel_luggage_and_bags",
                        colorLong = Color.Blue.toColorLong()
                    ),
                    Category(
                        name = "Pet",
                        position = 8,
                        iconName = "ic_exp_pets",
                        colorLong = Color.Green.toColorLong()
                    ),
                    Category(
                        name = "Education 1",
                        position = 8,
                        iconName = "ic_exp_school",
                        colorLong = Color.Green.toColorLong()
                    ),
                    Category(
                        name = "Travel 1",
                        position = 9,
                        iconName = "ic_exp_travel_luggage_and_bags",
                        colorLong = Color.Blue.toColorLong()
                    ),
                    Category(
                        name = "Pet 1",
                        position = 10,
                        iconName = "ic_exp_pets",
                        colorLong = Color.Green.toColorLong()
                    ),
                    Category(
                        name = "Education2 ",
                        position = 11,
                        iconName = "ic_exp_school",
                        colorLong = Color.Green.toColorLong()
                    ),
                    Category(
                        name = "Utilities 2",
                        position = 12,
                        iconName = "ic_exp_electrical_services",
                        colorLong = Color.DarkGray.toColorLong()
                    ),
                    Category(
                        name = "Restaurants 2",
                        position = 13,
                        iconName = "ic_exp_restaurant",
                        colorLong = Color.Magenta.toColorLong()
                    ),
                    Category(
                        name = "Travel 2",
                        position = 14,
                        iconName = "ic_exp_travel_luggage_and_bags",
                        colorLong = Color.Blue.toColorLong()
                    ),
                    Category(
                        name = "Pet 2",
                        position = 15,
                        iconName = "ic_exp_pets",
                        colorLong = Color.Green.toColorLong()
                    ),
                ),
            categoryType = CategoryType.EXPENSE,
            onSelectCategory = {},
        )
    }
}

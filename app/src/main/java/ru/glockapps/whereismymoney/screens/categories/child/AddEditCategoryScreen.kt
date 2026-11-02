package ru.glockapps.whereismymoney.screens.categories.child

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.fromColorLong
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.github.skydoves.colorpicker.compose.BrightnessSlider
import com.github.skydoves.colorpicker.compose.ColorEnvelope
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import ru.glockapps.whereismymoney.common.composable.BasicButton
import ru.glockapps.whereismymoney.common.composable.BasicTextField
import ru.glockapps.whereismymoney.common.composable.BasicToolbar
import ru.glockapps.whereismymoney.common.composable.RemoveConfirmationDialog
import ru.glockapps.whereismymoney.common.composable.SimpleConfirmationDialog
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.common.theme.WhereIsMyMoneyTheme
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.navigateOnce
import ru.glockapps.whereismymoney.main.navigateUpOnce
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.defaults.ExpenseIcons.DEFAULT_EXPENSE_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.ExpenseIcons.EXPENSE_ICON_NAMES
import ru.glockapps.whereismymoney.model.defaults.IncomeIcons.DEFAULT_INCOME_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.IncomeIcons.INCOME_ICON_NAMES
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import ru.glockapps.whereismymoney.screens.categories.CategoriesPopup
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCategoryScreen(
    navController: NavController,
    categoryType: CategoryType,
    editedCategoryId: Int? = null,
    parentCategoryId: Int? = null,
    position: Int? = null,
    viewModel: AddEditCategoryViewModel = hiltViewModel(),
) {
    val state: AddEditCategoryState by viewModel.state.collectAsState()
    var loadChildren by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!loadChildren) {
            viewModel.onEvent(AddEditCategoryEvent.SetCategoryType(categoryType))

            editedCategoryId?.let { editedCategoryId ->
                viewModel.onEvent(AddEditCategoryEvent.SetEditingCategory(editedCategoryId))
            }

            parentCategoryId?.let { parentCategoryId ->
                viewModel.onEvent(AddEditCategoryEvent.SetParentCategory(parentCategoryId))
            }

            position?.let { position ->
                viewModel.onEvent(AddEditCategoryEvent.SetPosition(position))
            }

            loadChildren = true
        }
    }

    val navigateUp = { navController.navigateUpOnce() }
    val navigateTo = { routingName: RoutingNames -> navController.navigateOnce(routingName) }
    AddEditCategoryScreenContent(state, viewModel::onEvent, categoryType, navigateUp, navigateTo)
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun AddEditCategoryScreenContent(
    state: AddEditCategoryState,
    onEvent: (AddEditCategoryEvent) -> Unit,
    categoryType: CategoryType,
    navigateUp: () -> Boolean,
    navigateTo: (RoutingNames) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val colorPickerController = rememberColorPickerController()

    val iconNames = when (categoryType) {
        CategoryType.EXPENSE -> EXPENSE_ICON_NAMES
        CategoryType.INCOME -> INCOME_ICON_NAMES
    }

    Scaffold {
        Box(modifier = Modifier.background(color = colorScheme.background)) {
            BackHandler { navigateUp() }

            Column(modifier = Modifier.fillMaxSize()) {
                val title = when (state.editedCategory == null) {
                    true -> when (categoryType) {
                        CategoryType.INCOME -> stringResource(AppText.income_add_category_title)
                        CategoryType.EXPENSE -> stringResource(AppText.expenses_add_category_title)
                    }

                    false -> when (categoryType) {
                        CategoryType.INCOME -> stringResource(AppText.edit_category_title) + " ${state.categoryName}"
                        CategoryType.EXPENSE -> stringResource(AppText.edit_category_title) + " ${state.categoryName}"
                    }
                }

                BasicToolbar(title = title) {
                    if (!state.isChildCategory) {
                        Icon(
                            painter = painterResource(AppIcon.ic_btn_vertical_dots),
                            contentDescription = "",
                            tint = colorScheme.primary,
                            modifier = Modifier
                                .size(48.dp)
                                .padding(4.dp)
                                .clickable {
                                    onEvent(AddEditCategoryEvent.OpenParentContextMenu)
                                }
                        )
                    }

                    if (state.showingParentContextMenu) {
                        AddEditParentCategoryContextMenu(state, onEvent)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(0.85f)) {
                                BasicTextField(
                                    text = "",
                                    value = TextFieldValue(state.categoryName),
                                    onNewValue = { onEvent(AddEditCategoryEvent.SetName(it)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(AppText.expenses_category_name)) },
                                )
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val iconName = state.iconName.ifEmpty {
                                    when (state.categoryType) {
                                        CategoryType.EXPENSE -> DEFAULT_EXPENSE_ICON_NAME
                                        CategoryType.INCOME -> DEFAULT_INCOME_ICON_NAME
                                    }
                                }

                                val tintColor =
                                    when (state.colorLong.compareTo(0) == 0) {
                                        true -> LocalContentColor.current
                                        false -> Color.fromColorLong(state.colorLong)
                                    }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(tintColor)
                                        .clickable {
                                            onEvent(AddEditCategoryEvent.OpenCloseImagePicker)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(getResourceId(iconName)),
                                        contentDescription = "",
                                        modifier = Modifier.size(36.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (state.showingImagePicker) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            val tintColor =
                                when (state.colorLong.compareTo(0) == 0) {
                                    true -> LocalContentColor.current
                                    false -> Color.fromColorLong(state.colorLong)
                                }

                            LazyVerticalGrid(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .size(size = 228.dp),
                                columns = GridCells.FixedSize(76.dp),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                items(iconNames) { iconName ->
                                    Box(
                                        modifier = Modifier
                                            .padding(2.dp)
                                            .size(72.dp)
                                            .clip(CircleShape)
                                            .background(tintColor)
                                            .clickable(
                                                onClick = {
                                                    onEvent(AddEditCategoryEvent.SetIcon(iconName))
                                                },
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(getResourceId(iconName)),
                                            contentDescription = "",
                                            modifier = Modifier.size(48.dp),
                                        )
                                    }
                                }
                            }


                            LazyRow(modifier = Modifier.padding(horizontal = 8.dp)) {
                                items(state.usedColors) { color ->
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RectangleShape)
                                            .background(color)
                                            .padding(8.dp)
                                            .clickable(
                                                onClick = {
                                                    onEvent(AddEditCategoryEvent.SetColor(color))
                                                }
                                            )
                                    )
                                }
                            }

                            Column(modifier = Modifier.fillMaxWidth()) {
                                HsvColorPicker(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .width(200.dp)
                                        .height(200.dp)
                                        .padding(8.dp),
                                    controller = colorPickerController,
                                    initialColor = tintColor,
                                    onColorChanged = { colorEnvelope: ColorEnvelope ->
                                        onEvent(AddEditCategoryEvent.SetColor(colorEnvelope.color))
                                    },
                                )
                                BrightnessSlider(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                        .height(35.dp),
                                    initialColor = tintColor,
                                    controller = colorPickerController,
                                )
                            }
                        }
                    }

                    if (!(state.isChildCategory || state.isAddingCategory)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            val childCategories = state.activeChildCategories.sortedBy { it.position }
                            childCategories.forEach { childCategory ->
                                Row {
                                    Column(
                                        modifier = Modifier.padding(2.dp),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            val tintColor = when (childCategory.colorLong.compareTo(0) == 0) {
                                                true -> LocalContentColor.current
                                                false -> Color.fromColorLong(childCategory.colorLong)
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(tintColor)
                                                    .clickable {
                                                        state.selectedCategory?.let { selectedCategory ->
                                                            navigateTo(
                                                                RoutingNames.EditChildCategoryScreen(
                                                                    categoryId = childCategory.id,
                                                                    parentCategoryId = childCategory.parentCategoryId
                                                                        ?: 0,
                                                                    categoryType = categoryType
                                                                )
                                                            )
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val iconName = childCategory.iconName.ifEmpty {
                                                    when (categoryType) {
                                                        CategoryType.EXPENSE -> DEFAULT_EXPENSE_ICON_NAME
                                                        CategoryType.INCOME -> DEFAULT_INCOME_ICON_NAME
                                                    }
                                                }

                                                Image(
                                                    painter = painterResource(getResourceId(iconName)),
                                                    contentDescription = "",
                                                    modifier = Modifier.size(36.dp),
                                                )
                                            }

                                            Column(modifier = Modifier.fillMaxWidth(0.7f)) {
                                                Text(
                                                    style = Typography.titleLarge,
                                                    text = childCategory.name,
                                                    modifier = Modifier
                                                        .padding(8.dp)
                                                        .fillMaxWidth(),
                                                )
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Absolute.Right
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .padding(4.dp),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Icon(
                                                        painter = painterResource(AppIcon.ic_btn_up),
                                                        contentDescription = "",
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .clickable(
                                                                onClick = {
                                                                    if (childCategory.position > 1 && childCategories.size > 1) {
                                                                        // Position starts from 1, not 0
                                                                        val categoryDown =
                                                                            childCategories[childCategory.position - 2]
                                                                        onEvent(
                                                                            AddEditCategoryEvent.MoveCategory(
                                                                                categoryDown = categoryDown,
                                                                                categoryUp = childCategory
                                                                            )
                                                                        )
                                                                    }
                                                                }
                                                            ),
                                                        tint = colorScheme.primary
                                                    )

                                                    Icon(
                                                        painter = painterResource(AppIcon.ic_btn_down),
                                                        contentDescription = "",
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .clickable(
                                                                onClick = {
                                                                    if (childCategory.position < childCategories.size && childCategories.size > 1) {
                                                                        // Position starts from 1, not 0
                                                                        val categoryUp =
                                                                            childCategories[childCategory.position]
                                                                        onEvent(
                                                                            AddEditCategoryEvent.MoveCategory(
                                                                                categoryDown = childCategory,
                                                                                categoryUp = categoryUp
                                                                            )
                                                                        )
                                                                    }
                                                                }
                                                            ),
                                                        tint = colorScheme.primary
                                                    )
                                                }

                                                Column {
                                                    Icon(
                                                        painter = painterResource(AppIcon.ic_btn_vertical_dots),
                                                        contentDescription = "",
                                                        tint = colorScheme.primary,
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .padding(4.dp)
                                                            .clickable {
                                                                onEvent(
                                                                    AddEditCategoryEvent.OpenChildContextMenu(
                                                                        childCategory
                                                                    )
                                                                )
                                                            }
                                                    )

                                                    if (state.showingChildContextMenu && childCategory == state.selectedCategory) {
                                                        AddEditChildCategoryContextMenu(state, onEvent, navigateTo)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Row {
                                Column(
                                    modifier = Modifier
                                        .padding(2.dp)
                                        .fillMaxWidth()
                                        .clickable(
                                            onClick = {
                                                state.editedCategory?.let { editedCategory ->
                                                    navigateTo(
                                                        RoutingNames.AddChildCategoryScreen(
                                                            categoryType,
                                                            parentCategoryId = editedCategory.id,
                                                            position = childCategories.size + 1
                                                        )
                                                    )
                                                }
                                            }
                                        ),
                                ) {
                                    Row {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(colorScheme.inversePrimary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(AppIcon.ic_btn_plus),
                                                contentDescription = "",
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .padding(4.dp),
                                                tint = colorScheme.primary,
                                            )
                                        }

                                        val text = when (categoryType) {
                                            CategoryType.EXPENSE -> stringResource(AppText.expenses_add_category)
                                            CategoryType.INCOME -> stringResource(AppText.income_add_category)
                                        }
                                        Text(
                                            style = Typography.titleLarge,
                                            text = text,
                                            modifier = Modifier.padding(8.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (state.archivedCategoriesExist) {
                            Column(modifier = Modifier.padding(4.dp)) {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .padding(8.dp)
                                            .clickable {
                                                onEvent(AddEditCategoryEvent.HideShowArchived)
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth(0.5F)) {
                                            Text(
                                                text = stringResource(AppText.archive),
                                                style = Typography.titleMedium,
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.End
                                        ) {
                                            val icon = when (state.showingArchived) {
                                                true -> AppIcon.ic_btn_expand_down
                                                false -> AppIcon.ic_btn_expand_up
                                            }

                                            Icon(
                                                painter = painterResource(icon),
                                                contentDescription = "",
                                                modifier = Modifier
                                                    .size(20.dp),
                                                tint = colorScheme.primary,
                                            )
                                        }
                                    }

                                    if (state.showingArchived) {
                                        Column(modifier = Modifier.padding(4.dp)) {
                                            state.archivedChildCategories.forEach { childCategory ->
                                                Row {
                                                    Column(
                                                        modifier = Modifier.padding(2.dp),
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.fillMaxWidth(),
                                                        ) {
                                                            val tintColor =
                                                                when (childCategory.colorLong.compareTo(0) == 0) {
                                                                    true -> LocalContentColor.current
                                                                    false -> Color.fromColorLong(childCategory.colorLong)
                                                                }

                                                            Box(
                                                                modifier = Modifier
                                                                    .size(48.dp)
                                                                    .clip(CircleShape)
                                                                    .background(tintColor)
                                                                    .clickable {
                                                                        state.selectedCategory?.let { selectedCategory ->
                                                                            navigateTo(
                                                                                RoutingNames.EditChildCategoryScreen(
                                                                                    categoryId = childCategory.id,
                                                                                    parentCategoryId = childCategory.parentCategoryId
                                                                                        ?: 0,
                                                                                    categoryType = categoryType
                                                                                )
                                                                            )
                                                                        }
                                                                    },
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                val iconName = childCategory.iconName.ifEmpty {
                                                                    when (categoryType) {
                                                                        CategoryType.EXPENSE -> DEFAULT_EXPENSE_ICON_NAME
                                                                        CategoryType.INCOME -> DEFAULT_INCOME_ICON_NAME
                                                                    }
                                                                }

                                                                Image(
                                                                    painter = painterResource(getResourceId(iconName)),
                                                                    contentDescription = "",
                                                                    modifier = Modifier.size(36.dp),
                                                                )
                                                            }

                                                            Column(modifier = Modifier.fillMaxWidth(0.8f)) {
                                                                Text(
                                                                    style = Typography.titleLarge,
                                                                    text = childCategory.name,
                                                                    modifier = Modifier
                                                                        .padding(8.dp)
                                                                        .fillMaxWidth(),
                                                                )
                                                            }

                                                            Column(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalAlignment = Alignment.End
                                                            ) {
                                                                Icon(
                                                                    painter = painterResource(AppIcon.ic_btn_vertical_dots),
                                                                    contentDescription = "",
                                                                    tint = colorScheme.primary,
                                                                    modifier = Modifier
                                                                        .size(48.dp)
                                                                        .padding(4.dp)
                                                                        .clickable(
                                                                            onClick = {
                                                                                onEvent(
                                                                                    AddEditCategoryEvent.OpenChildContextMenu(
                                                                                        childCategory
                                                                                    )
                                                                                )
                                                                            }
                                                                        )
                                                                )

                                                                if (state.showingChildContextMenu && childCategory == state.selectedCategory) {
                                                                    AddEditChildCategoryContextMenu(
                                                                        state,
                                                                        onEvent,
                                                                        navigateTo
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        Row {
                            Column(modifier = Modifier.fillMaxWidth(0.5f)) {
                                BasicButton(
                                    text = AppText.cancel,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                ) {
                                    focusManager.clearFocus()
                                    navigateUp()
                                }
                            }

                            Column {
                                BasicButton(
                                    text = AppText.save,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                ) {
                                    focusManager.clearFocus()
                                    onEvent(AddEditCategoryEvent.SaveCategory(navigateUp))
                                }
                            }
                        }
                    }
                }
            }
        }

        state.selectedCategory?.let { selectedCategory ->
            if (state.convertingToCategory) {
                SimpleConfirmationDialog(
                    title = stringResource(AppText.convert_category_to_parent_title, selectedCategory.name),
                    description = stringResource(AppText.convert_category_to_parent_description),
                    onDismissRequest = { onEvent(AddEditCategoryEvent.ConvertToCategoryCancelled) }
                ) { onEvent(AddEditCategoryEvent.ConvertToCategoryConfirmationReceived(selectedCategory)) }
            }

            if (state.archivingCategory) {
                SimpleConfirmationDialog(
                    title = stringResource(AppText.archive_category_title, selectedCategory.name),
                    description = stringResource(AppText.archive_category_description),
                    onDismissRequest = { onEvent(AddEditCategoryEvent.ArchiveCategoryCancelled) },
                ) {
                    // If changed parent - go back (navigateUp)
                    if (selectedCategory == state.editedCategory) {
                        onEvent(AddEditCategoryEvent.ArchiveCategoryConfirmationReceived(selectedCategory, navigateUp))
                    } else {
                        onEvent(AddEditCategoryEvent.ArchiveCategoryConfirmationReceived(selectedCategory))
                    }
                }
            }

            if (state.unarchivingCategory) {
                SimpleConfirmationDialog(
                    title = stringResource(AppText.unarchive_category_title, selectedCategory.name),
                    description = stringResource(AppText.unarchive_category_description),
                    onDismissRequest = { onEvent(AddEditCategoryEvent.UnarchiveCategoryCancelled) },
                ) {
                    // If changed parent - go back (navigateUp)
                    if (selectedCategory == state.editedCategory) {
                        onEvent(
                            AddEditCategoryEvent.UnarchiveCategoryConfirmationReceived(
                                selectedCategory,
                                navigateUp
                            )
                        )
                    } else {
                        onEvent(AddEditCategoryEvent.UnarchiveCategoryConfirmationReceived(selectedCategory))
                    }
                }
            }

            if (state.removingCategory) {
                RemoveConfirmationDialog(
                    title = stringResource(AppText.remove_category_title, selectedCategory.name),
                    description = stringResource(AppText.remove_category_description),
                    onDismissRequest = { onEvent(AddEditCategoryEvent.RemoveCategoryCancelled) },
                    onConfirmation = {
                        // If changed parent - go back (navigateUp)
                        if (selectedCategory == state.editedCategory) {
                            onEvent(
                                AddEditCategoryEvent.RemoveCategoryConfirmationReceived(
                                    selectedCategory,
                                    navigateUp
                                )
                            )
                        } else {
                            onEvent(AddEditCategoryEvent.RemoveCategoryConfirmationReceived(selectedCategory))
                        }
                    }
                )
            }
        }

        if (state.convertingToChildCategory) {
            CategoriesPopup(
                onDismiss = { onEvent(AddEditCategoryEvent.ConvertToChildCategoryCancelled) },
                categories = state.targetCategories,
                categoryType = state.categoryType,
                onSelectCategory = { categoryId ->
                    onEvent(AddEditCategoryEvent.ConvertToChildCategoryConfirmationReceived(categoryId, navigateUp))
                }
            )
        }
    }
}


@Composable
fun AddEditParentCategoryContextMenu(
    state: AddEditCategoryState,
    onEvent: (AddEditCategoryEvent) -> Unit,
) {
    DropdownMenu(
        expanded = state.showingParentContextMenu,
        onDismissRequest = { onEvent(AddEditCategoryEvent.CloseParentContextMenu) },
    ) {
        state.editedCategory?.let { selectedCategory ->
            if (selectedCategory.archived) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(AppText.context_menu_unarchive),
                            style = Typography.labelLarge,
                        )
                    },
                    onClick = {
                        onEvent(AddEditCategoryEvent.UnarchiveCategory(selectedCategory))
                        onEvent(AddEditCategoryEvent.CloseParentContextMenu)
                    },
                )
            } else {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(AppText.context_menu_archive),
                            style = Typography.labelLarge,
                        )
                    },
                    onClick = {
                        onEvent(AddEditCategoryEvent.ArchiveCategory(selectedCategory))
                        onEvent(AddEditCategoryEvent.CloseParentContextMenu)
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.category_context_menu_convert_to_child),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    onEvent(AddEditCategoryEvent.ConvertToChildCategory)
                    onEvent(AddEditCategoryEvent.CloseParentContextMenu)
                },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.context_menu_remove),
                        style = Typography.labelLarge,
                        color = Color.Red,
                    )
                },
                onClick = {
                    onEvent(AddEditCategoryEvent.RemoveCategory(selectedCategory))
                    onEvent(AddEditCategoryEvent.CloseParentContextMenu)
                },
            )
        }
    }
}

@Composable
fun AddEditChildCategoryContextMenu(
    state: AddEditCategoryState,
    onEvent: (AddEditCategoryEvent) -> Unit,
    navigateTo: (RoutingNames) -> Unit
) {
    DropdownMenu(
        expanded = state.showingChildContextMenu,
        onDismissRequest = { onEvent(AddEditCategoryEvent.CloseChildContextMenu) },
    ) {
        state.selectedCategory?.let { selectedCategory ->
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.accounts_context_menu_edit),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    selectedCategory.parentCategoryId?.let { parentCategoryId ->
                        navigateTo(
                            RoutingNames.EditChildCategoryScreen(
                                categoryType = selectedCategory.type,
                                categoryId = selectedCategory.id,
                                parentCategoryId = parentCategoryId
                            )
                        )
                    }
                    onEvent(AddEditCategoryEvent.CloseChildContextMenu)
                },
            )
            if (selectedCategory.archived) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(AppText.context_menu_unarchive),
                            style = Typography.labelLarge,
                        )
                    },
                    onClick = {
                        onEvent(AddEditCategoryEvent.UnarchiveCategory(selectedCategory))
                        onEvent(AddEditCategoryEvent.CloseChildContextMenu)
                    },
                )
            } else {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(AppText.context_menu_archive),
                            style = Typography.labelLarge,
                        )
                    },
                    onClick = {
                        onEvent(AddEditCategoryEvent.ArchiveCategory(selectedCategory))
                        onEvent(AddEditCategoryEvent.CloseChildContextMenu)
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.category_context_menu_convert_to_parent),
                        style = Typography.labelLarge,
                    )
                },
                onClick = {
                    onEvent(AddEditCategoryEvent.ConvertToCategory(selectedCategory))
                    onEvent(AddEditCategoryEvent.CloseChildContextMenu)
                },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(AppText.context_menu_remove),
                        style = Typography.labelLarge,
                        color = Color.Red,
                    )
                },
                onClick = {
                    onEvent(AddEditCategoryEvent.RemoveCategory(selectedCategory))
                    onEvent(AddEditCategoryEvent.CloseChildContextMenu)
                },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AddCategoryScreenPreview() {
    WhereIsMyMoneyTheme {
        AddEditCategoryScreenContent(
            state = AddEditCategoryState(
                categoryName = "Parent category",
                activeChildCategories = listOf(
                    Category(name = "Child cat 1"),
                    Category(name = "Child cat 2", iconName = "ic_exp_beach_access"),
                    Category(name = "Child cat 3", iconName = "ic_exp_cake"),
                ),
                archivedChildCategories = listOf(
                    Category(name = "Child cat a 1"),
                    Category(name = "Child cat a 2", iconName = "ic_exp_beach_access"),
                    Category(name = "Child cat a 3", iconName = "ic_exp_cake"),
                ),
                parentCategoryId = null,
                editedCategory = Category(name = "Parent category"),
                showingArchived = true,
            ),
            onEvent = {},
            navigateUp = { -> true },
            categoryType = CategoryType.EXPENSE,
            navigateTo = {},
        )
    }
}

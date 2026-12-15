package ru.glockapps.whereismymoney.screens.categories

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import ru.glockapps.whereismymoney.common.models.currency.PriceFormatter
import ru.glockapps.whereismymoney.common.theme.Typography
import ru.glockapps.whereismymoney.main.RoutingNames
import ru.glockapps.whereismymoney.main.getResourceId
import ru.glockapps.whereismymoney.model.database.entities.Category
import ru.glockapps.whereismymoney.model.defaults.ExpenseIcons.DEFAULT_EXPENSE_ICON_NAME
import ru.glockapps.whereismymoney.model.defaults.IncomeIcons.DEFAULT_INCOME_ICON_NAME
import ru.glockapps.whereismymoney.model.enums.category.CategoryType
import java.math.BigDecimal
import ru.glockapps.whereismymoney.R.drawable as AppIcon
import ru.glockapps.whereismymoney.R.string as AppText

@Composable
fun CategoriesAndAmountsGrid(
    categoriesAndAmounts: List<Map.Entry<Category, BigDecimal>>,
    editingMode: Boolean,
    currencySymbol: String,
    categoryType: CategoryType,
    navigateTo: (RoutingNames) -> Unit,
    onClickAction: (Int) -> Unit,
    onLongClickAction: (Int) -> Unit,
    onReorder: (List<Category>) -> Unit = {},
) {
    val gridState = rememberLazyGridState()
    val currentOnReorder by rememberUpdatedState(onReorder)

    // Order is changed locally while dragging and saved once the item is dropped
    var order by remember(categoriesAndAmounts) {
        mutableStateOf(categoriesAndAmounts.sortedBy { it.key.position })
    }
    var draggedId by remember { mutableStateOf<Int?>(null) }
    // Center of the dragged item in grid coordinates
    var pointerCenter by remember { mutableStateOf(Offset.Zero) }
    // Bounds of category cells captured on drag start. Grid doesn't scroll and all cells
    // have the same size, so slots stay the same while items are being moved between them
    var slots by remember { mutableStateOf(emptyList<Rect>()) }

    LazyVerticalGrid(
        state = gridState,
        horizontalArrangement = Arrangement.Center,
        columns = GridCells.Adaptive(100.dp),
        modifier = Modifier
            .padding(4.dp)
            .heightIn(max = 10000.dp)
            // Drag is detected on the grid, not on the items: items move while being dragged,
            // so their local coordinates jump and produce wrong drag offsets
            .then(
                if (!editingMode) Modifier else Modifier.pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { touch ->
                            val itemsInfo = gridState.layoutInfo.visibleItemsInfo
                                .filter { it.key is Int }
                                .sortedBy { it.index }
                            if (itemsInfo.size != order.size) return@detectDragGesturesAfterLongPress
                            val cells = itemsInfo.map {
                                Rect(Offset(it.offset.x.toFloat(), it.offset.y.toFloat()), it.size.toSize())
                            }
                            val index = cells.indexOfFirst { it.contains(touch) }
                            if (index < 0) return@detectDragGesturesAfterLongPress
                            slots = cells
                            pointerCenter = cells[index].center
                            draggedId = order[index].key.id
                        },
                        onDrag = { change, dragAmount ->
                            val id = draggedId ?: return@detectDragGesturesAfterLongPress
                            change.consume()
                            pointerCenter += dragAmount
                            val from = order.indexOfFirst { it.key.id == id }
                            val to = slots.indexOfFirst { it.contains(pointerCenter) }
                            if (from >= 0 && to >= 0 && from != to) {
                                order = order.toMutableList().apply { add(to, removeAt(from)) }
                            }
                        },
                        onDragEnd = {
                            if (draggedId != null) {
                                draggedId = null
                                currentOnReorder(order.map { it.key })
                            }
                        },
                        onDragCancel = {
                            if (draggedId != null) {
                                draggedId = null
                                currentOnReorder(order.map { it.key })
                            }
                        },
                    )
                }
            ),
        userScrollEnabled = false
    ) {
        items(order, key = { it.key.id }) { categoryAndAmount ->
            val category = categoryAndAmount.key
            val amount = categoryAndAmount.value
            val isDragged = draggedId == category.id
            val color = when (category.colorLong) {
                0L -> colorScheme.primary
                else -> category.color
            }

            Column(
                modifier = Modifier
                    // Edge items would otherwise be taken over by the system back gesture while dragging
                    .then(if (editingMode) Modifier.systemGestureExclusion() else Modifier)
                    .then(if (isDragged) Modifier.zIndex(1f) else Modifier.animateItem())
                    .graphicsLayer {
                        if (isDragged) {
                            val index = order.indexOfFirst { it.key.id == category.id }
                            slots.getOrNull(index)?.let { slot ->
                                translationX = pointerCenter.x - slot.center.x
                                translationY = pointerCenter.y - slot.center.y
                            }
                            scaleX = 1.1f
                            scaleY = 1.1f
                        }
                    }
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = category.name,
                    style = Typography.bodyMedium,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(color)
                        .combinedClickable(
                            onClick = {
                                when (editingMode) {
                                    true -> navigateTo(
                                        RoutingNames.EditCategoryScreen(
                                            categoryType = category.type,
                                            categoryId = category.id,
                                        )
                                    )

                                    false -> {
                                        onClickAction(category.id)
                                    }
                                }
                            },
                            // In editing mode long press starts dragging instead
                            onLongClick = if (editingMode) null else {
                                { onLongClickAction(category.id) }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val iconName = category.iconName.ifEmpty {
                        when (categoryType) {
                            CategoryType.EXPENSE -> DEFAULT_EXPENSE_ICON_NAME
                            CategoryType.INCOME -> DEFAULT_INCOME_ICON_NAME
                        }
                    }
                    Image(
                        painter = painterResource(getResourceId(iconName)),
                        contentDescription = "",
                        modifier = Modifier.size(48.dp),
                    )
                }
                val expenseText = PriceFormatter.formatPrice(
                    amount,
                    currencySymbol
                )
                Text(
                    text = expenseText,
                    style = Typography.bodyMedium,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (editingMode) {
            item(key = "add") {
                Column(
                    modifier = Modifier.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(AppText.expenses_add_category),
                        style = Typography.bodyMedium,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(colorScheme.inversePrimary)
                            .clickable(
                                onClick = {
                                    val position = categoriesAndAmounts.size + 1
                                    navigateTo(
                                        RoutingNames.AddCategoryScreen(
                                            categoryType,
                                            position = position
                                        )
                                    )
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(AppIcon.ic_btn_plus),
                            contentDescription = "",
                            modifier = Modifier.size(48.dp),
                            tint = colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

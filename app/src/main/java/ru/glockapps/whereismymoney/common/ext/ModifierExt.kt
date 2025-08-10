package ru.glockapps.whereismymoney.common.ext

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

fun Modifier.textButton(): Modifier = this
    .fillMaxWidth()
    .padding(16.dp, 8.dp, 16.dp, 0.dp)

fun Modifier.basicButton(): Modifier = this
    .fillMaxWidth()
    .padding(16.dp, 8.dp)

fun Modifier.appMenuCard(): Modifier = this.padding(8.dp, 4.dp)

fun Modifier.alertDialog(): Modifier = this
    .wrapContentWidth()
    .wrapContentHeight()

fun Modifier.dropdownSelector(): Modifier = this.fillMaxWidth()

fun Modifier.fieldModifier(): Modifier = this
    .fillMaxWidth()
    .padding(16.dp, 4.dp)

fun Modifier.toolbarActions(): Modifier = this.wrapContentSize(Alignment.TopEnd)

fun Modifier.text(): Modifier = this
    .fillMaxWidth()
    .padding(16.dp, 4.dp)

fun Modifier.fillMaxWidthWithSmallPadding(): Modifier = this
    .fillMaxWidth()
    .padding(2.dp, 2.dp)

fun Modifier.smallPadding(): Modifier = this
    .padding(4.dp, 4.dp)

fun Modifier.switch(): Modifier = this.padding(16.dp, 4.dp)

fun Modifier.row(): Modifier = this
    .fillMaxSize()
    .padding(16.dp, 4.dp)

fun Modifier.spacer(): Modifier = this
    .fillMaxWidth()
    .padding(2.dp)

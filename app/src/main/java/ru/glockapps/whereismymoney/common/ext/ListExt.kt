package ru.glockapps.whereismymoney.common.ext

import java.util.Collections

fun <T> List<T>.swapped(first: Int, second: Int): List<T> =
    toMutableList().also { Collections.swap(it, first, second) }

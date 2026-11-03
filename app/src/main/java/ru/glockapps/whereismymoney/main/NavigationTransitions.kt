package ru.glockapps.whereismymoney.main

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

/** Top-level destinations shown in the bottom navigation bar */
private val tabRoutes = listOf(
    // Shows accounts or categories, see MainScreen
    RoutingNames.AccountsScreen::class,
    RoutingNames.TransactionsScreen::class,
    RoutingNames.ScheduledScreen::class,
    RoutingNames.StatisticsScreen::class,
    RoutingNames.SettingsScreen::class,
    RoutingNames.MenuAccountsScreen::class,
    RoutingNames.MenuCategoriesScreen::class,
)

fun NavDestination.isTab(): Boolean = tabRoutes.any { hasRoute(it) }

private const val FADE_THROUGH_DURATION = 300
private const val FADE_THROUGH_OUT_DURATION = 300
private const val SLIDE_DURATION = 300

private val AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch: Boolean
    get() = initialState.destination.isTab() && targetState.destination.isTab()

/*
 * Tab <-> tab: Material "fade through" - old screen quickly fades out, new one fades in
 * with a slight scale-up. Avoids two full screens being cross-faded on top of each other.
 *
 * Everything else (opening/closing details, add/edit screens): horizontal slide.
 */

fun AnimatedContentTransitionScope<NavBackStackEntry>.appEnterTransition(): EnterTransition =
    if (isTabSwitch) fadeThroughIn() else slideIntoContainer(SlideDirection.Start, tween(SLIDE_DURATION))

fun AnimatedContentTransitionScope<NavBackStackEntry>.appExitTransition(): ExitTransition =
    if (isTabSwitch) fadeThroughOut() else slideOutOfContainer(SlideDirection.Start, tween(SLIDE_DURATION)) +
        fadeOut(tween(SLIDE_DURATION))

fun AnimatedContentTransitionScope<NavBackStackEntry>.appPopEnterTransition(): EnterTransition =
    if (isTabSwitch) fadeThroughIn() else slideIntoContainer(SlideDirection.End, tween(SLIDE_DURATION))

fun AnimatedContentTransitionScope<NavBackStackEntry>.appPopExitTransition(): ExitTransition =
    if (isTabSwitch) fadeThroughOut() else slideOutOfContainer(SlideDirection.End, tween(SLIDE_DURATION)) +
        fadeOut(tween(SLIDE_DURATION))

private fun fadeThroughIn(): EnterTransition =
    fadeIn(
        tween(
            durationMillis = FADE_THROUGH_DURATION - FADE_THROUGH_OUT_DURATION,
            delayMillis = FADE_THROUGH_OUT_DURATION,
            easing = LinearOutSlowInEasing,
        ),
    ) + scaleIn(
        initialScale = 0.96f,
        animationSpec = tween(
            durationMillis = FADE_THROUGH_DURATION - FADE_THROUGH_OUT_DURATION,
            delayMillis = FADE_THROUGH_OUT_DURATION,
            easing = FastOutSlowInEasing,
        ),
    )

private fun fadeThroughOut(): ExitTransition =
    fadeOut(tween(durationMillis = FADE_THROUGH_OUT_DURATION, easing = FastOutSlowInEasing))

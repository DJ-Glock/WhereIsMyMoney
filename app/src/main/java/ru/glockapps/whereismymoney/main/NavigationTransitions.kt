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
    RoutingNames.DraftsScreen::class,
    RoutingNames.StatisticsScreen::class,
    RoutingNames.SettingsScreen::class,
    RoutingNames.MenuAccountsScreen::class,
    RoutingNames.MenuCategoriesScreen::class,
    RoutingNames.HelpScreen::class,
    RoutingNames.CreditsScreen::class,
)

fun NavDestination.isTab(): Boolean = tabRoutes.any { hasRoute(it) }

/** All routes of the Add/Edit Transaction screen */
private val transactionEditorRoutes = listOf(
    RoutingNames.AddTransactionForCategoryScreen::class,
    RoutingNames.AddTransactionForAccountScreen::class,
    RoutingNames.EditTransaction::class,
    RoutingNames.EditScheduledTransaction::class,
    RoutingNames.RefundTransaction::class,
    RoutingNames.ReviewBankDraft::class,
)

private fun NavDestination.isTransactionEditor(): Boolean = transactionEditorRoutes.any { hasRoute(it) }

private const val FADE_THROUGH_DURATION = 600

/** Part of [FADE_THROUGH_DURATION] for the old screen, the new one fades in during the rest of it */
private const val FADE_THROUGH_OUT_DURATION = 180
private const val SLIDE_DURATION = 300

private val AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch: Boolean
    get() = initialState.destination.isTab() && targetState.destination.isTab()

/*
 * Tab <-> tab: Material "fade through" - old screen quickly fades out, new one fades in
 * with a slight scale-up. Avoids two full screens being cross-faded on top of each other.
 *
 * Add/Edit Transaction screen: slides up like a sheet over the screen below, which stays in place.
 *
 * Everything else (opening/closing details, add/edit screens): horizontal slide.
 */

fun AnimatedContentTransitionScope<NavBackStackEntry>.appEnterTransition(): EnterTransition = when {
    targetState.destination.isTransactionEditor() ->
        slideIntoContainer(SlideDirection.Up, tween(SLIDE_DURATION)) + fadeIn(tween(SLIDE_DURATION))

    isTabSwitch -> fadeThroughIn()

    else -> slideIntoContainer(SlideDirection.Start, tween(SLIDE_DURATION))
}

fun AnimatedContentTransitionScope<NavBackStackEntry>.appExitTransition(): ExitTransition = when {
    targetState.destination.isTransactionEditor() -> ExitTransition.KeepUntilTransitionsFinished

    isTabSwitch -> fadeThroughOut()

    else -> slideOutOfContainer(SlideDirection.Start, tween(SLIDE_DURATION)) + fadeOut(tween(SLIDE_DURATION))
}

fun AnimatedContentTransitionScope<NavBackStackEntry>.appPopEnterTransition(): EnterTransition = when {
    initialState.destination.isTransactionEditor() -> EnterTransition.None

    isTabSwitch -> fadeThroughIn()

    else -> slideIntoContainer(SlideDirection.End, tween(SLIDE_DURATION))
}

fun AnimatedContentTransitionScope<NavBackStackEntry>.appPopExitTransition(): ExitTransition = when {
    initialState.destination.isTransactionEditor() ->
        slideOutOfContainer(SlideDirection.Down, tween(SLIDE_DURATION)) + fadeOut(tween(SLIDE_DURATION))

    isTabSwitch -> fadeThroughOut()

    else -> slideOutOfContainer(SlideDirection.End, tween(SLIDE_DURATION)) + fadeOut(tween(SLIDE_DURATION))
}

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

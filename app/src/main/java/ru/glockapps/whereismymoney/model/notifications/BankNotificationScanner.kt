package ru.glockapps.whereismymoney.model.notifications

import kotlinx.coroutines.CancellationException

fun interface BankNotificationScanner {
    suspend fun scan(): NotificationScan
}

sealed interface NotificationScan {
    data object Reading : NotificationScan
    data object Disconnected : NotificationScan
    data object Failed : NotificationScan
    data object Paused : NotificationScan
    data class Result(val added: Int = 0, val duplicates: Int = 0, val unrecognized: Int = 0, val errors: Int = 0, val partial: Boolean = false) :
        NotificationScan {
        val total: Int get() = added + duplicates + unrecognized + errors
    }
}

// One unavailable source should not prevent other enabled sources from importing drafts.
internal suspend fun Set<BankNotificationScanner>.scanActiveNotifications(): NotificationScan {
    val reports = map { scanner ->
        try {
            scanner.scan()
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            NotificationScan.Disconnected
        } catch (_: RuntimeException) {
            NotificationScan.Failed
        }
    }
    val results = reports.filterIsInstance<NotificationScan.Result>()
    val failure = reports.firstOrNull { it == NotificationScan.Disconnected || it == NotificationScan.Failed }
    if (results.isEmpty()) return failure ?: NotificationScan.Paused
    return NotificationScan.Result(
        added = results.sumOf { it.added },
        duplicates = results.sumOf { it.duplicates },
        unrecognized = results.sumOf { it.unrecognized },
        errors = results.sumOf { it.errors },
        partial = failure != null || results.any { it.partial },
    )
}

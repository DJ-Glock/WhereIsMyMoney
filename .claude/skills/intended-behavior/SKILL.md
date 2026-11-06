---
name: intended-behavior
description: Behaviour of WhereIsMyMoney that looks like a bug but is intentional. Use when auditing or reviewing the code, searching for bugs, or changing FX rate conversion, balance totals, scheduled transaction sums, or removal of categories and accounts.
---

# Intended behaviour

Do not report these as bugs and do not change them unless the user asks.

## A missing FX rate counts the amount 1:1

When no rate exists for a currency pair, the amount is converted with `FxRate()`, whose rate is 1.0, so it stays in the totals unchanged. This is a feature confirmed by the user, not a bug.

Applies to:
- `sumUpBalance` in `model/database/entities/Account.kt`
- `ScheduledState.toDefaultCurrency` in `screens/scheduled/ScheduledState.kt`

The test `missing exchange rate counts the balance one to one` in `AccountTest.kt` covers this behaviour.

## Removing a category or an account does not recalculate balances

Removing a category or an account also removes its transactions through the foreign key cascade, but account balances stay as they were. This includes the other account of a removed transfer. This is a feature confirmed by the user, not a bug.

Applies to:
- `RemoveCategoryConfirmationReceived` in `screens/categories/child/AddEditCategoryViewModel.kt`
- `ReceivedRemoveAccountConfirmation` in `screens/accounts/view/AccountsViewModel.kt`

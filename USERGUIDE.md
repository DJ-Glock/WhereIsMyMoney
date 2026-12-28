# WhereIsMyMoney User Guide

[Русский](USERGUIDE.ru.md) · [Українська](USERGUIDE.uk.md) · [Deutsch](USERGUIDE.de.md) · [Español](USERGUIDE.es.md)

## Getting started

- **Accounts** shows your accounts, balances, and groups. Tap an account to see its transactions. Swipe right on an active account to add a transaction.
- **Categories** shows a grid of categories for the selected month. Use the toolbar button to switch between **Expenses** and **Income**. Tap a category to add a transaction, or touch and hold it to open its history.
- **Transactions** shows your transaction history. You can search, choose a date range, and filter by account or category.
- **Scheduled** opens the Scheduled transactions screen. It has a list view and a calendar view.
- **Drafts** (page and pencil icon) lists transactions imported from notifications for review.
- **More** → **Statistics** shows a pie chart of expenses or income.
- Use **More** to open **Settings** or go to your accounts or categories.

To choose what opens in the first tab, touch and hold its icon. The app switches between accounts and categories and remembers your choice.

## Accounts

Open the toolbar menu on the **Accounts** screen and choose **Add new account**. Enter a **Name** and set the account options.

- **Type** — Choose **Current** or **Credit**. For a credit account, set a **Credit limit**. The **Accounts** screen shows the remaining credit separately from the balance.
- **Currency** — The currency used for the account’s transactions. It is locked once the account has a regular or scheduled transaction.
- **Country** — The app uses this country’s holiday calendar to determine working days for scheduled transactions. For transfers, it uses the source account’s country.
- **Balance** — The opening balance. To adjust an existing account balance, add a **Correction** transaction.
- **Hidden account** — Excludes the account from balance totals, statistics, and the scheduled balance forecast.
- **Group** — The group in which the account appears.

Open **Account groups** from the accounts toolbar menu to create or rename a group. The app shows a combined balance for the accounts in each group. New accounts belong to the unnamed group by default. You can change the group when editing an account. Removing a group moves its accounts to the default group.

To move accounts or groups, choose **Reorder**, use the up and down arrows, then tap **Finish reordering**.

Touch and hold an account to open its menu. **Archive** moves it to the **Archive** section and keeps its history. **Unarchive** returns it to the active accounts list. **Remove** deletes the account and its transactions.

## Categories and subcategories

On the **Categories** screen, switch to **Expenses** or **Income** and tap the edit icon in the toolbar. Tap **Add** at the end of the grid to create a category. To move a category, touch and hold it, then drag it to its new position.

To create a subcategory, tap its parent category in edit mode, then tap **Add** below the subcategory list. Use the up and down arrows to reorder subcategories.

To make a subcategory a separate category, open its menu in edit mode and select **Convert to category**.

To move a category under another category, open its menu, select **Convert to subcategory**, and choose the new parent. The category and all its subcategories become subcategories of the new parent.

## Adding transactions

On the **Accounts** screen, swipe an active account row to the right. Tap the icon for the transaction type you want — **Expense**, **Income**, **Transfer**, **Refund**, or **Correction**. To start an expense or income from the category grid, tap a category, then choose an account. In the editor, tap the transaction type icon in the toolbar to switch the type of a new transaction.

Enter the amount and choose the required accounts and category. For a new transaction, choose a subcategory if the category has any. To add a note, use the **Note** field. Save with the ⏎ button on the numeric keypad.

When creating a regular expense or income, use the plus button to add another line. Each line has its own category, subcategory, and amount. All lines share the account, transaction type, date, time, and note. **Total** shows the combined amount.

### Transfers between currencies

Selecting two accounts with different currencies displays a **Rate** field. The app uses the manual rate for the pair, the latest downloaded rate, or 1:1 if no rate is available. Tap the rate to edit it with the numeric keypad. Changing the source amount or the rate recalculates the amount credited to the destination account. Editing the credited amount recalculates the rate. In the transaction history, the exchange rate appears above the note for transfers between currencies.

## Scheduled transactions

When adding an expense, income, or transfer, tap the calendar icon in the toolbar. Set the **Planned date** and use **Repeat every** to choose the interval.

**Number of occurrences (0 = unlimited)** includes the first transaction. Enter 1 for a one-time transaction or 0 to repeat indefinitely.

Under **If the date falls on a non-working day**, choose **same day**, **previous working day**, or **next working day**. The default is **same day**. The app checks weekends and the holiday calendar for the account’s country.

In the **Scheduled** tab, use **Show calendar** and **Show list** to switch views. The calendar shows the current and upcoming months, daily totals, monthly **Income** and **Expenses**, and the **Forecast balance** at the end of the selected month. Tap a day to see the transactions scheduled for that date below the totals.

The **Scheduled** tab icon turns gold when a transaction is due. Touch and hold a transaction to open its menu. For the next occurrence in a series, **Confirm** adds the transaction to your history and **Skip** skips it. Both actions advance the schedule.

**Edit** and **Remove** apply to the entire remaining series, even if you open the menu on a later date. Transactions already in your history are unaffected.

## Statistics

The **Statistics** screen opens with a pie chart for the current month. Use **Monthly**, **Yearly**, or **Custom** to change the period. To narrow the results, open the category or account filters and tap **Apply**.

To switch between expenses and income, tap the center of the pie chart.

Tap a category row to highlight it in the chart. Tap the arrow beside a category to open the subcategory breakdown. The arrow beside a subcategory opens its history for the selected period. **All category transactions** opens the history for the entire category.

## Settings

Open **More** → **Settings**. **Default currency** sets the currency used for totals, statistics, and forecasts. You can also use **Backup database** or **Restore database** here.

### Exchange rates

Open **Settings** → **Exchange rates**. **Download from API** is on by default. When you open or return to the app, it fetches the previous day’s rates from Frankfurter if they are missing. Turn this option off to stop all exchange rate requests, including when you change the default currency.

To set your own rate, tap **Add rate** under **Manual exchange rates**. Choose the currencies in **CCY1** and **CCY2**. In **Rate**, enter how many units of the second currency equal one unit of the first. The app adds the inverse rate automatically. Manual rates take precedence over downloaded rates.

### Bank notifications

Notification import and SMS import are separate settings. Both are off by default. Updating the app preserves each setting.

Under **Settings** → **Bank notifications**, tap **Add channel**. Enter a unique name, choose the transaction type and an active account, and enter a pattern. The account determines the currency. Use the arrows to change the order. The first matching channel wins.

For **Transfer**, select different source and destination accounts. `$AMOUNT` is the amount debited. If the currencies differ, check the rate and the amount credited when reviewing the draft. Transfers do not require a category.

Use `$AMOUNT` exactly once and `.*` for arbitrary text. You can leave out `.*` at the end: any text may follow the pattern. If the pattern ends with `$AMOUNT` or `$MERCHANT`, the message must end there too. A line break in the pattern or the message counts as a space. For example, `Your payment of € $AMOUNT to $MERCHANT has been successfully processed.` puts the merchant in the note. Without `$MERCHANT`, the note stays empty. If one notification contains several bank messages, each becomes a separate draft. To let the app split joined text, start the pattern with fixed text rather than `.*`.

We recommend setting the **Decimal separator** manually for each channel. Choose **Dot** if your bank writes amounts as `1234.56` or **Comma** if it uses `1234,56`. With **Detect automatically**, the app can mistake an exchange rate of `92.345` for a transaction amount of `92345`.

Tap **Manage notification access**, grant access in Android settings, then turn on **Import notifications**. A draft appears about 10 seconds after the notification. Notifications from any app can match. To check notifications still in the shade, tap refresh in **Drafts**. In **Drafts**, tap **Review**, check the amount and merchant, choose a category if required and save. Only saving changes your balance. Use **Discard** to skip a draft, for example if you entered the transaction manually.

Under **Expense category rules**, tap **Add rule**. Enter a word or phrase, choose an expense category and optionally a subcategory, then tap **Save**. Rules apply to payments and refunds from all notification sources. Rules search the full notification text, ignoring case. The first match wins. Use the arrows to move a more specific rule like `PAYPAL *EBAY` above `PAYPAL`. Tap a row to edit or delete it.

Separate alternatives with `|`. For example, `REWE|EDEKA|KAUFLAND` matches any of the three stores.

To update suggestions for pending drafts whose notifications are still active, tap refresh in **Drafts**. This does not update drafts created from SMS: choose their category when reviewing them. You can change the suggested category before saving. If the category has subcategories and the rule leaves that field blank, choose one when reviewing the draft.

To stop importing, turn off the switch. To revoke system access, use **Manage notification access**.

**Important** – Starting with Android 15, the system may hide the text of a notification from other apps if it detects a one-time password (OTP). Android can mistake a store number for an OTP. When the text is hidden, WhereIsMyMoney can’t create a draft from that notification.

If your bank sends SMS and Android hides their text in notifications, turn on **Import SMS** and allow SMS access. Only messages received after that are imported. The same channels and rules apply. With both options on, one message still creates a single draft. For some SMS messages containing one-time passwords, Android may delay other apps’ access to the message by **3 hours**.

Under **Check a message**, paste the text of one notification or SMS and tap **Create draft**. If the text matches a channel pattern, the new draft appears in **Drafts**. This works even when automatic import is off.

### Holiday Calendar

Open **More** → **Settings** → **Holiday Calendar**. Tap the plus button labeled **Add calendar entry**, then select the country and date. Leave **Holiday** checked for a holiday, or clear it to mark a working day, such as a working Saturday. Tap the check mark to save the entry.

To import holidays, tap **Download holidays from API**, select a country and year, then tap **Download**. Review the dates from Nager Holidays, exclude any you do not want to import, and tap **Save**. **Hide past holidays** hides past entries in the list.

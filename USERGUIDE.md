# WhereIsMyMoney User Guide

[Русский](USERGUIDE.ru.md) · [Українська](USERGUIDE.uk.md)

## Getting started

- **Accounts** shows your accounts, balances, and groups. Tap an account to see its transactions.
Right swipe to add transaction.
- **Categories** shows a grid of categories for the selected month. The toolbar button switches between **Expenses** and **Incomes**. Tap a category to add a transaction, or touch and hold it to open that category’s history.
- **Transactions** shows your transaction history. You can search, choose a date range, and filter by account or category.
- **Scheduled** opens the Scheduled transactions screen. It has a list view and a calendar view.
- **Statistics** shows a pie chart of expenses or income.
- Use **More** to open **Settings** or go to your accounts or categories.

To choose what opens in the first tab, touch and hold its icon. The app switches between accounts and categories and remembers your choice.

## Accounts

Open the toolbar menu on the **Accounts** screen and choose **Add new account**. Enter a **Name** and set the account options.

- **Type** — Choose **Current** and **Credit**. For a credit account, set a **Credit limit**. The accounts screen shows remaining credit separately from the account balance.
- **Currency** — The currency used for the account’s transactions. It is locked once the account has a regular or scheduled transaction.
- **Country** — The country whose holiday calendar determines working days for scheduled transactions by source account’s country.
- **Balance** — The opening balance. To adjust an existing account balance, add a **Correction** transaction.
- **Hidden account** — Excludes the account from balance totals, statistics, and the scheduled balance forecast.
- **Group** — The group in which the account appears.

Open **Account groups** from the accounts toolbar menu to create or rename a group. The app shows a combined balance for the accounts in each group. New accounts belong to the unnamed group by default. You can change the group when editing an account. Removing a group moves its accounts to the default group.

To move accounts or groups, choose **Reorder**, use the up and down arrows, then tap **Finish reordering**.

Touch and hold an account to open its menu. **Archive** moves it to the **Archive** section and keeps its history. **Unarchive** returns it to the active accounts list. **Remove** deletes the account and its transactions.

## Categories and subcategories

On the categories screen, switch to **Expenses** or **Incomes** and tap the edit icon in the toolbar. In edit mode, tap **Add** at the end of the grid, or touch and hold an existing category and drag it to reorder it.

To create a subcategory, tap its parent category in edit mode, then tap **Add** below the subcategory list. Use the up and down arrows to reorder subcategories.

If you want to move some subcategory into a separate category, in edit mode tap menu button of the subcategory and select **Convert to category**. Similar way you can convert any category into the subcategory by choosing **Convert to subcategory**, any existing subcategories will be moved together with selected category into the chosen category.

## Adding transactions

On the **Accounts** screen, swipe an active account row to the right. Tap the icon for the transaction type you want — **Expense**, **Income**, **Transfer**, **Refund**, or **Correction**. To start an expense or income from the category grid, tap a category, then choose an account. In the editor, tap the transaction type icon in the toolbar to switch the type of a new transaction.

Enter the amount and choose the required accounts and category. For a new transaction, choose a subcategory if the category has any. To add a note, use the **Note** field. Save with the ⏎ button on the numeric keypad.

When creating a regular expense or income, use the plus button to add another line. Each line has its own category, subcategory, and amount. All lines share the account, transaction type, date, time, and note. **Total** shows the combined amount.

### Transfers between currencies

Selecting two accounts with different currencies displays a **Rate** field. The app uses the manual rate for the pair, the latest downloaded rate, or 1:1 if no rate is available. Tap the rate to edit it with the numeric keypad. Changing the source amount or the rate recalculates the amount credited to the destination account. Editing the credited amount recalculates the rate. In the transaction history, the exchange rate appears above the note for transfers between currencies.

## Scheduled transactions

Start adding an expense, income, or transfer and tap the calendar icon in the toolbar. Set the **Planned date**, the **Repeat every** interval, and the **Repeat count (0 - endless)**. Under **If holiday, then add on the**, choose **same day**, **previous working day**, or **next working day**. The default is **same day**. Both working-day options use weekends and the holiday calendar for the account’s country.

In the **Scheduled** tab, use **Show calendar** and **Show list** to switch views. The calendar shows the current and upcoming months, daily totals, monthly **Incomes** and **Expenses**, and the **Forecast balance** at the end of the selected month. Tap a day to select it and see the transactions scheduled for that date below the totals.

The **Scheduled** tab icon turns gold when a transaction is due. Touch and hold a transaction card to open its menu. **Confirm** posts the transaction to your history and advances the series. **Skip** advances the series without posting a transaction. Later occurrences offer **Edit** and **Remove**, which apply to the entire series. You can confirm or skip the next occurrence in each series.

## Statistics

The **Statistics** screen opens with a pie chart for the current month. Use **Monthly**, **Yearly**, or **Custom** to change the period. To narrow the results, open the category or account filters and tap **Apply**.

To switch between expenses and income, tap the center of a pie chart.

Tap a category row to highlight it in the chart. Tap the arrow beside a category to open the subcategory breakdown. The arrow beside a subcategory opens its history for the selected period. **All category transactions** opens the history for the entire category.

## Settings

Open **More** → **Settings**. **Default currency** sets the currency used for totals, statistics, and forecasts. You can also use **Backup database** or **Restore database** here.

### Exchange rates

When the app opens, it checks for downloaded rates for the previous day against the selected default currency and requests them from Frankfurter API when needed. If a rate is unavailable or you want to set your own, tap **Add rate** under **Manual exchange rates**. Choose currencies in **CCY1** and **CCY2**. In **Rate**, enter how many units of the second currency equal one unit of the first. The app adds the inverse rate automatically. Manual rates take precedence over downloaded rates.

### Holiday Calendar

Open **More** → **Settings** → **Holiday Calendar**. Tap the plus button labeled **Add calendar entry**, then select the country and date. Leave **Holiday** checked for a holiday, or clear it to mark a working day, such as a working Saturday. Tap the check mark to save the entry.

To import holidays, tap **Download holidays from API**, select a country and year, then tap **Download**. Review the dates from Nager Holidays, exclude any you do not want to import, and tap **Save**. **Hide past holidays** hides past entries in the list.

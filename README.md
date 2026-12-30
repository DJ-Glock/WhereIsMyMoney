[![Android CI](https://github.com/DJ-Glock/WhereIsMyMoney/actions/workflows/android.yml/badge.svg)](https://github.com/DJ-Glock/WhereIsMyMoney/actions/workflows/android.yml)

# WhereIsMyMoney

[Русский](README.ru.md) · [Українська](README.uk.md) · [Deutsch](README.de.md) · [Español](README.es.md)

WhereIsMyMoney is an Android app for tracking personal finances across multiple currencies, managing accounts, scheduling transactions, and viewing spending statistics.

The app works offline and stores your financial data on your device. You can back up and import data manually. The app does not sync data between devices.

[Privacy](PRIVACY.MD)

WhereIsMyMoney was inspired by personal finance applications such as CoinKeeper, MoneyWiz and 1Money.

The goal of this project is to provide a free and open-source alternative for managing personal finances.

WhereIsMyMoney is an independent project and is not affiliated with, endorsed by, or sponsored by any of these applications
or their respective owners.

All trademarks belong to their respective owners.

## External APIs

The app uses the internet to download exchange rates and holidays.

- **[Frankfurter API](https://frankfurter.dev/)** provides daily exchange rates. When you open or return to the app, it downloads the previous day’s rates for your default currency if they are missing.
- **[Nager API](https://nagerholidays.com/api)** provides holidays by country and year. Downloads are manual. Under **Settings → Holiday Calendar**, tap **Download holidays from API** below the **Hide past holidays** checkbox. Choose a country and year, then tap **Download**. You can remove unwanted dates before saving.

## Sign APK

On Windows, open PowerShell 5.1 or later in the project root. Install Android SDK Build Tools if needed.

**One-time setup.** If `signing.local.psd1` is missing, copy `signing.example.psd1` to `signing.local.psd1`. Set the absolute path to your release keystore and the key alias. Git ignores the local file. Keep passwords out of it.

```powershell
@{
    KeyStore = 'D:\Keys\release.jks'
    KeyAlias = 'release'
}
```

**Sign the APK.** Extract the unsigned APK if it came in a ZIP archive. Run the following command with the path to your APK and enter the password when prompted.

```powershell
.\sign-release.ps1 .\app-release-unsigned.apk
```

The script verifies the signature and prints the SHA-256 digests of the signing certificate and the signed APK. It reads the version from the APK and saves the signed copy next to the original, for example `WhereIsMyMoney-1.3.1.apk`. It never overwrites an existing file.

## AI usage
All icons in WhereIsMyMoney were generated with the help of two AI tools, Claude and ChatGPT.
Most of the code was initially written manually. However, due to lack of free time, in November 2026 I started using AI tools to add new features and fix old bugs.

## License

Copyright © 2025–2026 Denis Kurashko

SPDX-License-Identifier: GPL-3.0-only

WhereIsMyMoney is free software. You may redistribute it and modify it under the terms of version 3 of the GNU General Public License as published by the Free Software Foundation.

The program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY, including the implied warranties of MERCHANTABILITY and FITNESS FOR A PARTICULAR PURPOSE.

The license covers the project's original source code and artwork. See the [full license](LICENSE) and [third-party notices](THIRD_PARTY_NOTICES.md).

## Repo
https://github.com/DJ-Glock/WhereIsMyMoney

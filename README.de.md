# WhereIsMyMoney

[English](README.md) · [Русский](README.ru.md) · [Українська](README.uk.md) · [Español](README.es.md)

Mit WhereIsMyMoney für Android kannst du deine Finanzen in mehreren Währungen verwalten, Konten führen, Buchungen planen und deine Ausgaben auswerten.

Die App funktioniert offline und speichert deine Finanzdaten auf deinem Gerät. Du kannst die Datenbank manuell sichern und wiederherstellen. Eine Synchronisierung zwischen Geräten ist nicht vorgesehen.

[Datenschutz](PRIVACY.de.MD)

Die Finanz-Apps CoinKeeper, MoneyWiz und 1Money haben mich zu WhereIsMyMoney inspiriert.

Ziel des Projekts ist es, eine kostenlose Open-Source-Alternative für die Verwaltung der eigenen Finanzen anzubieten.

WhereIsMyMoney ist ein unabhängiges Projekt und steht in keiner Verbindung zu den genannten Apps oder deren Anbietern. Das Projekt wird von diesen weder unterstützt noch gesponsert.

Alle Marken gehören ihren jeweiligen Inhabern.

## Externe APIs

Die App nutzt das Internet, um Wechselkurse und Feiertage abzurufen.

- Die [Frankfurter API](https://frankfurter.dev/) liefert tägliche Wechselkurse. Wenn du die App öffnest oder zu ihr zurückkehrst, lädt sie die Kurse des Vortags für deine Standardwährung herunter, sofern sie noch fehlen.
- Die [Nager API](https://nagerholidays.com/api) liefert Feiertage nach Land und Jahr. Öffne **Einstellungen** → **Feiertagskalender** und tippe unter **Vergangene Feiertage ausblenden** auf **Feiertage über die API laden**. Wähle Land und Jahr aus und tippe auf **Herunterladen**. Vor dem Speichern kannst du einzelne Tage vom Import ausschließen.

## APK signieren

Öffne unter Windows PowerShell 5.1 oder neuer im Stammverzeichnis des Projekts. Installiere bei Bedarf die Android SDK Build Tools.

**Einmalige Einrichtung.** Falls `signing.local.psd1` fehlt, kopiere `signing.example.psd1` nach `signing.local.psd1`. Trage den absoluten Pfad zu deinem Keystore und den Alias des Release-Schlüssels ein. Git ignoriert die lokale Datei. Speichere darin keine Passwörter.

```powershell
@{
    KeyStore = 'D:\Keys\release.jks'
    KeyAlias = 'release'
}
```

**APK signieren.** Entpacke die APK, falls sie in einem ZIP-Archiv liegt. Führe den folgenden Befehl mit dem Pfad zur unsignierten APK aus und gib das Passwort ein, wenn du dazu aufgefordert wirst.

```powershell
.\sign-release.ps1 .\app-release-unsigned.apk
```

Das Skript prüft die Signatur und gibt die SHA-256-Prüfsummen des Zertifikats und der signierten APK aus. Es liest die Version aus der APK und speichert die signierte Kopie neben dem Original, zum Beispiel als `WhereIsMyMoney-1.3.1.apk`. Vorhandene Dateien bleiben unverändert.

## Einsatz von KI

Alle Symbole in WhereIsMyMoney wurden mithilfe von Claude und ChatGPT erstellt. Den größten Teil des Codes habe ich ursprünglich selbst geschrieben. Seit November 2026 nutze ich aus Zeitgründen KI-Tools, um neue Funktionen hinzuzufügen und Fehler zu beheben.

## Lizenz

Copyright © 2025–2026 Denis Kurashko

SPDX-License-Identifier: GPL-3.0-only

WhereIsMyMoney ist freie Software. Du darfst sie gemäß den Bedingungen der von der Free Software Foundation veröffentlichten GNU General Public License in Version 3 weitergeben und verändern.

Das Programm wird in der Hoffnung veröffentlicht, dass es nützlich ist, jedoch OHNE JEDE GEWÄHRLEISTUNG, auch ohne die stillschweigende Gewährleistung der Marktreife oder der Verwendbarkeit für einen bestimmten Zweck.

Die Lizenz gilt für den ursprünglichen Quellcode und die Grafiken des Projekts. Siehe den [vollständigen Lizenztext](LICENSE) und die [Hinweise zu Komponenten von Drittanbietern](THIRD_PARTY_NOTICES.md).

## Repository

[DJ-Glock/WhereIsMyMoney auf GitHub](https://github.com/DJ-Glock/WhereIsMyMoney)

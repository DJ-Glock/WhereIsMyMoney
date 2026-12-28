# WhereIsMyMoney

[English](README.md) · [Русский](README.ru.md) · [Українська](README.uk.md) · [Deutsch](README.de.md)

WhereIsMyMoney es una aplicación para Android que te ayuda a llevar tus finanzas personales en varias monedas, gestionar cuentas, programar movimientos y consultar estadísticas de gastos.

La aplicación funciona sin conexión y guarda tus datos financieros en tu dispositivo. Puedes crear copias de seguridad y restaurar los datos manualmente. La aplicación no sincroniza datos entre dispositivos.

[Privacidad](PRIVACY.es.MD)

WhereIsMyMoney se inspiró en aplicaciones de finanzas personales como CoinKeeper, MoneyWiz y 1Money.

El objetivo de este proyecto es ofrecer una alternativa gratuita y de código abierto para gestionar las finanzas personales.

WhereIsMyMoney es un proyecto independiente y no está afiliado a ninguna de estas aplicaciones ni a sus propietarios, ni cuenta con su respaldo o patrocinio.

Todas las marcas comerciales pertenecen a sus respectivos propietarios.

## API externas

La aplicación usa Internet para descargar tipos de cambio y festivos.

- **[Frankfurter API](https://frankfurter.dev/)** proporciona tipos de cambio diarios. Cuando abres la aplicación o vuelves a ella, descarga los tipos del día anterior para tu moneda predeterminada si aún no los tiene.
- **[Nager API](https://nagerholidays.com/api)** proporciona festivos por país y año. Las descargas son manuales. En **Ajustes** → **Calendario de festivos**, toca **Descargar festivos desde la API** debajo de la casilla **Ocultar festivos pasados**. Elige un país y un año y toca **Descargar**. Antes de guardar, puedes quitar las fechas que no quieras.

## Uso de IA

Todos los iconos de WhereIsMyMoney se generaron con la ayuda de dos herramientas de IA: Claude y ChatGPT. La mayor parte del código la escribí inicialmente a mano. Sin embargo, por falta de tiempo libre, en noviembre de 2026 empecé a usar herramientas de IA para añadir funciones nuevas y corregir errores antiguos.

## Licencia

Copyright © 2025–2026 Denis Kurashko

SPDX-License-Identifier: GPL-3.0-only

WhereIsMyMoney es software libre. Puedes redistribuirlo y modificarlo según los términos de la versión 3 de la Licencia Pública General de GNU publicada por la Free Software Foundation.

El programa se distribuye con la esperanza de que sea útil, pero SIN NINGUNA GARANTÍA, ni siquiera las garantías implícitas de COMERCIABILIDAD o IDONEIDAD PARA UN FIN DETERMINADO.

La licencia cubre el código fuente original y los gráficos del proyecto. Consulta el [texto completo de la licencia](LICENSE) y los [avisos de terceros](THIRD_PARTY_NOTICES.md).

## Repositorio

[DJ-Glock/WhereIsMyMoney en GitHub](https://github.com/DJ-Glock/WhereIsMyMoney)

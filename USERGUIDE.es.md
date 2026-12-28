# Guía de usuario de WhereIsMyMoney

[English](USERGUIDE.md) · [Русский](USERGUIDE.ru.md) · [Українська](USERGUIDE.uk.md) · [Deutsch](USERGUIDE.de.md)

## Primeros pasos

- **Cuentas** muestra tus cuentas, saldos y grupos. Toca una cuenta para ver sus movimientos. Desliza una cuenta activa hacia la derecha para añadir un movimiento.
- **Categorías** muestra una cuadrícula de categorías del mes seleccionado. Usa el botón de la barra de herramientas para cambiar entre **Gastos** e **Ingresos**. Toca una categoría para añadir un movimiento o mantenla pulsada para abrir su historial.
- **Movimientos** muestra tu historial de movimientos. Puedes buscar, elegir un intervalo de fechas y filtrar por cuenta o categoría.
- **Programados** abre la pantalla de movimientos programados. Tiene una vista de lista y una vista de calendario.
- En **Borradores** (icono de una hoja con un lápiz) puedes revisar los movimientos importados de las notificaciones.
- **Más** → **Estadísticas** muestra un gráfico circular de gastos o ingresos.
- Usa **Más** para abrir **Ajustes** o ir a tus cuentas o categorías.

Para elegir qué se abre en la primera pestaña, mantén pulsado su icono. La aplicación alterna entre cuentas y categorías y recuerda tu elección.

## Cuentas

Abre el menú de la barra de herramientas en la pantalla **Cuentas** y elige **Añadir cuenta**. Introduce un **Nombre** y configura las opciones de la cuenta.

- **Tipo** — Elige **Corriente** o **Crédito**. Para una cuenta de crédito, indica el **Límite de crédito**. La pantalla **Cuentas** muestra el crédito disponible por separado del saldo.
- **Moneda** — La moneda de los movimientos de la cuenta. Se bloquea en cuanto la cuenta tiene un movimiento normal o programado.
- **País** — La aplicación usa el calendario de festivos de este país para determinar los días laborables de los movimientos programados. En las transferencias, usa el país de la cuenta de origen.
- **Saldo** — El saldo inicial. Si necesitas modificarlo más adelante, añade un movimiento de **Ajuste de saldo**.
- **Cuenta oculta** — Excluye la cuenta de los totales de saldo, las estadísticas y la previsión de saldo de los movimientos programados.
- **Grupo** — El grupo en el que aparece la cuenta.

Abre **Grupos de cuentas** desde el menú de la barra de herramientas de cuentas para crear o renombrar un grupo. La aplicación muestra el saldo conjunto de las cuentas de cada grupo. Las cuentas nuevas pertenecen por defecto al grupo sin nombre. Puedes cambiar el grupo al editar una cuenta. Al eliminar un grupo, sus cuentas pasan al grupo predeterminado.

Para mover cuentas o grupos, elige **Reordenar**, usa las flechas arriba y abajo y toca **Terminar de reordenar**.

Mantén pulsada una cuenta para abrir su menú. **Archivar** la mueve a la sección **Archivo** y conserva su historial. **Desarchivar** la devuelve a la lista de cuentas activas. **Eliminar** borra la cuenta y sus movimientos.

## Categorías y subcategorías

En la pantalla **Categorías**, cambia a **Gastos** o **Ingresos** y toca el icono de edición de la barra de herramientas. Toca **Añadir** al final de la cuadrícula para crear una categoría. Para mover una categoría, mantenla pulsada y arrástrala a su nueva posición.

Para crear una subcategoría, toca la categoría principal en el modo de edición y luego toca **Añadir** debajo de la lista de subcategorías. Usa las flechas arriba y abajo para reordenar las subcategorías.

Para que una subcategoría pase a ser una categoría independiente, abre su menú en el modo de edición y selecciona **Convertir en categoría**.

Para mover una categoría dentro de otra, abre su menú, selecciona **Convertir en subcategoría** y elige la nueva categoría principal. La categoría y todas sus subcategorías pasan a ser subcategorías de la nueva categoría principal.

## Añadir movimientos

En la pantalla **Cuentas**, desliza la fila de una cuenta activa hacia la derecha. Toca el icono del tipo de movimiento que quieras: **Gasto**, **Ingreso**, **Transferencia**, **Reembolso** o **Ajuste de saldo**. Para empezar un gasto o un ingreso desde la cuadrícula de categorías, toca una categoría y elige una cuenta. En el editor, toca el icono del tipo de movimiento en la barra de herramientas para cambiar el tipo de un movimiento nuevo.

Introduce el importe y elige las cuentas y la categoría necesarias. En un movimiento nuevo, elige una subcategoría si la categoría tiene alguna. Para añadir una nota, usa el campo **Nota**. Guarda con el botón ⏎ del teclado numérico.

Al crear un gasto o ingreso normal, usa el botón más para añadir otra línea. Cada línea tiene su propia categoría, subcategoría e importe. Todas las líneas comparten la cuenta, el tipo de movimiento, la fecha, la hora y la nota. **Total** muestra el importe conjunto.

### Transferencias entre monedas

Si seleccionas dos cuentas con monedas distintas, aparece el campo **Tipo de cambio**. La aplicación usa el tipo manual para ese par, el último tipo descargado o 1:1 si no hay ningún tipo disponible. Toca el tipo de cambio para editarlo con el teclado numérico. Al cambiar el importe de origen o el tipo de cambio, se recalcula el importe abonado en la cuenta de destino. Al editar el importe abonado, se recalcula el tipo de cambio. En el historial de movimientos, el tipo de cambio aparece encima de la nota en las transferencias entre monedas.

## Movimientos programados

Al añadir un gasto, un ingreso o una transferencia, toca el icono del calendario en la barra de herramientas. Indica la **Fecha prevista** y usa **Repetir cada** para elegir el intervalo.

El **Número de movimientos (0 = sin límite)** incluye el primero. Introduce 1 para un movimiento único o 0 para repetirlo indefinidamente. El intervalo solo se muestra en la tarjeta si el movimiento va a repetirse.

En **Si la fecha cae en un día no laborable**, elige **el mismo día**, **el día laborable anterior** o **el día laborable siguiente**. El valor predeterminado es **el mismo día**. La aplicación tiene en cuenta los fines de semana y el calendario de festivos del país de la cuenta.

En la pestaña **Programados**, usa **Mostrar calendario** y **Mostrar lista** para cambiar de vista. El calendario muestra el mes actual y los siguientes, los totales diarios, los **Ingresos** y **Gastos** mensuales y el **Saldo previsto** al final del mes seleccionado. Toca un día para ver debajo de los totales los movimientos programados para esa fecha.

El icono de la pestaña **Programados** se vuelve dorado cuando vence un movimiento programado. Mantén pulsado un movimiento para abrir su menú. Para la próxima repetición de una serie, **Confirmar** añade el movimiento a tu historial y **Omitir** lo salta. Ambas acciones hacen avanzar la programación.

**Editar** y **Eliminar** se aplican a toda la serie pendiente, aunque abras el menú en una fecha posterior. Los movimientos que ya están en tu historial no se ven afectados.

## Estadísticas

La pantalla **Estadísticas** se abre con un gráfico circular del mes actual. Usa **Mensual**, **Anual** o **Personalizado** para cambiar el periodo. Para acotar los resultados, abre los filtros de categorías o cuentas y toca **Aplicar**.

Para cambiar entre gastos e ingresos, toca el centro del gráfico circular.

Toca la fila de una categoría para resaltarla en el gráfico. Si la categoría no tiene subcategorías, la flecha abre directamente su historial. Si las tiene, la flecha abre el desglose por subcategorías. Toca la flecha de una subcategoría para ver sus movimientos o **Todos los movimientos de la categoría** para verlos en conjunto. En ambos casos se conservan el periodo y los filtros de cuentas.

## Ajustes

Abre **Más** → **Ajustes**. **Moneda predeterminada** define la moneda que se usa en los totales, las estadísticas y las previsiones. Aquí también puedes usar **Crear copia de seguridad** o **Restaurar base de datos**.

### Tipos de cambio

Abre **Ajustes** → **Tipos de cambio**. La opción **Descargar de la API** está activada de forma predeterminada. Al abrir la aplicación o volver a ella, se descargan de Frankfurter los tipos de cambio del día anterior que falten. Desactiva la opción para evitar todas las consultas de tipos de cambio, incluso al cambiar la moneda predeterminada.

Para definir tu propio tipo de cambio, toca **Añadir tipo de cambio** en **Tipos de cambio manuales**. Elige las monedas en **CCY1** y **CCY2**. En **Tipo de cambio**, introduce cuántas unidades de la segunda moneda equivalen a una unidad de la primera. La aplicación añade automáticamente el tipo de cambio inverso. Los tipos de cambio manuales tienen prioridad sobre los descargados.

### Notificaciones bancarias

Puedes activar por separado la importación de notificaciones y la de SMS. Ambas están desactivadas de forma predeterminada. Al actualizar la aplicación, se conserva la configuración de cada una.

En **Ajustes** → **Notificaciones bancarias**, toca **Añadir canal**. Introduce un nombre único y un patrón. Elige el tipo de movimiento y una cuenta activa. La moneda se toma de la cuenta. Se utiliza el primer canal que coincida. Usa las flechas para cambiar el orden.

Para una **Transferencia**, elige cuentas de origen y destino distintas. `$AMOUNT` es el importe que se descuenta de la cuenta de origen. Si las monedas son distintas, revisa el tipo de cambio y el importe abonado en el borrador. Las transferencias no requieren categoría.

Incluye `$AMOUNT` una sola vez. Usa `.*` para cualquier texto. Puedes omitir `.*` al final del patrón: después puede aparecer cualquier texto. Si el patrón termina en `$AMOUNT` o `$MERCHANT`, el mensaje también debe terminar ahí. Los saltos de línea del patrón y del mensaje se sustituyen por espacios. Por ejemplo, el patrón `Your payment of € $AMOUNT to $MERCHANT has been successfully processed.` copia el comercio en la nota. Sin `$MERCHANT`, la nota queda vacía. Si una notificación contiene varios mensajes del banco, se crea un borrador para cada uno. Para que la aplicación pueda separar el texto unido, empieza el patrón con texto fijo y no con `.*`.

Te recomendamos elegir el **Separador decimal** manualmente en cada canal. Si tu banco escribe `1234.56`, elige **Punto**. Si escribe `1234,56`, elige **Coma**. Con la opción **Detectar automáticamente**, la aplicación puede interpretar el tipo de cambio `92.345` como un importe de `92345`.

Toca **Gestionar el acceso a notificaciones**, concede el permiso en Android y activa **Importar notificaciones**. El borrador aparece unos 10 segundos después de la notificación. Pueden coincidir notificaciones de cualquier aplicación. Para revisar las que siguen en el panel, toca el icono de actualización en **Borradores**. En **Borradores**, toca **Revisar**, comprueba el importe y el comercio, elige una categoría si hace falta y guarda el movimiento. El saldo solo cambia al guardar. Si ya registraste el movimiento a mano, toca **Descartar**.

En **Reglas de categorías de gastos**, toca **Añadir regla**. Escribe una palabra o frase, elige una categoría de gastos y, si quieres, una subcategoría. Toca **Guardar**. Las reglas se aplican a pagos y reembolsos de todas las fuentes de notificaciones. Las reglas buscan en todo el texto de la notificación sin distinguir mayúsculas de minúsculas. Se aplica la primera coincidencia. Por ejemplo, usa las flechas para colocar `PAYPAL *EBAY` por encima de `PAYPAL`. Toca una fila para editar o eliminar la regla.

Separa las alternativas con `|`. Por ejemplo, `REWE|EDEKA|KAUFLAND` coincide con cualquiera de las tres tiendas.

Para actualizar las sugerencias de los borradores cuyas notificaciones siguen activas, toca el icono de actualización en **Borradores**. Esto no actualiza los borradores creados a partir de SMS: elige su categoría al revisarlos. Puedes cambiar la categoría antes de guardar. Si tiene subcategorías y la regla no especifica ninguna, elige una al revisar el borrador.

Desactiva el interruptor para detener la importación. Para revocar el permiso de Android, toca **Gestionar el acceso a notificaciones**.

**Importante**. A partir de Android 15, el sistema puede ocultar a otras aplicaciones el texto de una notificación si detecta una contraseña de un solo uso (OTP). A veces confunde el número de una tienda con una OTP. En ese caso, WhereIsMyMoney no puede crear un borrador a partir de la notificación.

Si tu banco envía SMS y Android oculta su texto en las notificaciones, activa **Importar SMS** y permite el acceso a los SMS. Solo se importan los mensajes recibidos a partir de ese momento. Se aplican los mismos canales y reglas. Con ambas opciones activadas, cada mensaje crea un solo borrador. En el caso de algunos SMS con contraseñas de un solo uso, Android puede retrasar **3 horas** el acceso de otras aplicaciones al mensaje.

En **Comprobar mensaje**, pega el texto de una notificación o de un SMS y toca **Crear borrador**. Si el texto coincide con el patrón de un canal, el nuevo borrador aparecerá en **Borradores**. Puedes hacerlo aunque la importación automática esté desactivada.

### Calendario de festivos

Abre **Más** → **Ajustes** → **Calendario de festivos**. Toca el botón más con la etiqueta **Añadir entrada al calendario** y selecciona el país y la fecha. Deja marcada la casilla **Festivo** para un festivo o desmárcala para indicar un día laborable, como un sábado laborable. Toca la marca de verificación para guardar la entrada.

Para importar festivos, toca **Descargar festivos desde la API**, selecciona un país y un año y toca **Descargar**. Revisa las fechas de Nager Holidays, excluye las que no quieras importar y toca **Guardar**. **Ocultar festivos pasados** oculta las entradas pasadas de la lista.

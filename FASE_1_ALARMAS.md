# VitalSync · Fase 1 de alarmas

Rama `feature/sistema-alarmas-avanzado`, creada desde `origin/main` en `e427de8`. Proyecto Java, minSdk 24, targetSdk 36. Los cambios se reparten entre el selector y SQLite v4, y los modos con SQLite v5.

## Recorrido

- `SegundoActivity` y `segundo_activity.xml` proponen una hora aproximadamente 60 minutos después de abrir el alta, redondeada al minuto. Los diálogos nativos usan el calendario y reloj de 24 horas. Se guarda el instante elegido y el modo en el estado de actividad. Al editar se distingue el inicio histórico de la próxima cita. Cambiar modo, frecuencia o próxima cita inicia otra pauta desde la fecha visible, que debe ser futura. Los demás cambios conservan los tiempos.
- `Models/Pauta` concentra la validación temporal y los cálculos. Las marcas son milisegundos UTC. `Medicamento` transporta la pauta y `MedicamentoController` controla su persistencia. El formulario muestra dos avisos posteriores. Las estimaciones relativas suponen confirmación puntual o ahora si la cita ya venció.
- `MainActivity` y `dashboard.xml` ordenan las citas pendientes y las siguientes. La flecha recorre citas, incluso del mismo medicamento. Tocar el aviso abre la tarjeta correspondiente. El diálogo identifica medicamento, dosis y hora. La confirmación anticipada sigue disponible como en la aplicación anterior.
- `Recordatorios` registra un único PendingIntent inmutable por medicamento. El id es el código de solicitud. La revisión y la hora viajan en los extras. `Alarma` descarta entregas obsoletas, actualiza SQLite y rearma antes de notificar. Android conserva una notificación por medicamento, sustituida por la más reciente. Las anteriores siguen pendientes en la aplicación.
- El manifiesto escucha arranque, actualización del paquete, cambios de hora y zona, y concesión de acceso a alarmas exactas. También se reconcilia al volver a Inicio y desde Ajustes. Se usa RTC_WAKEUP con setExactAndAllowWhileIdle cuando es posible y setAndAllowWhileIdle en caso contrario. Android puede retrasar la entrega. Sin permiso de notificaciones no se publica el aviso. Una detención forzada o la revocación del acceso exacto puede exigir volver a abrir la app.

## Reglas del reloj

**Desde la última toma** es la opción inicial. La primera cita usa la selección. Al confirmar se suma el intervalo transcurrido al instante real. De 08:35 con 8 h se llega a 16:35. Una cita vencida conserva su hora hasta que se confirme o se cambie explícitamente la pauta.

**Horario fijo** conserva el calendario civil de la zona en la que se creó la pauta. Al viajar se presenta el instante equivalente en la zona del teléfono. Un intervalo de 7 h iniciado a las 08:00 sigue a las 15:00, 22:00, 05:00 y 12:00. El cálculo parte siempre del ancla, sin redondear a divisores de 24. En primavera una cita recurrente inexistente avanza por el salto. En otoño se usa la segunda aparición de una hora repetida. Dos posiciones que coinciden en el mismo instante producen una sola cita. La siguiente vuelve a la cuadrícula original. El selector rechaza horas locales inexistentes. Para intervalos de 24 horas puede haber 23 o 25 horas reales entre avisos fijos.

Al vencer un aviso fijo se registran las posiciones vencidas en una transacción y se programa la primera futura. Al recuperar varias posiciones solo la última puede notificar, si tiene menos de una hora de retraso. Las demás quedan consultables. Este límite se aplica a la sincronización. Una entrega directa de Android puede notificar aunque se retrase más, siempre que la cita siga vigente. Si se agotan las existencias o se finaliza la receta se cancelan los avisos. Al restablecer o reponer se conserva una cita futura o relativa ya pendiente. Si la hora transcurrió durante la pausa se usa la siguiente posición fija o un intervalo desde la reactivación.

## Datos y concurrencia

SQLiteOpenHelper migra en transacción. Se mantienen Medicamento, Toma y la tabla histórica Alarma. Esta última no participa en el cálculo.

| Versión | Cambios |
| --- | --- |
| 4 | Medicamento.primera, proxima y avisada. Toma.programada e índice único por medicamento y hora. Se importa prox_toma_ID de VitalSyncPrefs, incluso si venció. Si falta, se usa un intervalo desde la migración. El inicio histórico desconocido permanece NULL. |
| 5 | Medicamento.fijo (0 por defecto), zona y revision. Toma.revision. Se sustituye el índice por toma_pauta sobre idMedicamento, revision y programada. Los registros históricos con programada NULL pueden coexistir. |

SQLite es la fuente de horarios. Tras migrar se limpian las claves antiguas durante la sincronización. Las preferencias siguen guardando opciones de interfaz y notificaciones. Una marca avisada indica que se procesó la cita, incluso si no se pudo mostrar. Las relativas vencidas importadas se consideran procesadas para evitar reavisos.

El estado Pendiente usa una fila de Toma con fechaHoraReal nula para cada vencimiento fijo o cita vencida que se conserva al sustituir una pauta. Las consultas de estadísticas solo cuentan Confirmada. La confirmación verifica el inventario y la revisión, actualiza la fila pendiente por idToma o inserta la confirmación de la próxima cita, descuenta una dosis y actualiza la programación dentro de la misma transacción. Una confirmación pendiente no desplaza la siguiente. La revisión aumenta al cambiar la pauta o avanzar una cita relativa. Las notas y fechaHoraReal conservan su formato anterior.

## Continuación

No se han añadido acciones de notificación, aplazamiento, omisiones, estadísticas ni rediseño. Para ampliar estados, revisar conjuntamente las transiciones de Toma, el índice, el filtro de confirmadas, la tarjeta y la cancelación de avisos. Las pendientes se muestran con el nombre y la dosis vigentes del medicamento. Si en el futuro se necesita reconstruir pautas antiguas completas habrá que almacenar también una copia de esos campos. La recuperación de muchas posiciones fijas se realiza en el hilo del receptor y conviene medirla antes de admitir intervalos inferiores a una hora.

## Verificación y reproducción

Desde la raíz, con JDK 21 y un emulador de pruebas, ejecutar `gradlew.bat assembleDebug testDebugUnitTest connectedDebugAndroidTest`. Los informes locales se generan en `app/build/reports`. La compilación usa Gradle 8.13. No se han añadido dependencias.

| Casos del encargo | Evidencia |
| --- | --- |
| 1–3 | FormularioTest elige mañana a las 14:35 y recrea la actividad. InventarioTest persiste una primera toma personalizada. PautaTest valida fechas futuras, vencidas e históricas. |
| 4–7, 11, 20 | PautaTest cubre confirmaciones puntuales, tardías, 7 y 8 horas, medianoche, año nuevo y ambos cambios de hora en Madrid. InventarioTest simula varios vencimientos y confirma una cita anterior. |
| 8–10, 13–17, 19 | InventarioTest y RecordatoriosTest comprueban cambios de pauta, nombre, receta, reposición, migración, aislamiento entre medicamentos, duplicados y rollback ante fallo de escritura. |
| 12, 15, 16, 18, 19 | Pruebas adicionales mediante ADB sobre Android 16, con datos ficticios. Instalación de la base de main, actualización con install -r y lectura de la base resultante. Reinicio sin abrir la aplicación, inspección de dumpsys alarm con permiso denegado y concedido. Dos alarmas simultáneas con el proceso cerrado, verificación de notificaciones y de la única reprogramación fija. |

El ensayo de actualización conservó tres medicamentos, incluido uno finalizado, el historial, una nota, las existencias y las dos horas almacenadas, una ya vencida. Los ensayos con ADB se hicieron durante el desarrollo. Los cambios de hora se probaron por cálculo, sin manipular el reloj del dispositivo. Pendientes las pruebas en hardware físico, fabricantes con ahorro de batería agresivo y otras versiones de Android.

Resultado final del 13/12/2026 en la rama de trabajo. Compilación debug correcta, 8 pruebas JVM y 16 instrumentadas superadas en Android 16. Se verificó el selector a 1080 × 2400 y 840 × 1493, además del acceso al botón Guardar en modo oscuro. El emulador usó audio desactivado, por lo que se verificaron los registros de notificación, sin evaluar volumen o sonido.

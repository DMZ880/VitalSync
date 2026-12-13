# VitalSync · Fase 3 de alarmas

13 de diciembre de 2026 · Rama `feature/sistema-alarmas-avanzado` · Base `679291a`

Los commits `301b8e1` y `a6df732` incorporan el aplazamiento y la confirmación rápida. Siguen vigentes las reglas de [primera toma y pautas](FASE_1_ALARMAS.md) y de [omisiones y estados](FASE_2_ALARMAS.md).

## Recorrido del aviso

Al vencer la cita, el controlador comprueba la revisión y actualiza `avisada`. Una pauta fija materializa las filas vencidas y avanza hasta la primera posición futura. La relativa conserva la cita en `proxima`. La programación ordinaria se intenta antes de publicar y un fallo de rearme permite todavía intentar la entrega actual.

Android muestra una notificación por id de medicamento con el icono vectorial monocromático existente `ic_pill`, nombre, dosis, formato y fecha original. La vista expandida ofrece más espacio. Se mantiene el canal `vitalsync_alarma_fuerte`, importancia alta, prioridad máxima, sonido de alarma y vibración del canal. Se respeta la configuración del sistema. El contenido privado tiene una versión pública sin datos clínicos ni acciones.

| Destino explícito | Identidad del PendingIntent | Efecto |
| --- | --- | --- |
| Alarma ordinaria | Broadcast a Alarma, código id, sin acción | Compara revisión y próxima hora con SQLite |
| Aviso pospuesto | Broadcast a Alarma, código id, acción com.diegomozo.vitalsync.POSPUESTA | Comprueba hora de entrega, revisión y token |
| Cuerpo | Activity MainActivity | Abre la cita por id, revisión y hora original |
| Posponer | Activity PosponerActivity | Abre directamente un selector de diálogo |
| Confirmar toma | Broadcast a ConfirmarToma | Registra sin abrir Inicio |

Todos son inmutables. Solo las dos alarmas de sistema usan UPDATE_CURRENT para sustituir su propia programación. Los tres destinos interactivos se distinguen por componente y URI con id, revisión, hora original y UUID de publicación. Los extras incluyen también idToma si existe. El nombre solo sirve para presentación. Los receptores y el selector son internos. Inicio conserva su entrada pública de lanzador, sin resolver tomas desde sus extras.

## Persistencia y tiempos

SQLiteOpenHelper pasa de v6 a v7 en la transacción de actualización. Dos ALTER TABLE sobre Medicamento añaden `pospuesta INTEGER NOT NULL DEFAULT 0` y `tokenAviso TEXT`. Las instalaciones nuevas usan el mismo método. Se conservan las tablas, el índice único toma_pauta, las migraciones anteriores y los registros. La tabla Alarma histórica sigue sin intervenir.

- La clave de la cita visible es idMedicamento, revision y avisada. En Toma se compara con programada. Las fijas exigen además la fila pendiente. Una relativa vigente no necesita fila.
- La selección suma 5, 10, 15 o 30 minutos al instante de pulsar. Se guarda el destino en milisegundos UTC. Cancelar el selector no escribe ni retira el aviso.
- El instante de entrega efectivo depende de Android. La nueva publicación dice «Recordatorio pospuesto», conserva la fecha original y renueva el token. Se puede volver a posponer. Mientras pospuesta sea distinta de cero se rechazan acciones de la publicación anterior.
- Solo confirmar escribe fechaHoraReal y descuenta. Solo omitir escribe omitidaEn y el motivo opcional. En modo relativo, confirmar a las 08:35 con 8 h lleva a las 16:35. En fijo sigue la posición de las 16:00 si el ancla era las 08:00.
- El disparador invalidar_aviso limpia generación y entrega ante cambio de revisión, nombre, formato, dosis o frecuencia, baja, archivo o stock insuficiente. resolver_aviso limpia al resolver la fila exacta. La relativa avanza de revisión al resolverse. Una histórica diferente conserva la entrega actual si queda inventario. Ajustes cancela al desactivar y borra los datos en transacción al solicitar el borrado.

## Coincidencias y recuperación

Se conserva la alarma ordinaria por medicamento y se añade como máximo una alarma independiente durante el aplazamiento. Es una decisión de fiabilidad. Reemplazar la ordinaria por el evento más cercano obligaría a reconstruirla tras una entrega potencialmente tardía o un fallo de proceso. El coste es una segunda entrada temporal en AlarmManager. La notificación sigue siendo única.

Se rechaza un destino igual o posterior a la próxima fija. Si vence una posición nueva antes de recibir la anterior, se procesa primero el vencimiento ordinario, que elimina el aplazamiento y reemplaza la generación. Las filas anteriores siguen pendientes. Al recuperar varias fijas se publica como máximo la última por medicamento dentro de la ventana previa de una hora. Una entrega directa retrasada admite más demora.

El sistema conserva las alarmas al cerrar la aplicación normalmente. Inicio, arranque, actualización, reloj, zona y concesión de alarmas exactas reconcilian SQLite. Una entrega solicitada que venció con el dispositivo apagado se recupera una sola vez, incluso fuera de la ventana de una hora, si sigue vigente y ninguna fija posterior la desplazó. Se conservan los instantes UTC al viajar. Al detectar bloqueo de notificaciones o del canal se invalida el aplazamiento. La detección depende de los eventos que Android entregue y de la siguiente reconciliación.

## Integridad y fallos

Confirmar exige un dispositivo desbloqueado, una publicación activa con el token esperado y una cita vigente. Las acciones solicitan autenticación desde API 31. KeyguardManager impide escribir bajo bloqueo también en versiones anteriores. El selector usa las reglas normales de desbloqueo de una actividad. La confirmación devuelve un Toast discreto. Las notas y la omisión siguen en Inicio.

Los receptores usan goAsync, un ejecutor de un hilo y finish en finally. Un bloqueo común ordena las operaciones con Android. Recordatorios.resolver comparte con Inicio la transacción del controlador, que relee los campos, comprueba generación, receta y stock, y actualiza solo una pendiente válida o inserta con la restricción única existente. El aplazamiento usa un UPDATE condicional con generación, destino anterior y comprobación de la fila. Un diálogo antiguo no puede duplicar el registro.

| Resultado | Tratamiento |
| --- | --- |
| GUARDADA | Retirar la cita correspondiente, reconciliar y refrescar Inicio |
| OBSOLETA | Rechazar la administración y revisar el estado actual |
| FALTA_SINCRONIZAR | Informar del registro guardado y reintentar únicamente la sincronización desde el receptor o al volver a Inicio |

SQLite y Android no comparten una transacción. Si falla la programación al posponer, se intenta revertir el destino sin retirar la publicación. Si falla la publicación pospuesta se intenta restaurar el destino para otra sincronización. Una interrupción abrupta entre escritura y llamada al sistema puede requerir volver a Inicio. No hay garantía de entrega exactamente una vez por el sistema. La garantía de no duplicar el descuento se aplica en SQLite.

Inicio observa LiveData con el ciclo de vida, relee al reanudarse y conserva la selección por clave cuando sigue disponible. El reloj ya existente incluye el próximo aplazamiento entre los cambios relevantes. La tarjeta muestra reloj y fecha si cambia el día. Los contadores y el umbral de 30 minutos siguen usando la cita original.

## Compatibilidad y límites

Java 11, minSdk 24, compileSdk y targetSdk 36. Sin dependencias ni permisos nuevos. Se mantienen RECEIVE_BOOT_COMPLETED, SCHEDULE_EXACT_ALARM y POST_NOTIFICATIONS. Desde API 26 se respeta el canal y desde API 33 el permiso de notificaciones. RTC_WAKEUP usa setExactAndAllowWhileIdle cuando es posible y setAndAllowWhileIdle si falta el acceso. Doze, el fabricante, la revocación del acceso exacto, la detención forzada o el bloqueo de la aplicación pueden retrasar o impedir avisos, especialmente a cinco minutos. No se altera el volumen ni No molestar. La recuperación de muchas posiciones fijas sigue requiriendo medir el tiempo de ejecución en dispositivos reales.

Referencias de Android para [acciones autenticadas](https://developer.android.com/reference/androidx/core/app/NotificationCompat.Action.Builder#setAuthenticationRequired(boolean)), [identidad de PendingIntent](https://developer.android.com/reference/android/app/PendingIntent), [alarmas](https://developer.android.com/develop/background-work/services/alarms) y [trabajo de receptores](https://developer.android.com/reference/android/content/BroadcastReceiver#goAsync()).

## Archivos

| Área | Archivos relativos a app/src |
| --- | --- |
| Componentes | main/AndroidManifest.xml, Alarma.java, Recordatorios.java, nuevos ConfirmarToma.java y PosponerActivity.java |
| Modelo y acceso | Models/BaseDatosLocal.java, Models/Medicamento.java, nuevo Models/Aviso.java y Controllers/MedicamentoController.java |
| Interfaz | MainActivity.java, AjustesActivity.java, main/res/layout/dashboard.xml y main/res/values/themes.xml |
| Pruebas nuevas | test/…/AvisoTest.java y androidTest/…/AvisosTest.java |

Las clases de producción están en main/java/com/diegomozo/vitalsync. En la raíz se añaden este documento y el [plan integrado](PLAN_PRUEBAS_ALARMAS.md).

## Verificación

Con el JDK de Android Studio y Gradle 8.13 se ejecutó `gradlew.bat --offline assembleDebug testDebugUnitTest assembleDebugAndroidTest`. Se generaron ambos APK y pasaron 14 pruebas JVM sin fallos ni omisiones. Gradle advierte de API obsoleta en MainActivity y de funciones incompatibles con Gradle 9. Se comprobó aparte en SQLite 3.52 en memoria el esquema v6, la migración aditiva, la actualización condicional de ambos modos, el rechazo de repeticiones y los disparadores de limpieza selectiva. Esta comprobación usa SQL extraído del código.

Las 27 pruebas instrumentadas se compilaron sin ejecutarse. No se inició ningún emulador ni se instaló la aplicación. Quedan pendientes la actualización sobre instalaciones reales, interacción con el sistema, accesibilidad, concurrencia en Android, sonido, privacidad, Doze y pruebas manuales del plan.

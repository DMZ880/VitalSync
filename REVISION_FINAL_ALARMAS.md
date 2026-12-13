# VitalSync · Revisión final de alarmas

13 de diciembre de 2026 · `feature/sistema-alarmas-avanzado` · Base `origin/main e427de8`

## Alcance y entorno

Se revisaron la primera cita y los dos modos (fadd9a7, d2cc247), las omisiones y estados (98821d0, 679291a), los aplazamientos y la confirmación rápida (301b8e1, a6df732) y el plan de a424d35. No había commits adicionales al comenzar. Main local estaba en 3babf39, seis commits por detrás. Se conservaron los documentos históricos de las tres fases.

Windows, Android Studio JBR 21.0.8, Java 11, Gradle 8.13, AGP 8.13.2, minSdk 24, compileSdk y targetSdk 36. Copia de los archivos versionados sin los cambios locales de IDE, el recurso ic_pulse ni el acceso directo. SDK indicado en local.properties con el separador de unidad escapado solo en la copia. Sin cambios de dependencias, claves de producción ni versión 1.0 (1).

AVD desechables x86_64 con páginas de 16 KB, SwiftShader sin audio, puerto 5580, un solo destino ADB comprobado en cada ejecución. VitalTest con Android 16 API 36 (imagen 36.1), GMT, 1080 × 2400 y 840 × 1493 a 320 dpi. Vital37 con Android 17 API 37 a 1080 × 2400. Sin imágenes API 24–35.

## Resultados antes de integrar

| Comprobación | Resultado | Evidencia local fuera de Git |
| --- | --- | --- |
| assembleDebug y assembleDebugAndroidTest | Correctas | suite3.log, previa.log |
| JVM inicial y final | 14/14 y 15/15 | XML en validacion/app/build/test-results/testDebugUnitTest |
| Instrumentadas iniciales | 27/27 en Android 16 | android.log y TestRunner |
| Instrumentadas finales | 36/36 en Android 16 y 36/36 en Android 17 | pruebas36.xml y pruebas37.xml |
| lintDebug | 0 errores, 123 advertencias | validacion/app/build/reports/lint-results-debug.html |

Ninguna prueba omitida en esas series. Las ejecuciones repetidas no aumentan el número de métodos. La primera invocación sin red carecía de lint-gradle. Se descargó la versión configurada. La referencia e427de8 dio 14 errores y 107 advertencias. El desarrollo dio los mismos 14 errores, uno adicional en la ruta local y 126 advertencias. Se corrigieron los tintes AppCompat, el estilo de fuente y los atributos de la tarjeta. Se separó la entrada de alarmas individuales de los eventos del sistema. Persisten textos incrustados, concatenaciones, accesibilidad, recursos antiguos sin uso y avisos de dependencias. Gradle advierte de API obsoletas de cara a Gradle 9. Sin supresiones ni actualización de SDK.

## Defectos y correcciones

| Prioridad | Causa y efecto | Corrección y comprobación |
| --- | --- | --- |
| P0 | Tras confirmar con la edición abierta, recrear la Activity restauraba el stock de 5 sobre el valor 4. | f874dce conserva la referencia de stock y revisión para impedir guardar el formulario obsoleto. recrearEdicionNoReponeUnaDosisConfirmada falló antes y pasó después. |
| P0 | Al sustituir una pauta fija sin reconciliar tres días, solo se insertaba 1 de 73 pendientes. | 8d0c2f6 materializa todas las vencidas en la misma transacción con sentencia reutilizada. sustituirPautaConservaTodasLasVencidas pasó de 1 a 73. |
| P0 | Una excepción al retirar la notificación tras guardar podía impedir programar la alarma siguiente. | 49cae6e separa retirada y rearme. falloDeRetiradaNoImpideRearmar y falloDeRearmeNoRepiteDescuento inyectan fallos de servicio y verifican programación y descuento único. |
| P1 | Si la publicación ordinaria lanzaba una excepción, la cita ya constaba como avisada. | 49cae6e marca el token como reintentable y renueva la generación en la siguiente sincronización dentro de una hora. falloTemporalDePublicacionSeRecuperaUnaVez comprueba dos sincronizaciones y una publicación. No se repite por mero descarte. |
| P2 | Constantes numéricas y tintes incompatibles con las reglas de Lint. | fb3ac16 y validación del receptor en 49cae6e. Verificación con Lint y pantallas claras y oscuras. |

La prueba nueva bisiestoYFrecuencias se corrigió durante su desarrollo. Su primera expectativa equiparaba tiempo civil con transcurrido al cruzar el cambio de marzo. Se conservan 48 posiciones por intervalo de 1, 4, 6, 7, 8, 12 y 24 horas con oráculos separados.

## SQLite y concurrencia

Esquema 7 sin migración nueva. Instalación limpia y actualización de la APK compilada de e427de8 con install -r. Tres registros ficticios (activa, finalizada, archivada), nota, dosis, formatos, frecuencias, stock e identificadores conservados. Las preferencias de 15:00 y 23:00 se importaron. La vencida quedó pendiente sin repetir el aviso. La ficha sin preferencia obtuvo una hora calculada. La nota siguió visible tras omitir.

AvisosTest abrió bases de prueba v3, v4, v5 y v6 mediante SQLiteOpenHelper hasta v7. PRAGMA integrity_check devolvió ok y foreign_key_check no devolvió filas. Se verificaron toma_pauta, invalidar_aviso, resolver_aviso, revisiones, motivo, nota y valores iniciales de pospuesta y tokenAviso. Se reabrió v7 con aplazamiento. Las bases sintéticas no equivalen a instalaciones completas de todas las APK anteriores.

Las pruebas de concurrencia enfrentaron omisión y confirmación de la misma fila, y dos citas con una sola dosis. Se verificó una transición válida, sin inventario negativo. Se rechazaron acciones antiguas y se preservó el aviso posterior al resolver una histórica. Los disparadores de fallo provocaron rollback de confirmación y omisión. Las excepciones de los servicios se simularon en las llamadas desde Recordatorios, sin provocar fallos reales del sistema operativo.

## Recorridos funcionales

- Alta de Demo a las 15:00 cada 8 h con 5 unidades. Inicio pasó de próxima a pendiente. Se abrió el selector y se canceló con Cancelar y Atrás. A las 15:00:34 se eligió +5. SQLite conservó las 15:00. dumpsys alarm mostró 15:05:34.646 y 23:00. La actualización de paquete y el primer reinicio mantuvieron ambas.
- Tras am kill, el emulador de 2 GB saturó memoria y swap durante la compilación de Google Play Services. Android registró ANR del lanzador. A las 15:06:47 aún no se había consumido la entrega. Con 3328 MB, al arrancar ya vencida, el receptor se inició a las 15:08:03 del reloj del AVD. A las 15:08:08 se observó una sola publicación pospuesta con referencia 15:00. No se midió latencia continua entre los arranques. Tras otro am kill y sin PID previo, Confirmar desde el panel dejó una sola fila a las 15:08:28, stock 4 y próxima 23:00.
- En la actualización v3, omitir la relativa de las 15:00 sin motivo dejó stock 5 y siguiente a las 16:00. Sin acceso exacto, ventana de unos 37 minutos. Al concederlo, window=0 con una sola entrada. Desactivar los avisos desde Ajustes retiró la alarma. Reactivar la recuperó.
- Modo oscuro y tamaño de tarjeta máximo. Dos medicamentos pendientes, contador, flecha, próxima, apertura desde notificación con Inicio abierto. Confirmar la relativa a las 15:11:34 dejó las 23:11:34. La fija atrasada mantuvo 14:40 al posponer 15 minutos. Omitir con motivo «viaje» retiró la alarma adicional, conservó la ordinaria y dejó el stock en 5. Historial con dos omisiones y resumen con una administración.
- Permiso denegado en la cita 7, concedido antes de la 8. Solo apareció la 8. Posponer 10 y bloquear el canal retiró destino y token sin reactivación al habilitarlo. El borrado desde Ajustes dejó la base ficticia vacía e íntegra y sin avisos.
- En Android 17, cuatro ensayos externos en campo con notificaciones reales y PendingIntent superados (campo.txt). Repetición +15 y +10 con vencimientos adelantados en SQLite, descarte de generación antigua, doble confirmación, resolución inversa de dos medicamentos, pausa y reactivación, conservación de una fija aplazada al confirmar una histórica y rechazo de una acción después de omitir. Estas simulaciones no miden puntualidad.

Se repitió F13 en Android 17 con un aplazamiento de 5 minutos cuya selección se situó 255 segundos atrás para dejar 45 segundos reales. Tras am kill no había PID. El destino era 15:19:42.216 y Android inició el receptor a las 15:19:42.226. A las 15:19:49 había una sola notificación del id 6, pospuesta cero y stock 5. Ver proceso.txt y proceso-adb.txt. No se midió el instante exacto de publicación.

Las capturas locales están fuera de Git en el directorio de trabajo superior. Ejemplos con sufijo .png son fecha, hora, prev2, prox2, vence, normal, selector, aplazado, recupera3, inventario, editar, confirmar, omitir, historial2, oscuro, tarde, segunda, futura, grupo, abierta, aplazadoNoche, bloqueado y vacia. El [plan](PLAN_PRUEBAS_ALARMAS.md) separa evidencias parciales de casos completos.

## Límites y decisión

No se observaron cierres reproducibles de VitalSync ni defectos P0 o P1 abiertos en las rutas esenciales probadas. El acceso a SQLite en Inicio y el recorrido lineal de citas vencidas siguen aconsejando medir historiales largos en equipos modestos. SQLite y Android no comparten transacción. Tras una interrupción puede requerirse abrir Inicio. No se garantiza entrega exacta. Salir normalmente y terminar el proceso permiten conservar alarmas. La detención forzada puede impedir entregas hasta reabrir.

Quedan variantes de fechas, viaje, reloj manual, cambios de permisos, diálogos obsoletos y pruebas visuales del plan. En móvil comprobar bloqueo con PIN, privacidad, Doze, sonido, vibración, No molestar, ahorro del fabricante, TalkBack y reinicio. Sin evidencia de hardware físico ni versiones anteriores a API 36.

Los seis flujos esenciales, migraciones, compilación y suites de ambos emuladores permiten la integración local con historial. Los casos pendientes limitan la cobertura. Esta evaluación no certifica una distribución de producción ni autoriza publicación remota.

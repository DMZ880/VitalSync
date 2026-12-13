# VitalSync · Fase 2 de alarmas

Rama `feature/sistema-alarmas-avanzado`, sobre `d2cc247`. Se mantienen Java, las vistas XML y el cálculo de las pautas de [fase 1](FASE_1_ALARMAS.md).

## Datos y resolución

SQLiteOpenHelper aplica dos ALTER TABLE aditivos sobre Toma en la actualización de v5 a v6. Las altas nuevas usan el mismo esquema. `omitidaEn INTEGER` guarda milisegundos UTC y `motivoOmision TEXT` es opcional. Ambos quedan a NULL en registros previos. Se conserva el índice único toma_pauta por idMedicamento, revision y programada. Los registros antiguos con hora desconocida se conservan.

| Situación | Transición permitida | Efecto |
| --- | --- | --- |
| Cita futura en proxima | Confirmada anticipadamente | Guarda fechaHoraReal, nota opcional y descuenta una dosis |
| Pendiente, incluso atrasada | Confirmada | Mismos efectos que una confirmación anticipada |
| Pendiente, incluso atrasada | Omitida | Conserva programada, guarda omitidaEn y el motivo si existe. Deja fechaHoraReal y notaClinica nulas |
| Confirmada u Omitida | Ninguna | Se rechazan acciones repetidas o incompatibles |

El vencimiento fijo materializa una fila Pendiente por cita. La relativa vigente puede seguir solo en Medicamento.proxima hasta su resolución. Al modificar la pauta se conservan las pendientes históricas. El controlador valida receta, inventario, revisión vigente y datos mostrados dentro de la transacción. Si el receptor ha materializado la cita con el diálogo abierto, busca su fila por la identidad original. Las filas existentes se resuelven por idToma, medicamento, hora y estado Pendiente. Ante un fallo de escritura se revierte también el horario o descuento. Solo Confirmada interviene en las consultas de hoy y los porcentajes.

- **Horario fijo.** Resolver una fila no mueve el calendario. Si la cita aún está en proxima, se avanza desde el ancla mediante siguienteFija. Omitir las 08:00 a las 09:15 deja las 16:00 en una pauta de 8 h.
- **Relativa vigente.** El usuario elige un día y hora futuros con los selectores nativos y pulsa Omitir toma. Cancelar no escribe datos. Se valida de nuevo al guardar, se incrementa la revisión y se limpia avisada. Tras elegir las 14:00, confirmar realmente a las 14:20 con 8 h lleva a las 22:20.
- **Histórica.** Se usa su fila sin pedir otra hora ni sustituir la pauta vigente. Inicio conserva el criterio de fase 1 para recetas activas con existencias suficientes.

En Notas clínicas, Ver tomas omitidas abre una lista de solo lectura por fecha de registro descendente. Incluye hora programada, registro y motivo si existe. No utiliza las acciones de borrado de notas.

## Inicio

| Momento | Tarjeta | Acciones |
| --- | --- | --- |
| Antes de la hora | Próxima toma, verde, reloj y tiempo restante | Confirmar |
| Desde la hora hasta antes de 30 min | Toma pendiente, ámbar y reloj | Confirmar u omitir |
| Desde los 30 min inclusive | Toma atrasada, rojo suave y advertencia | Confirmar u omitir |

EstadoToma.UMBRAL_ATRASO solo organiza la interfaz. El tiempo transcurrido nunca resuelve una cita. Los minutos restantes se redondean hacia arriba y los transcurridos hacia abajo. Los días de retraso son períodos de 24 horas.

Inicio ordena las filas y las próximas citas por instante. Muestra inicialmente la más antigua y, tras resolver, vuelve a la primera sin resolver. La flecha recorre también las futuras. El contador solo incluye vencidas y sigue indicando si hay pendientes al consultar una futura. La apertura por aviso selecciona su cita. El refresco conserva medicamento, revisión de la cita y hora aunque cambie el id de fila al vencer.

Se programa una única devolución de llamada en el hilo principal, retirada en onPause. La tarjeta recalcula los minutos en memoria. Al vencer otra cita, cambiar el día o volver a Inicio se reconcilian las alarmas y se recargan los datos. Los diálogos mantienen la referencia a la cita elegida.

## Avisos y fase 3

Recordatorios.resolver permite invocar la operación desde un contexto Android independiente de la pantalla. Tras confirmar la transacción comprueba la identidad de la notificación visible antes de retirarla y sincroniza el medicamento. Las notificaciones nuevas incluyen hora y revisión, además del id. Para las anteriores se usa avisada como referencia. Si falla la sincronización tras guardar, Inicio informa del fallo y reintenta la programación al volver. SQLite y Android no comparten una transacción.

Para las futuras acciones del receptor, recuperar el medicamento y validar la revisión y la hora originales o localizar la fila pendiente exacta antes de resolver. Mantener separada la hora de entrega de un eventual aplazamiento de la clave programada. Conservar un PendingIntent de alarma y una notificación por medicamento. Esta fase no añade aplazamientos ni acciones interactivas.

Se mantienen las limitaciones de permisos y entrega de Android. Los nombres y dosis proceden de la ficha vigente. El historial de omisiones se carga completo al abrirlo. Los datos de un diálogo sin guardar pueden perderse al recrear la actividad, sin resolver la cita.

## Archivos

- Models/BaseDatosLocal.java y Controllers/MedicamentoController.java implementan migración, resolución y consulta.
- Recordatorios.java y Alarma.java gestionan sincronización e identidad de avisos.
- MainActivity.java, EstadoToma.java y res/layout/dashboard.xml gestionan diálogo, navegación, reloj y tarjeta.
- NotasActivity.java y res/layout/activity_notas.xml dan acceso a las omisiones.
- res/drawable/ic_advertencia.xml, res/values/colors.xml y res/values-night/colors.xml aportan icono y paletas.
- EstadoTomaTest.java e InventarioTest.java cubren lógica temporal y preparan pruebas instrumentadas.

## Verificación del 13/12/2026

Con el JDK de Android Studio, `gradlew.bat --offline assembleDebug testDebugUnitTest assembleDebugAndroidTest` terminó correctamente. Pasaron 10 pruebas JVM. Se compilaron las instrumentadas sin ejecutarlas. Una comprobación independiente en SQLite en memoria aplicó las sentencias de v5 y v6 con datos de ejemplo y verificó conservación e índice único. No se inició ningún emulador ni se instaló la aplicación.

## Revisión funcional pendiente

1. Omitir una cita vencida y comparar existencias antes y después.
2. Registrar motivo y comprobar su persistencia separado de la nota.
3. Omitir sin motivo y verificar su aparición en la lista.
4. Cancelar el diálogo o los selectores y comprobar que la cita sigue pendiente.
5. Omitir en horario fijo y comprobar el ancla y la siguiente posición.
6. Omitir en modo relativo y confirmar después una toma real para validar el intervalo.
7. Rechazar pasado y presente, elegir un aviso futuro y verificar la entrega.
8. Omitir una cita histórica sin alterar la pauta vigente.
9. Omitir una entre varias del mismo medicamento y verificar las restantes.
10. Repetir la omisión con doble pulsación y verificar un solo registro.
11. Intentar confirmar una omitida desde una selección obsoleta.
12. Intentar omitir una confirmada desde una selección obsoleta.
13. Comparar inventario y porcentajes después de varias omisiones.
14. Comprobar que el resumen de hoy solo suma confirmaciones.
15. Consultar omisiones y verificar que borrar una nota no las modifica.
16. Observar el paso automático de próxima a pendiente con Inicio abierto.
17. Observar el paso automático de pendiente a atrasada sin resolver la cita.
18. Verificar en pantalla 29 min 59 s y 30 min exactos.
19. Hacer vencer varias citas simultáneas y comprobar orden e identidad.
20. Navegar entre medicamentos y citas futuras con la flecha.
21. Comprobar el contador al resolver y volver a la próxima o al estado vacío.
22. Cruzar medianoche y comprobar retrasos de más de 24 horas.
23. Mantener selección y diálogo al vencer otra cita.
24. Actualizar una instalación Android v5 con datos y comparar tablas e índices.
25. Reiniciar y comprobar omisiones, pendientes y próxima alarma.
26. Revisar temas claro y oscuro, texto grande y lector de pantalla.
27. Abrir la cita concreta desde su notificación.
28. Resolver una cita antigua y conservar el aviso posterior del mismo medicamento.
29. Finalizar, agotar y reactivar recetas sin mostrar acciones indebidas.
30. Provocar un fallo de escritura, comprobar reversión y verificar recuperación de avisos.

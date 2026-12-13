# Plan integrado de pruebas de alarmas

Revisión de las fases 1, 2 y 3 · Estado al 13 de diciembre de 2026

Usar datos ficticios en un entorno desechable. Salvo indicación contraria, partir de una receta activa con cinco unidades, dosis de una unidad, intervalo de ocho horas, notificaciones permitidas y pantalla desbloqueada. Repetir los casos críticos en API 24–25, 26–30, 31–32 y 33–36 según disponibilidad. Para medir demoras, registrar instante solicitado y entrega observada por separado.

P0 indica integridad o funcionamiento esencial, P1 experiencia de uso y P2 pruebas de plantilla. F01–F45 corresponden a los escenarios de la tercera fase. Los casos compartidos cubren también las fases previas. En cada ejecución anotar versión, modelo, zona, permisos, horas, resultado y evidencia en Observaciones. Comparar Medicamento, Toma, notificaciones y alarmas antes y después en los casos de escritura.

Las pruebas JVM se ejecutaron con `gradlew.bat --offline testDebugUnitTest`. Las instrumentadas solo se compilaron con `assembleDebugAndroidTest`. Para la próxima revisión, ejecutar `connectedDebugAndroidTest` en un entorno de prueba. Los resultados históricos de otras fases no acreditan esta versión.

## Automatización

| ID | Funcionalidad | Requisitos previos | Pasos | Resultado esperado | Tipo | Prioridad | Estado | Observaciones |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| U01 | PautaTest | JDK de Android Studio | Ejecutar testDebugUnitTest | Fechas, intervalos, calendario y cambios de hora correctos | JVM | P0 | Superada | — |
| U02 | CantidadesTest | JDK | Ejecutar la tarea JVM | Decimales, entradas inválidas y última dosis correctos | JVM | P0 | Superada | — |
| U03 | EstadoTomaTest | JDK | Ejecutar la tarea JVM | Clasificación y redondeos al milisegundo correctos | JVM | P0 | Superada | — |
| U04 | AvisoTest | JDK | Ejecutar la tarea JVM | Cuatro duraciones, medianoche, igualdad, identidad y repetición correctas | JVM | P0 | Superada | — |
| U05 | ExampleUnitTest | JDK | Ejecutar la tarea JVM | Aritmética básica correcta | JVM | P2 | Superada | Prueba de plantilla |
| I01 | FormularioTest | Android de pruebas | Ejecutar la clase con AndroidJUnitRunner | Validación, recreación y acceso a Guardar en oscuro correctos | Instrumentada | P0 | Compilada, pendiente | — |
| I02 | InventarioTest | Android de pruebas | Ejecutar la clase | Migración, notas, omisiones, inventario, recuperación y reversión correctos | Instrumentada | P0 | Compilada, pendiente | — |
| I03 | RecordatoriosTest | Android de pruebas | Ejecutar la clase | Sustitución, aislamiento y cancelación de alarmas correctos | Instrumentada | P0 | Compilada, pendiente | — |
| I04 | AvisosTest | Android de pruebas | Ejecutar los ocho métodos | Migración v6, persistencia, acciones distintas, ediciones, concurrencia, reversión y descuento único | Instrumentada | P0 | Compilada, pendiente | — |
| I05 | ExampleInstrumentedTest | Android de pruebas | Ejecutar la clase | Paquete de destino correcto | Instrumentada | P2 | Compilada, pendiente | — |

## Alta, edición y calendario

| ID | Funcionalidad | Requisitos previos | Pasos | Resultado esperado | Tipo | Prioridad | Estado | Observaciones |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| P01 | Primera toma | Alta en blanco | Comprobar propuesta y elegir mañana 14:35. Girar y guardar | Propuesta cercana a una hora. Se conserva fecha, modo y hora elegida | Manual | P0 | Pendiente | — |
| P02 | Validación | Formulario de alta | Probar pasado, presente, frecuencia cero y datos incompletos | Rechazo sin perder datos válidos | Manual | P0 | Pendiente | — |
| P03 | Edición compatible | Receta futura | Cambiar nombre y reponer stock. Comparar horarios | Se conservan ancla, revisión y próxima toma | Manual | P0 | Pendiente | — |
| P04 | Cambio de pauta | Cita vencida | Cambiar modo, frecuencia y próxima fecha a futura | Nueva revisión con pendiente histórica accesible y alarma antigua inválida | Manual | P0 | Pendiente | — |
| P05 | Intervalo irregular | Fija cada 7 h a las 08:00 | Recorrer posiciones y cruzar fin de año | 15:00, 22:00, 05:00 y 12:00 sin reiniciar a medianoche | Manual | P0 | Pendiente | — |
| P06 | Cambio horario | Madrid, fija de 24 h | Cruzar ambos cambios y probar una hora inexistente en el selector | Se conserva la hora civil, con salto o segunda aparición en la recurrencia. Selector rechaza hora imposible | Manual | P0 | Pendiente | — |
| P07 | Viaje | Fija y relativa con aviso aplazado | Cambiar zona horaria y después corregir reloj | Mismo instante de entrega mostrado en hora local. Ancla fija en zona original y sin duplicados | Manual | P0 | Pendiente | — |
| P08 | Confirmación anticipada | Cita futura | Confirmar en Inicio con nota | Una dosis, nota visible, avance según modo y sin omisión anticipada | Manual | P0 | Pendiente | — |
| P09 | Recuperación múltiple | Varias fijas vencidas | Abrir Inicio con última de 45 min. Repetir con más de una hora | Todas pendientes. Solo la más reciente puede avisar en el primer caso y ninguna en el segundo | Manual | P0 | Pendiente | — |
| P10 | Pausa y reposición | Recetas activa y finalizada | Agotar una y reponer. Restablecer la otra después de vencer | Sin acciones durante la pausa. Se conserva futura o relativa pendiente y se recalcula si venció durante la pausa | Manual | P0 | Pendiente | — |
| P11 | Archivo | Receta finalizada con nota | Eliminar de la lista y reabrir | Sin cita ni alarma. Historial y nota conservados | Manual | P0 | Pendiente | — |

## Omisiones, historial e Inicio

| ID | Funcionalidad | Requisitos previos | Pasos | Resultado esperado | Tipo | Prioridad | Estado | Observaciones |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| O01 | Omisión fija | Fija 08:00 cada 8 h | Omitir a las 09:15 con motivo | Siguiente a las 16:00. Motivo y hora de omisión guardados sin nota ni descuento | Manual | P0 | Pendiente | — |
| O02 | Omisión relativa | Relativa vencida | Intentar pasado y presente. Elegir 14:00 sin motivo y confirmar a las 14:20 | Solo acepta futuro. Aviso a las 14:00 y siguiente a las 22:20 con 8 h | Manual | P0 | Pendiente | — |
| O03 | Cancelar omisión | Relativa pendiente | Cancelar fecha, hora y diálogo en intentos separados | Sin cambios en cita, revisión ni stock | Manual | P0 | Pendiente | — |
| O04 | Histórica | Varias pendientes y nueva pauta | Omitir una de revisión anterior | No solicita próxima fecha ni cambia pauta o pendientes restantes | Manual | P0 | Pendiente | — |
| O05 | Repetición | Omisión abierta | Pulsar dos veces. Intentar omitir también una confirmada | Una sola omisión válida y ninguna transición desde confirmada | Manual | P0 | Pendiente | — |
| O06 | Estadísticas | Stock conocido | Omitir varias y confirmar una. Revisar porcentajes y resumen diario | Solo suma una confirmación y descuenta una dosis | Manual | P0 | Pendiente | — |
| O07 | Consulta | Omisiones con y sin motivo y una nota | Abrir lista. Borrar la nota y volver | Lista descendente intacta con horas y motivos separados | Manual | P0 | Pendiente | — |
| D01 | Transiciones | Inicio abierto antes de la cita | Observar vencimiento, 29 min 59 s y 30 min | Verde a ámbar y luego rojo con advertencia. Nunca resuelve por tiempo | Manual | P0 | Pendiente | — |
| D02 | Orden y contador | Dos medicamentos y varias fijas | Vencer a la vez. Navegar hasta futuras y resolver pendientes | Orden cronológico y contador correcto hasta próxima o vacío | Manual | P0 | Pendiente | — |
| D03 | Selección y diálogo | Confirmación abierta | Vencer otra cita y volver al diálogo | Referencia original intacta. Solo se puede resolver una vez | Manual | P0 | Pendiente | — |
| D04 | Retraso largo | Pendiente de más de 24 h | Cruzar medianoche y revisar tarjeta y resumen | Días completos y horas correctos. Resumen del nuevo día | Manual | P0 | Pendiente | — |

## Aplazamiento

| ID | Funcionalidad | Requisitos previos | Pasos | Resultado esperado | Tipo | Prioridad | Estado | Observaciones |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| F01 | Posponer 5 min | Aviso visible | Anotar instante y elegir 5 min | Destino a +5 min. Se retira el aviso y reaparece como pospuesto con fecha original | Manual | P0 | Pendiente | Medir demora real |
| F02 | Posponer 10 min | Aviso visible | Anotar instante y elegir 10 min | Destino a +10 min. Se retira el aviso y reaparece como pospuesto con fecha original | Manual | P0 | Pendiente | Medir demora real |
| F03 | Posponer 15 min | Aviso visible | Anotar instante y elegir 15 min | Destino a +15 min. Se retira el aviso y reaparece como pospuesto con fecha original | Manual | P0 | Pendiente | Medir demora real |
| F04 | Posponer 30 min | Aviso visible | Anotar instante y elegir 30 min | Destino a +30 min. Se retira el aviso y reaparece como pospuesto con fecha original | Manual | P0 | Pendiente | Medir demora real |
| F05 | Cancelar | Aviso visible | Abrir selector y cancelar. Repetir con Atrás | Misma notificación, programación, inventario e historial | Manual | P0 | Pendiente | — |
| F06 | Repetir | Aviso de las 08:00 | Posponer 15 y al reaparecer otros 10 | Solo una entrega pendiente. Referencia 08:00 en ambas | Manual | P0 | Pendiente | — |
| F07 | Fija | 08:00 cada 8 h | Posponer 30 y consultar alarmas antes y después | Alarma de las 16:00 conservada. Una sola fila pendiente de las 08:00 | Manual | P0 | Pendiente | — |
| F08 | Relativa | 08:00 cada 8 h | Posponer 30 y consultar SQLite | Proxima sigue a las 08:00 y no aparece una nueva fila en Toma | Manual | P0 | Pendiente | — |
| F09 | Antes de medianoche | Aviso a las 23:40 | Posponer 5 | Destino 23:45 del mismo día | Manual | P0 | Pendiente | — |
| F10 | Cambio de día | Aviso a las 23:55 | Posponer 15 | Destino 00:10 con fecha de mañana en Inicio y referencia original en aviso | Manual | P0 | Pendiente | — |
| F11 | Colisión | Próxima fija en 15 minutos | Intentar igualdad y después 30 min. Retrasar además una entrega válida hasta la siguiente fija | Rechazo explicado en ambos intentos. La nueva fija prevalece y la anterior sigue pendiente | Manual | P0 | Pendiente | — |
| F12 | Reinicio | Aplazamiento activo | Reiniciar antes del destino y repetir arrancando después | Rearme o recuperación única si sigue vigente. Sin ráfaga | Dispositivo físico | P0 | Pendiente | — |
| F13 | Proceso finalizado | Aplazamiento activo | Finalizar proceso en segundo plano sin forzar detención. Esperar | Entrega recuperada una vez sin abrir Inicio | Manual | P0 | Pendiente | — |
| F14 | Confirmar en Inicio | Cita pospuesta | Confirmar con nota antes de entrega | Nota guardada, una dosis y cancelación del aplazamiento | Manual | P0 | Pendiente | — |
| F15 | Omitir en Inicio | Cita pospuesta | Omitir y esperar al destino | Sin aviso residual ni descuento | Manual | P0 | Pendiente | — |
| F16 | Cambio de frecuencia | Aplazamiento activo | Modificar frecuencia y elegir nueva hora | Se invalida la entrega anterior y se conserva la histórica | Manual | P0 | Pendiente | — |
| F17 | Finalizar receta | Aplazamiento activo | Finalizar y restablecer | Sin reaparición del aplazamiento anterior | Manual | P0 | Pendiente | — |
| F18 | Desactivar | Aplazamiento activo | Desactivar en Ajustes y reactivar. Repetir bloqueando el canal y abriendo Inicio | El aplazamiento invalidado no se reactiva | Manual | P0 | Pendiente | — |
| A01 | Borrado | Base desechable con avisos | Borrar datos desde Ajustes y reabrir | Sin registros, avisos ni alarmas anteriores | Manual | P0 | Pendiente | — |
| A02 | Selector obsoleto | Selector abierto | Resolver desde Inicio o confirmar desde el aviso antes de elegir minutos | No se crea aplazamiento para la cita resuelta | Manual | P0 | Pendiente | — |
| A03 | Fallo de programación | Depurador y aviso activo | Simular excepción en programar para la pospuesta | Mensaje de error, destino revertido, aviso original y alarma ordinaria intactos | Manual | P0 | Pendiente | — |

## Confirmación rápida

| ID | Funcionalidad | Requisitos previos | Pasos | Resultado esperado | Tipo | Prioridad | Estado | Observaciones |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| F19 | Primer plano | Inicio abierto | Pulsar Confirmar toma en el panel | Una administración sin nota, respuesta breve y tarjeta actualizada | Manual | P0 | Pendiente | — |
| F20 | Segundo plano | Otra aplicación visible | Confirmar desde notificación | Se mantiene la aplicación visible y se retira el aviso | Manual | P0 | Pendiente | — |
| F21 | Proceso cerrado | Notificación visible | Finalizar proceso sin forzar detención y confirmar | El receptor registra una sola toma sin abrir Inicio | Manual | P0 | Pendiente | — |
| F22 | Fija | Cita 08:00 cada 8 h | Confirmar a las 08:35 | Fecha real 08:35 y siguiente 16:00 | Manual | P0 | Pendiente | — |
| F23 | Relativa | Cita 08:00 cada 8 h | Confirmar a las 08:35 | Siguiente 16:35 y revisión incrementada | Manual | P0 | Pendiente | — |
| F24 | Aviso repetido | Notificación tras aplazar | Confirmar y esperar | Se resuelve la cita original sin nueva repetición | Manual | P0 | Pendiente | — |
| F25 | Última dosis | Stock igual a dosis | Confirmar y revisar inventario | Stock cero, un registro y sin avisos restantes | Manual | P0 | Pendiente | — |
| F26 | Doble toque | Aviso visible | Pulsar dos veces y reenviar la misma acción en prueba | Una administración y un solo descuento | Manual | P0 | Pendiente | — |
| F27 | Carrera | Diálogo de Inicio abierto | Confirmar desde panel e Inicio casi a la vez. Repetir con omisión | Una transición válida y descuento solo si gana confirmar | Manual | P0 | Pendiente | — |
| F28 | Ya omitida | Acción guardada en prueba | Omitir y enviar la acción anterior | Sigue omitida y sin descuento | Manual | P0 | Pendiente | — |
| F29 | Generación antigua | Acción conservada al posponer | Reenviar tras nueva publicación | Sin descuento. La publicación nueva permanece | Manual | P0 | Pendiente | — |
| F30 | Receta modificada | Acción anterior disponible | Cambiar dosis, nombre o formato y reenviar. Repetir tras deshacer | Acción inválida incluso con los campos restaurados | Manual | P0 | Pendiente | — |
| F31 | Simultáneas | Dos medicamentos a la misma hora | Confirmar ambos en orden inverso | Dos registros independientes y stock correcto de cada uno | Manual | P0 | Pendiente | — |
| F32 | Pendiente anterior | Dos fijas del mismo medicamento y stock suficiente | Resolver la antigua desde Inicio | Se conserva el aviso o aplazamiento de la posterior | Manual | P0 | Pendiente | — |

## Presentación, compatibilidad y recuperación

| ID | Funcionalidad | Requisitos previos | Pasos | Resultado esperado | Tipo | Prioridad | Estado | Observaciones |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| F33 | Refresco | Otra cita seleccionada en Inicio | Posponer y confirmar una distinta desde el panel | Refresco inmediato sin perder la selección | Manual | P0 | Pendiente | — |
| F34 | Indicador | Varias citas del mismo medicamento | Posponer y recorrer tarjetas | Reloj y hora solo en la cita correcta. Botones y contador accesibles | Manual | P0 | Pendiente | — |
| F35 | Retraso original | Cita vencida hace 10 min | Posponer 15 y consultar inmediatamente | Se mantiene el retraso de 10 min | Manual | P0 | Pendiente | — |
| F36 | Umbral | Pendiente desde hace 25 min | Posponer 15 y esperar 5 | Pasa a atrasada con indicador todavía visible | Manual | P0 | Pendiente | — |
| F37 | Accesibilidad | Pantalla pequeña y grande | Probar ambos temas, letra grande, giro y TalkBack | Diálogo desplazable y acciones legibles y alcanzables | Dispositivo físico | P1 | Pendiente | — |
| F38 | Bloqueo | PIN y contenido sensible oculto | Probar acciones antes y después de desbloquear en API 24–30 y 31+ | Versión pública discreta y ningún registro bajo bloqueo. Autenticación en sistemas compatibles | Dispositivo físico | P0 | Pendiente | — |
| F39 | Permiso de notificación | API 33 o superior | Denegar, vencer, conceder y esperar siguiente cita | Sin aviso no autorizado ni repetición antigua. Siguiente elegible visible | Manual | P0 | Pendiente | — |
| F40 | Alarmas exactas | API 31 o superior | Denegar, programar, conceder y revisar rearme | Alternativa aproximada y recuperación sin duplicar | Manual | P0 | Pendiente | — |
| F41 | Batería y sonido | Equipo físico con Doze | Posponer 5 en reposo. Repetir con ahorro, canal silenciado y No molestar | Documentar demora, sonido y vibración. Respeta preferencias y no cambia volumen | Dispositivo físico | P0 | Pendiente | — |
| F42 | Apertura | Varias citas y aviso pospuesto | Pulsar cuerpo con Inicio cerrado y abierto | Se selecciona la cita exacta sin resolverla | Manual | P0 | Pendiente | — |
| F43 | Actualización v6 | Instalación de prueba con historial, omisiones y pendientes | Actualizar conservando datos y comparar tablas e índice | Versión 7 con datos previos, pospuesta cero y token nulo al migrar | Manual | P0 | Pendiente | — |
| F44 | Reversión | Base de prueba y disparador de fallo | Abortar escritura al confirmar u omitir | Sin descuento ni avance parcial. La cita sigue disponible | Manual | P0 | Pendiente | — |
| F45 | Fallo tras guardar | Depurador y receta activa | Provocar fallo al rearmar tras confirmar. Restaurar y abrir Inicio | Registro único, mensaje de sincronización y recuperación sin segundo descuento | Manual | P0 | Pendiente | — |
| R01 | Migraciones antiguas | Copias v3 y v5 con notas, recetas y preferencias | Actualizar desde cada versión y comparar tiempos, filas e índices | Conservación de registros y horas importadas. Campos nuevos inicializados | Manual | P0 | Pendiente | — |
| R02 | Actualización con aplazamiento | Instalación v7 de prueba | Actualizar paquete con entrega pendiente y sin abrir Inicio | Rearme por actualización y una sola entrega válida | Manual | P0 | Pendiente | — |
| R03 | Reinicio con historial | Pendientes y omisiones anteriores | Reiniciar y consultar historial y siguiente alarma | Persisten los estados y solo se rearman avisos válidos | Dispositivo físico | P0 | Pendiente | — |

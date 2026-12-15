<p align="center">
  <img src="app/src/main/res/drawable/logo.png" width="104" alt="Logotipo de VitalSync">
</p>

<h1 align="center">VitalSync</h1>

<p align="center">
  <a href="https://github.com/DMZ880/VitalSync/releases/latest"><img src="https://img.shields.io/github/v/release/DMZ880/VitalSync?label=Versi%C3%B3n&amp;color=3D6B50" alt="Última versión estable"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3D6B50" alt="Android 7.0 o posterior">
  <img src="https://img.shields.io/badge/Java-11-B45309" alt="Java 11">
  <img src="https://img.shields.io/badge/SQLite-003B57" alt="SQLite">
</p>

<p align="center">
  Organiza tu medicación, registra las tomas y controla las existencias desde tu dispositivo Android.
</p>

<p align="center">
  <strong><a href="https://github.com/DMZ880/VitalSync/releases/latest">⬇ Descargar la última versión estable</a></strong>
  · <a href="#instalación-en-android">Cómo instalarla</a>
  · <a href="CHANGELOG.md">Historial de versiones</a>
</p>

Proyecto de fin de ciclo de Desarrollo de Aplicaciones Multiplataforma (DAM), desarrollado por [Diego Mozo](https://github.com/DMZ880). VitalSync guarda los datos en el dispositivo y funciona sin cuenta de usuario ni servidor propio.

> VitalSync no sustituye las indicaciones del profesional sanitario.

**Índice** · [Capturas](#capturas) · [Instalación](#instalación-en-android) · [Uso](#cómo-usar-la-aplicación) · [Inventario](#inventario-y-ajustes) · [Avisos y limitaciones](#avisos-y-limitaciones-conocidas) · [Compilación](#ejecutar-el-proyecto) · [Pruebas](#pruebas) · [Código](#estructura-del-código)

## Capturas

| Alta de medicamento | Primera toma y horario | Toma pendiente |
| :---: | :---: | :---: |
| ![Formulario de alta](docs/capturas/Alta.png) | ![Elección de horario](docs/capturas/Modo.png) | ![Resumen diario con una cita pendiente](docs/capturas/Pendiente.png) |

Capturas del emulador durante las pruebas de la rama principal con datos de ejemplo.

## Instalación en Android

[Descargar VitalSync v1.0.1](https://github.com/DMZ880/VitalSync/releases/download/v1.0.1/VitalSync-v1.0.1.apk) · [SHA-256](https://github.com/DMZ880/VitalSync/releases/download/v1.0.1/VitalSync-v1.0.1.apk.sha256)

Requiere **Android 7.0 (API 24) o posterior**. El paquete es `com.diegomozo.vitalsync`.

> [!WARNING]
> Si tienes una compilación de depuración, conserva tus datos antes de cambiar de firma. Android impide instalar esta versión encima y desinstalar elimina los datos privados. VitalSync no ofrece importación automática del historial.

1. Descarga la APK desde GitHub Releases. Puedes comparar el resultado de `Get-FileHash .\VitalSync-v1.0.1.apk -Algorithm SHA256` en PowerShell con el archivo de verificación.
2. Abre la APK y autoriza la instalación desde esa fuente si Android lo solicita. Puedes retirar el permiso después.
3. Abre VitalSync, permite las notificaciones y revisa el acceso a alarmas exactas si está disponible.

## Cómo usar la aplicación

1. Pulsa **+** y escribe el nombre, la dosis, las existencias y el intervalo en horas enteras positivas. Usa la misma unidad para dosis y stock (mg, ml, pastillas, gotas o g). Admite coma o punto decimal. La dosis debe ser positiva y el stock puede ser cero.
2. En **Primera toma**, elige una fecha y hora futuras. Se propone aproximadamente una hora después del alta. Elige el modo, revisa la previsión y pulsa **Guardar medicamento**.
3. En **Inicio**, recorre las citas con la flecha. La tarjeta verde indica una toma futura. Al llegar la hora cambia a **Toma pendiente** y a los 30 minutos pasa a **Toma atrasada**. El contador incluye las vencidas sin resolver. El tiempo por sí solo nunca confirma una toma.
4. **Confirmar toma** permite añadir una nota opcional, incluso al confirmar anticipadamente. SQLite guarda la hora real y descuenta una dosis en la misma transacción.
5. **Omitir toma** está disponible a partir de la hora programada. Puedes indicar un motivo. La omisión no descuenta stock ni cuenta como administración. Para una cita relativa vigente debes elegir el siguiente aviso futuro.
6. En **Notas**, consulta las notas clínicas o pulsa **Ver tomas omitidas** para ver las horas y los motivos. Borrar una nota conserva la toma.

### Ejemplo de funcionamiento

Para una cita a las 08:00 cada 8 horas, con 5 unidades y dosis de 1 unidad, confirmar a las 08:35 deja 4 unidades en ambos modos.

| Modo | Siguiente cita | Regla |
| --- | --- | --- |
| Horario fijo | 16:00 | Mantiene el calendario de la zona de origen. Cada vencimiento pendiente se conserva por separado. |
| Desde la última toma (inicial) | 16:35 | Cuenta el intervalo desde la confirmación real. |

Al editar nombre o existencias se conserva el horario mientras siga habiendo dosis. Cambiar modo, frecuencia o próxima cita inicia una nueva pauta con fecha futura. Resolver una cita histórica conserva la programación vigente.

## Inventario y ajustes

- **Mi inventario** permite consultar la cantidad restante, la frecuencia y el estado de cada receta. Toca un medicamento para modificarlo, finalizar la receta o restablecerla. Editar las existencias de una receta finalizada conserva su estado.
- **Stock bajo** aparece cuando queda un 20 % o menos de la cantidad inicial estimada de un medicamento activo. El inventario muestra la cantidad disponible y la referencia estimada. La aplicación calcula esa referencia sumando al stock actual las tomas confirmadas multiplicadas por la dosis actual.
- **Ajustes** permite cambiar el tamaño de letra de la tarjeta de próxima toma, activar o desactivar los avisos y borrar los datos locales previa confirmación.

## Avisos y limitaciones conocidas

En la versión 1.0.1, Inicio y Ajustes permiten revisar los bloqueos de notificaciones, las restricciones en segundo plano y el acceso a alarmas exactas. Al volver a Ajustes se sincronizan los recordatorios.

VitalSync muestra una notificación por medicamento. Toca el cuerpo para abrir la cita en Inicio. **Confirmar toma** registra la administración sin nota desde el panel, con el dispositivo desbloqueado. Las acciones caducadas se rechazan.

**Posponer** permite elegir 5, 10, 15 o 30 minutos y volver a aplazar al recibir el aviso. La hora original, el cálculo del atraso y el inventario se mantienen. Inicio indica hasta cuándo se ha pospuesto. El aviso adicional se programa por separado y debe quedar antes de la siguiente cita fija.

Al finalizar o archivar la receta, agotar las dosis o desactivar los avisos se cancelan los recordatorios. Las preferencias de notificaciones y el modo oscuro se controlan en **Ajustes**. Desde Android 13 concede permiso de notificaciones y comprueba el canal en Android 8 o posterior. Desde Android 12, sin acceso a alarmas exactas se usa una programación aproximada.

Inicio, el arranque, las actualizaciones y los cambios de hora, zona o concesión del acceso exacto permiten recuperar la programación. Al recuperar varias fijas se avisa como máximo de la última con menos de una hora de retraso. Un aplazamiento vencido aún vigente puede recuperarse más tarde. Al viajar se muestra el instante en hora local.

Salir de la aplicación o terminar su proceso deja las alarmas en Android. Tras una detención forzada o revocar el acceso exacto puede ser necesario volver a abrir Inicio. El ahorro de batería, los permisos, el fabricante y No molestar pueden afectar a la entrega o al sonido. La puntualidad no está garantizada.

> [!IMPORTANT]
> VitalSync no crea ni modifica alarmas en Reloj. Si usaste una versión anterior, revisa en Reloj las alarmas con la etiqueta «VitalSync» y elimina las que ya no necesites.

## Ejecutar el proyecto

Necesitas Android Studio, el SDK de Android 36 y un emulador o dispositivo con Android 7.0 (API 24) o posterior. Para ejecutar Gradle puedes usar JDK 17. El código Java del módulo se compila con compatibilidad Java 11.

```bash
git clone https://github.com/DMZ880/VitalSync.git
cd VitalSync
```

Abre la carpeta `VitalSync` en Android Studio, espera a que termine la sincronización de Gradle, selecciona el módulo `app` y pulsa **Run**.

Para generar una APK de depuración desde la raíz del proyecto, usa el Gradle Wrapper incluido.

| Entorno | Comando |
| --- | --- |
| Windows (PowerShell) | `.\gradlew.bat :app:assembleDebug` |
| macOS o Linux | `sh gradlew :app:assembleDebug` |

La APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.

Para compilar la variante de producción y validarla en Windows, ejecuta `.\gradlew.bat assembleRelease testReleaseUnitTest lintRelease`. El resultado es `app/build/outputs/apk/release/app-release-unsigned.apk`. La firma se realiza fuera del proyecto con `apksigner`. La clave privada se conserva por separado.

## Pruebas

### Resultados y alcance

| Validación | Resultado |
| --- | --- |
| v1.0.1 · Pruebas unitarias de release | 15/15 |
| v1.0.1 · Lint de release | 0 errores y 113 advertencias |
| v1.0.1 · APK firmada en emulador Android 17 (API 37) | Actualización desde v1.0.0 y arranque en frío correctos |
| v1.0.1 · Pruebas instrumentadas | 37/37 en Android 16 y 37/37 en Android 17 |
| Fase previa · Moto G56 5G con Android 15 | 11/11 pruebas funcionales y aviso con ahorro de batería correctos |
| Fase previa · Actualización en emulador | Datos conservados de 1.0 a 1.0.1 con firma de depuración |

La prueba de actualización solo cubre instalaciones con la misma firma. Las pruebas previas corresponden a compilaciones de desarrollo.

### Ejecución de las pruebas

Desde PowerShell, ejecuta las tareas con el JDK de Android Studio. Comprueba con ADB que el único destino conectado sea un emulador desechable. La tarea instrumentada instala y desinstala la aplicación.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest lintDebug
adb devices -l
.\gradlew.bat connectedDebugAndroidTest
```

Consulta el [plan de pruebas](PLAN_PRUEBAS_ALARMAS.md) y la [revisión final](REVISION_FINAL_ALARMAS.md).

## Estructura del código

La interfaz utiliza Java, vistas XML, AndroidX y Material Components. El proyecto usa Gradle 8.13 y Android Gradle Plugin 8.13.2.

| Componente | Responsabilidad |
| --- | --- |
| [MainActivity](app/src/main/java/com/diegomozo/vitalsync/MainActivity.java) | Ordena las próximas tomas, procesa las confirmaciones y muestra el inventario. |
| [SegundoActivity](app/src/main/java/com/diegomozo/vitalsync/SegundoActivity.java) | Gestiona el alta y la edición de medicamentos. |
| [NotasActivity](app/src/main/java/com/diegomozo/vitalsync/NotasActivity.java) y [AjustesActivity](app/src/main/java/com/diegomozo/vitalsync/AjustesActivity.java) | Muestran las notas y las preferencias de la aplicación. |
| [MedicamentoController](app/src/main/java/com/diegomozo/vitalsync/Controllers/MedicamentoController.java) | Consulta y actualiza medicamentos, existencias, tomas y notas. |
| [BaseDatosLocal](app/src/main/java/com/diegomozo/vitalsync/Models/BaseDatosLocal.java) | Crea y actualiza el esquema de SQLite. |
| [Layouts XML](app/src/main/res/layout) | Definen las pantallas y las filas de las listas. |
| Pauta, Aviso y EstadoToma | Calculan el calendario, validan la publicación y clasifican la cita. |
| Recordatorios, Alarma, PosponerActivity y ConfirmarToma | Coordinan AlarmManager, la publicación y las acciones con SQLite. |

El esquema v7 de `vitalsync.db` guarda la pauta, revisión, próxima hora, aviso, aplazamiento y token en `Medicamento`. El índice único `toma_pauta` identifica cada cita de `Toma` por medicamento, revisión y hora programada. Las notas y los motivos de omisión se guardan por separado. La tabla histórica `Alarma` no interviene. Al migrar se importan las horas antiguas de `VitalSyncPrefs`, que conserva las preferencias de interfaz y avisos.

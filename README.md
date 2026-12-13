<p align="center">
  <img src="app/src/main/res/drawable/logo.png" width="104" alt="Logotipo de VitalSync">
</p>

# VitalSync

**VitalSync es una aplicación Android para organizar la medicación, registrar las tomas y controlar las existencias.** La pantalla principal reúne la próxima toma y el inventario. Al confirmar una toma, la aplicación descuenta la dosis, guarda la hora real y calcula el siguiente aviso.

Proyecto de fin de ciclo de Desarrollo de Aplicaciones Multiplataforma (DAM), desarrollado por [Diego Mozo](https://github.com/DMZ880). Funciona sin cuenta de usuario ni servidor propio.

## Cómo usar la aplicación

1. Abre el menú y selecciona **Añadir Medicamento**. Introduce el nombre, la dosis, el formato, el stock inicial y el intervalo en horas. Usa la misma unidad para la dosis y las existencias. Puedes elegir mg, ml, pastillas, gotas o g. Admite coma o punto decimal. La dosis debe ser positiva, las existencias pueden ser cero y el intervalo se indica en horas enteras positivas.
2. Pulsa **Guardar medicamento**. En **Próxima toma** aparecen los medicamentos activos con cantidad suficiente para una dosis, ordenados por hora. Si hay varios, usa el botón de cambio para recorrerlos.
3. Comprueba qué medicamento aparece en la tarjeta y pulsa **Confirmar toma**. Revisa el nombre y la dosis en el diálogo, escribe una nota si quieres y pulsa **Confirmar**. **Cancelar** conserva las existencias. La toma y el descuento se guardan en una única transacción de SQLite.
4. Abre **Ver Notas Clínicas** para consultar las anotaciones, empezando por la más reciente. Al borrar una nota se conserva el registro de la toma.

### Ejemplo de funcionamiento

Con un medicamento ficticio llamado *Demo*, el inventario y los horarios cambian así para un intervalo de 8 horas y una dosis de 1 unidad.

| Acción | Existencias | Próxima toma |
| --- | ---: | ---: |
| Registrar *Demo* a las 08:00 | 10 | 16:00 |
| Confirmar la toma a las 16:15 | 9 | 00:15 del día siguiente |

La primera hora se calcula desde el momento del alta. Después, el intervalo empieza a contar desde **la hora de confirmación**. Por eso, en el ejemplo, la siguiente toma se desplaza 15 minutos.

## Inventario y ajustes

- **Mi inventario** permite consultar la cantidad restante, la frecuencia y el estado de cada receta. Toca un medicamento para modificarlo, finalizar la receta o restablecerla. Editar las existencias de una receta finalizada conserva su estado.
- **Stock bajo** aparece cuando queda un 20 % o menos de la cantidad inicial estimada de un medicamento activo. La aplicación estima esa cantidad sumando al stock actual las tomas confirmadas multiplicadas por la dosis actual.
- **Ajustes** permite cambiar el tamaño de letra de la tarjeta de próxima toma, activar o desactivar los avisos y borrar los datos locales previa confirmación.

## Cómo funcionan los avisos

Con **Notificaciones** activadas, VitalSync mantiene un único recordatorio interno por medicamento. Confirmar una toma o cambiar la frecuencia sustituye el aviso anterior y calcula la siguiente hora desde ese momento. Editar solo el nombre o las existencias conserva la hora si sigue habiendo dosis suficientes.

Al finalizar una receta, eliminarla o quedar menos de una dosis, se cancela su aviso. Desactivar las notificaciones conserva las horas. Al reactivarlas o reiniciar el teléfono, se recuperan los avisos futuros.

Android necesita permiso para mostrar notificaciones. Si no se permite el acceso a alarmas exactas, el sistema puede retrasar los avisos.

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

## Pruebas

Desde PowerShell, ejecuta `.\gradlew.bat :app:testDebugUnitTest` para comprobar los cálculos y la validación. Con un emulador de pruebas conectado, ejecuta `.\gradlew.bat :app:connectedDebugAndroidTest` para comprobar el formulario y las operaciones de SQLite. Usa un emulador sin datos personales, ya que Gradle instala y desinstala la aplicación durante las pruebas.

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

La base de datos local `vitalsync.db` relaciona cada registro de `Toma` con un `Medicamento` mediante `idMedicamento`. La nota opcional se guarda en la propia toma. El esquema también incluye la tabla `Alarma`, aunque el flujo actual guarda la hora de la siguiente toma en `SharedPreferences` (`VitalSyncPrefs`), junto con las preferencias de la interfaz y los avisos.

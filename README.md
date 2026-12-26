# Arena Corp by PRESIONLAB

Pantalla de inicio (launcher) para teléfonos Android de trabajo: la hora, la red a la que estás conectado y tus
herramientas, sin nada que distraiga.

| Inicio | Configuración |
| --- | --- |
| <img src="capturas/inicio.png" width="300" alt="Inicio"> | <img src="capturas/configuracion.png" width="300" alt="Configuración"> |

*In English: a simple Android home screen for work phones. Big clock, current Wi-Fi and IP (tap to copy), pinned apps on
top and an A–Z list. The interface is in Spanish.*

## Qué hace

- **Red Wi-Fi y tu IP** a la vista; al tocarla, la IP se copia.
- **Escanear** abre [Rastro](https://github.com/presionlab-code), la app de PRESIONLAB para encontrar equipos en la red
  (privada). Si no está instalada, solo avisa.
- **Apps fijadas** arriba, en el orden que quieras, y el resto en una lista de la A a la Z.
- **Buscar app** sin importar acentos ni mayúsculas.
- Mantén pulsada una app para fijarla, ver su información o desinstalarla.
- Modo claro, oscuro o el del teléfono.

## Instalar

1. En el teléfono, baja el archivo `.apk` de la [última versión](https://github.com/presionlab-code/arena-corp/releases/latest).
2. Ábrelo y permite instalar apps de esa fuente cuando Android lo pida.
3. Pulsa el botón de inicio, escoge **Arena Corp** y luego **Siempre**.

Necesita Android 8 o más nuevo. Si tenías una versión anterior a la 0.3.0, desinstálala primero: cambió la firma, y las
apps fijadas se escogen de nuevo.

**Actualizar:** Configuración (el engranaje) → **Buscar actualización**. No pide ningún código.

**Quitarla:** Ajustes de Android → Apps → App de inicio, escoge otra y desinstala Arena Corp.

## Privacidad

No tiene cuentas, anuncios ni estadísticas. Solo se conecta a GitHub, y solo cuando buscas una actualización.

| Permiso | Para qué |
| --- | --- |
| Estado del Wi-Fi | Mostrar tu IP |
| Internet | Buscar y bajar actualizaciones |
| Instalar y desinstalar apps | Actualizarse y el botón Desinstalar; Android siempre pide confirmar la desinstalación |

## Para desarrollar

Kotlin y Jetpack Compose. Hace falta el SDK de Android y Java 21.

```bash
./gradlew :app:assembleDebug      # APK de prueba en app/build/outputs/apk/debug
./publicar.sh --ensayo            # arma el APK firmado sin publicar (solo con la llave de PRESIONLAB)
./publicar.sh                     # publica la versión en Releases
```

| Archivo | Qué hay |
| --- | --- |
| `MainActivity.kt` | Todas las pantallas |
| `Apps.kt` | Lista de apps, fijadas, IP y nombre de la red |
| `Actualizar.kt` | El botón de actualizar |
| `herramientas/iconos.py` | Crea el ícono |

## Licencia

© 2026 PRESIONLAB. Todos los derechos reservados: puedes ver el código e instalar la app, pero no redistribuirla ni
modificarla sin permiso. Las fuentes Geist y Red Hat Display llevan licencia SIL OFL
([`licencias/FUENTES-OFL.txt`](licencias/FUENTES-OFL.txt)).

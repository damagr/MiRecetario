# MiRecetario

App Android para guardar recetas a partir de un enlace, un texto pegado o capturas de pantalla, con los ingredientes y sus cantidades aparte.

Sin cuentas, sin servidor propio y sin servicios de IA: las recetas se guardan en el móvil. Solo hace falta internet para importar desde un enlace y para buscar actualizaciones.

[**Descargar la última versión**](https://github.com/damagr/MiRecetario/releases/latest) · Android 8.0 o superior

## Qué hace

- **Importa desde Compartir.** En el navegador, *Compartir → MiRecetario* basta; no hay que copiar nada. También acepta texto e imágenes de otras apps.
- **Separa las cantidades.** «200 g de harina», «Patatas: 2 medianas» o «Sal al gusto» se muestran con el ingrediente a un lado y la cantidad al otro.
- **Deja revisar antes de guardar.** Título, raciones, ingredientes y pasos se pueden corregir al importar y también después.
- **Cabe en una tarjeta.** Con el móvil en horizontal, una tabla enseña por niveles cada ingrediente, su cantidad y qué se hace con él (picar, mezclar, hornear 30 min). Al tocar una acción se lee el paso completo. Si la receta no se presta, pone los ingredientes a un lado y los pasos en columnas.
- **Organiza en carpetas.** Se pueden mover varias recetas a la vez, y renombrar o juntar carpetas.
- **Conserva el enlace original**, para volver a la web desde la receta.
- **Se actualiza sola, con tu permiso.** Al abrirse avisa si hay una versión nueva y la descarga; Android pide confirmación para instalarla.

## Instalar

1. Descarga el APK desde [Releases](https://github.com/damagr/MiRecetario/releases/latest) en el móvil.
2. Ábrelo y, si Android lo pide, permite instalar apps de ese origen.

La primera vez que actualices desde la app, Android pedirá ese mismo permiso para MiRecetario.

## Importar una receta

| Origen | Cómo |
| --- | --- |
| Página web | Comparte la página con MiRecetario, o pulsa **Añadir receta** y pega el enlace |
| Texto | Compártelo o pégalo en **Añadir receta** |
| Capturas | Comparte una o varias, o pulsa **Añadir receta → Leer de capturas** |

**Instagram** no deja leer publicaciones sin iniciar sesión, así que con un enlace suyo la app pide capturas o el texto de la publicación.

Si no distingue los ingredientes en un texto o una captura, escribe «Ingredientes» y «Preparación» en la línea anterior a cada parte y vuelve a importar.

## Cómo funciona

- **Webs:** lee los datos estructurados de la página (JSON-LD y microdatos de schema.org) y los apartados «Ingredientes» y «Preparación». Como muchas webs los rellenan a medias, compara las tres fuentes y se queda con la más completa para cada parte.
- **Texto:** reconoce los títulos de cada apartado; si no hay título de ingredientes, toma las líneas que empiezan por una cantidad. Quita hashtags, viñetas y emojis del principio de línea.
- **Capturas:** ML Kit reconoce el texto en el propio móvil. Después se unen las líneas partidas y se descartan las repetidas entre capturas.

## Desarrollo

Kotlin, Jetpack Compose (Material 3), Room, jsoup y ML Kit. Necesitas JDK 21 (la versión que usa la integración continua) y el SDK de Android 37.1.

```sh
./gradlew testDebugUnitTest   # pruebas
./gradlew assembleDebug       # APK en app/build/outputs/apk/debug/
./gradlew installDebug        # instalar en un móvil conectado
```

La versión de depuración usa el mismo identificador que la publicada, pero otra firma: no se puede instalar encima. Desinstalar la publicada **borra las recetas guardadas**, así que mejor usa un emulador u otro móvil.

El código está en `app/src/main/java/com/mirecetario/`:

| Archivo | Contenido |
| --- | --- |
| `MainActivity.kt` | Pantallas y entrada desde Compartir |
| `CardScreen.kt` | Receta en una tarjeta horizontal |
| `CookingActions.kt` | Acciones, tiempos y temperaturas de cada paso |
| `RecipeTable.kt` | Qué ingredientes lleva cada paso, para la tarjeta |
| `RecipeViewModel.kt` | Estado de la app e importación |
| `RecipeParser.kt` | Extracción de recetas de webs y texto |
| `Ingredient.kt` | Separación de cantidad y nombre |
| `Screenshots.kt` | Lectura de capturas |
| `RecipeDatabase.kt` | Base de datos y migraciones |
| `Updater.kt` | Búsqueda e instalación de actualizaciones |
| `Theme.kt` | Colores y tipografías |

## Publicar una versión

1. Sube `appVersion` en `app/build.gradle.kts` (por ejemplo, de `1.0.0` a `1.1.0`).
2. Haz push a `main`.

GitHub Actions pasa las pruebas y publica el APK firmado en **Releases**. Si ya existe la etiqueta de esa versión, solo se pasan las pruebas.

Para firmar, el repositorio necesita dos secretos de Actions:

- `KEYSTORE_BASE64`: el almacén de claves en base64, con una clave de alias `mirecetario`.
- `KEYSTORE_PASSWORD`: la contraseña, la misma para el almacén y la clave.

Guarda una copia del almacén de claves: si se pierde, las apps ya instaladas no podrán actualizarse.

## Licencia

El código es abierto, con [licencia MIT](LICENSE): puedes usarlo, modificarlo y distribuirlo conservando el aviso de copyright.

Las tipografías Caprasimo y Figtree tienen su propia licencia, SIL OFL (ver `licenses/`).

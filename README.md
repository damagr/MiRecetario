# MiRecetario

App Android para guardar recetas a partir de un enlace o de un texto pegado, con los ingredientes y sus cantidades aparte. Funciona sin IA ni servidores; solo necesita internet al importar.

## Publicar una versión

1. Sube `appVersion` en `app/build.gradle.kts` (por ejemplo, de `1.0.0` a `1.1.0`).
2. Haz push a `main`.

GitHub Actions pasa las pruebas y publica el APK firmado en **Releases**. Si la versión no cambia, solo se pasan las pruebas.

La app comprueba al abrirse si hay una release nueva y permite instalarla desde la propia pantalla principal.

## Compilar en local

```
./gradlew testDebugUnitTest assembleDebug
```

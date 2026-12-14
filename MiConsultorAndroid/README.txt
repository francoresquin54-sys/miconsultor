MiConsultor Android — proyecto APK nativo
========================================

La aplicación es nativa Android (Kotlin), no requiere hosting y no tiene
permisos de internet. Los productos se guardan en SQLite en el teléfono.

Incluye:
- Inicio con accesos a escáner y productos.
- Alta, edición, eliminación y búsqueda por nombre/código.
- Precios en pesos argentinos.
- Escáner con CameraX + Google ML Kit Barcode Scanning.
- Reconocimiento EAN-13, EAN-8, UPC y otros formatos compatibles.
- Base local persistente; no hay cuentas, ventas, stock ni facturación.

COMPILAR APK
1. En una computadora instalá Android Studio (versión reciente).
2. Abrí la carpeta MiConsultorAndroid como proyecto.
3. Permití que Gradle descargue las dependencias la primera vez
   (esto solo hace falta para compilar; la app instalada funciona offline).
4. Elegí Build > Build Bundle(s) / APK(s) > Build APK(s).
5. El APK de depuración queda en:
   app/build/outputs/apk/debug/app-debug.apk
6. Pasalo al teléfono Android y tocá el archivo para instalarlo.
   Android puede pedir habilitar "Instalar apps desconocidas" para
   la aplicación desde la que abriste el APK.

REQUISITOS
- Android 6.0 (API 23) o posterior.
- Cámara para escanear. La búsqueda manual funciona sin cámara.
- Para compilar: Android Studio, Android SDK 35 y conexión inicial
  para descargar Gradle/dependencias.
- Después de instalar, las funciones y la base de productos trabajan
  sin internet.

NOTA
Este paquete contiene el proyecto fuente completo. En el entorno de
esta conversación no hay Android SDK/Gradle configurado, por lo que
no se pudo compilar ni probar un APK binario aquí.

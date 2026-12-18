# Reglas de ofuscación. Las librerías usadas (Room, Hilt, kotlinx.serialization)
# traen sus propias reglas; agregar aquí solo lo específico de la app.

# pdfbox-android (lector de catálogos PDF, Fase 4).
# El decodificador JPEG 2000 es opcional y no se incluye.
-dontwarn com.gemalto.jp2.JP2Decoder
-dontwarn com.gemalto.jp2.JP2Encoder
# PDFBox carga fuentes, filtros y tablas por nombre: se conserva completo para
# que la lectura de catálogos no falle solo en la versión de tienda.
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }

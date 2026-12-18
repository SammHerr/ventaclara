# VentaClara (nombre provisional)

> Libreta digital para vendedoras por catálogo: inventario, catálogos, pedidos, clientas, ventas y abonos, en una app Android que funciona sin internet.

| Campo | Valor |
|---|---|
| Versión del documento | 0.6 (Fase 4: importador de catálogos PDF) |
| Fecha | 2026-12-18 |
| Estado | **Fase 4 terminada:** importación de catálogos PDF en el teléfono (146 de 146 productos NICE con código y precio, foto recortada), revisión, ajuste de foto, búsqueda y alta al inventario. 90 pruebas en verde. |
| Plataforma inicial | Android (teléfonos y tabletas) |
| Marca inicial | NICE (joyería y accesorios, México) |

---

## Índice

1. [Descripción general](#1-descripción-general)
2. [Problemática](#2-problemática)
3. [Objetivos](#3-objetivos)
4. [Alcance](#4-alcance)
5. [Fuentes analizadas](#5-fuentes-analizadas)
6. [Requerimientos funcionales](#6-requerimientos-funcionales)
7. [Requerimientos no funcionales](#7-requerimientos-no-funcionales)
8. [Tecnologías seleccionadas](#8-tecnologías-seleccionadas-y-justificación)
9. [Arquitectura](#9-arquitectura)
10. [Modelo de datos](#10-modelo-de-datos)
11. [Estructura del proyecto](#11-estructura-del-proyecto)
12. [Módulos y funcionalidades](#12-módulos-y-funcionalidades)
13. [Reglas de negocio](#13-reglas-de-negocio)
14. [Extractor de catálogos PDF](#14-extractor-de-catálogos-pdf)
15. [Precios, descuentos y ganancias](#15-precios-descuentos-y-ganancias)
16. [Abonos y cuentas por cobrar](#16-abonos-y-cuentas-por-cobrar)
17. [Interfaz y experiencia de usuario](#17-interfaz-y-experiencia-de-usuario)
18. [Seguridad, respaldo y confiabilidad](#18-seguridad-respaldo-y-confiabilidad)
19. [Funcionamiento sin conexión y crecimiento futuro](#19-funcionamiento-sin-conexión-y-crecimiento-futuro)
20. [Funcionalidades adicionales propuestas](#20-funcionalidades-adicionales-propuestas)
21. [Estrategia de desarrollo](#21-estrategia-de-desarrollo)
22. [Estrategia de pruebas](#22-estrategia-de-pruebas)
23. [Plan por fases y MVP](#23-plan-de-implementación-por-fases-y-mvp)
24. [Instalación y ejecución](#24-requisitos-de-instalación-y-ejecución)
25. [Estado actual](#25-estado-actual-del-desarrollo)
26. [Limitaciones conocidas y pendientes de información](#26-limitaciones-conocidas-e-información-pendiente)
27. [Próximos pasos](#27-próximos-pasos)
28. [Registro de decisiones](#28-registro-de-decisiones-adr)

---

## 1. Descripción general

VentaClara es una aplicación móvil para personas que venden productos por catálogo (inicialmente NICE). Sustituye la libreta de papel con:

- Un **catálogo digital** generado automáticamente a partir de los PDF oficiales.
- Un **inventario** con historial de entradas y salidas.
- Una **lista de pedidos** a la marca, que se comparte por WhatsApp.
- Una **libreta de clientas** con su historial de compras, abonos y saldo.
- **Ventas** de contado y a crédito, con abonos por producto o generales.
- **Ganancias y reportes** fáciles de leer.

Todo funciona en el teléfono, sin internet y sin costo de servidores. La arquitectura deja lista la puerta para sincronización en la nube, otras marcas y otras plataformas.

## 2. Problemática

- Las vendedoras anotan productos, pedidos, ventas y abonos en libretas. La información se pierde, se borra o se vuelve difícil de consultar.
- Calcular cuánto debe cada clienta, y por qué pieza, es lento y propenso a errores, sobre todo con abonos parciales.
- Para pedir mercancía hay que hojear el catálogo, copiar códigos a mano y enviarlos por WhatsApp.
- No saben con precisión cuánto ganan, cuánto tienen invertido en mercancía ni cuánto dinero está en la calle.
- Los catálogos cambian cada mes, con productos nuevos y productos que se repiten de ediciones anteriores.

## 3. Objetivos

**General:** digitalizar el negocio de una vendedora por catálogo en una app sencilla, confiable y que no pierda datos.

**Específicos:**

1. Registrar una venta en menos de 30 segundos y un abono en menos de 10.
2. Saber en todo momento cuánto debe cada clienta, por venta y por pieza.
3. Importar un catálogo PDF de NICE y obtener sus productos (código, precio, medida y foto) sin captura manual.
4. Armar y compartir un pedido por WhatsApp en pocos toques.
5. Conocer ganancia real, valor del inventario y dinero por cobrar.
6. Garantizar que la información sobreviva a un cambio o pérdida de teléfono.
7. No depender de reglas de NICE en el núcleo, para poder sumar otras marcas.

## 4. Alcance

**Incluido en el proyecto:** productos y variantes, inventario, catálogos digitales e importación de PDF, pedidos, clientas, ventas, abonos y cuentas por cobrar, descuentos y ganancias, reportes, respaldo y restauración, funciones adicionales priorizadas (sección 20).

**Fuera de alcance por ahora (diseño preparado, sin implementar):** sincronización entre dispositivos, cuenta en la nube, iOS o web, varios usuarios por negocio, facturación electrónica (CFDI), cobro con tarjeta dentro de la app, integración directa con sistemas de NICE (no hay API pública conocida).

## 5. Fuentes analizadas

### 5.1 Catálogo `CAT_NICE_1026_MX_WEB_baja.pdf`

| Dato | Hallazgo |
|---|---|
| Páginas | 32, generado con Adobe InDesign, 481.9 × 623.6 pt |
| Capa de texto | **Sí.** Los códigos, medidas y precios son texto real, no imagen. |
| Productos detectados | **91 códigos únicos** en las páginas 3 a 25 (impares y algunas pares) |
| Páginas sin productos | Portada, páginas de ambiente con modelo, y páginas 26 a 32 (oportunidad de negocio, testimonios, aniversario, viajes) |
| Imágenes | Las fotos están **cortadas en mosaico** (cuadros de ~173 pt) que no corresponden a un producto cada uno. No hay una imagen por producto. |
| Categorías | Joyería (collares, aretes, anillos, pulseras, sets) y lentes de sol (pág. 24–25) |

### 5.2 Catálogo `CAT_NICE_1126_MEN_MX.pdf`

| Dato | Hallazgo |
|---|---|
| Páginas | 30, 595.3 × 765.4 pt, 28 MB |
| Capa de texto | **Sí** |
| Productos detectados | **55 códigos únicos**, en páginas impares 3 a 29 |
| Imágenes | **Una sola imagen por página** (página completa a ~300 dpi). La foto de cada producto debe recortarse de la página. |
| Colección | "MEN´S COLLECTION" (cadenas, pulseras, anillos, ear cuffs) |

### 5.3 Estructura de la etiqueta de producto (ambos catálogos)

Cada producto tiene un bloque de texto centrado junto a su foto, con este patrón:

```
[*]CÓDIGO[L]          ← p. ej. 1026032L, *1026045, 926256
[DIAMONICE MR]        ← opcional: material/línea
MEDIDA / TIPO         ← "42 cm + 10 cm ext.", "Poste", "6 al 10", "Ajustable"…
🇲🇽 $PRECIO           ← precio público con bandera de México (gráfico vectorial)
```

Observaciones relevantes para el diseño:

- **No hay nombre comercial** del producto. El nombre debe generarse ("Collar 1026031") o capturarse por la vendedora. No se inventa.
- **El prefijo `*`** remite a la nota al pie "*El tono del color de las piedras o perlas puede variar". Se guarda como atributo, no como parte del código.
- **El sufijo `L`** aparece en 49 de 146 códigos. Su significado no está explicado en el catálogo. Se conserva como parte del código y queda como **pregunta abierta** (sección 26).
- **Códigos de ediciones anteriores** se repiten (p. ej. `926256`, `926734`): los primeros dígitos parecen indicar la edición (`1026` = octubre 2026, `926` = septiembre 2026). Esto permite detectar productos repetidos entre ediciones.
- Los lentes de sol (`426483`, `526465`, etc.) no tienen medida, solo código y precio.
- Textos legales por página: "Piedras de cristal y/o Diamonice", "Joyería con 4 baños de oro de 18 kilates, platino o cobalto", "Las joyas se muestran a una escala menor de su tamaño real", "Armazón de policarbonato, Protección UV400", "Accesorios disponibles hasta agotar existencias". Se guardan como **notas de la página** y se asocian a sus productos.
- El catálogo **no** contiene: descripción individual, color, categoría explícita, costo para la vendedora ni tabla de descuentos.

### 5.4 Resultado de la prueba de extracción

Se escribió un prototipo (ver [`tools/catalog-prototype/`](tools/catalog-prototype/)) que lee el texto con coordenadas y agrupa cada etiqueta:

| Catálogo | Códigos | Con precio | Con medida/tipo |
|---|---|---|---|
| 1026 | 91 | 87 (4 fallos de agrupación corregibles) | 83 (los 8 sin medida son lentes, correcto) |
| 1126 MEN | 55 | 55 | 55 |

El recorte de fotos con un método simple (asignar cada píxel no blanco a la etiqueta más cercana) funcionó en piezas aisladas, pero falla cuando hay fotos de ambiente (modelo) en la misma página. Esto confirma la estrategia de la sección 14: **detección automática con revisión y ajuste manual del recorte**.

### 5.5 Audios de WhatsApp

Los dos audios (1 min 17 s y 1 min 52 s) no se transcribieron. El usuario confirmó (2026-12-18) que **ya no hace falta**: los requerimientos escritos cubren lo necesario. Los marcados como *(audio)* provienen de su descripción.

### 5.6 Plan de carrera NICE (documento "AÑO 2018", vigencia 2017)

Fuente de la tabla de descuentos por nivel, compartida por el usuario:

| Nivel | Descuento | Requisito resumido |
|---|---|---|
| Empresario | 25 % | Inscripción con kit |
| Cobre | 30 % | 700 puntos |
| Bronce | 35 % | 1,000 puntos |
| Plata | 40 % | 2,000 puntos |
| Oro (y Oro Ejecutivo, Senior, Master, Diamante, Diamante Master) | 45 % | 3,000 puntos personales en 1–2 meses o por líneas de grupo |

El documento aclara que *"el descuento aplicable dependerá de cada línea de producto"* y describe reembolsos por diferencial y descuentos por red (1–5 %). Por eso la app carga estos niveles como **valores editables** con su fuente visible, permite "Otro descuento" y un descuento propio por producto. Los reembolsos y descuentos de red no se modelan (no afectan el costo de una pieza).

## 6. Requerimientos funcionales

Prioridad: **M** = MVP, **P** = posterior.

### RF-PRD Productos
| ID | Requerimiento | Prio |
|---|---|---|
| PRD-01 | Alta manual: nombre, código opcional, marca, categoría, descripción, precio público, descuento, costo, precio de venta personalizado, foto, notas | M |
| PRD-02 | Variantes (talla, medida, color, baño) con existencias propias | M |
| PRD-03 | Foto desde galería o cámara | M |
| PRD-04 | Buscar por nombre, código, marca, categoría; filtrar por agotados y existencias bajas | M |
| PRD-05 | Editar y archivar (no borrar físicamente si tiene historial) | M |
| PRD-06 | Mostrar precio público, costo, precio de venta y ganancia esperada | M |
| PRD-07 | Crear producto desde un artículo de catálogo importado | M |

### RF-INV Inventario
| ID | Requerimiento | Prio |
|---|---|---|
| INV-01 | Inventario inicial sin reconstruir compras pasadas | M |
| INV-02 | Entradas (compras, pedidos recibidos), salidas (ventas) y ajustes con motivo | M |
| INV-03 | Historial de movimientos por producto | M |
| INV-04 | Agotados y alertas de existencia baja (mínimo configurable) | M |
| INV-05 | Valor del inventario al costo y a precio de venta | M |
| INV-06 | Descuento automático al confirmar venta y reposición al cancelar/devolver | M |
| INV-07 | Conteo físico guiado (comparar lo contado con lo esperado) | P |

### RF-CAT Catálogos digitales
| ID | Requerimiento | Prio |
|---|---|---|
| CAT-01 | Importar PDF desde el teléfono (archivo, WhatsApp, descargas) | M ✅ |
| CAT-02 | Extraer código, precio, medida/tipo, línea, foto, página, edición, marca | M ✅ |
| CAT-03 | Revisión de lo extraído: confirmar, corregir, ajustar recorte de foto, descartar | M ✅ |
| CAT-04 | Lista de catálogos importados y sus ediciones | M ✅ |
| CAT-05 | Buscar por código, nombre o categoría; ver por página | M ✅ |
| CAT-06 | Seleccionar varios productos con cantidades → inventario o pedido | M (parcial: de uno en uno al inventario; la selección múltiple llega con Pedidos, Fase 5) |
| CAT-07 | Evitar duplicados al reimportar; detectar productos repetidos de ediciones anteriores y cambios de precio | M ✅ |
| CAT-08 | Ver la página original del PDF de un producto | M ✅ |
| CAT-09 | Formatos de otras marcas mediante perfiles de extracción | P |

### RF-PED Pedidos *(audio + requerimiento escrito)*
| ID | Requerimiento | Prio |
|---|---|---|
| PED-01 | Lista de "por pedir" alimentada desde catálogo, inventario o ventas | M |
| PED-02 | Cantidades, cliente para quien se pide (opcional) | M |
| PED-03 | Copiar o compartir códigos por WhatsApp en formato listo | M |
| PED-04 | Marcar artículos como disponibles, no disponibles o sustituidos | M |
| PED-05 | Importe estimado (precio público) y costo real (descuentos) | M |
| PED-06 | Recepción total o parcial con entrada automática al inventario | M |
| PED-07 | Historial de pedidos | M |
| PED-08 | Al recibir un producto apartado para una clienta, avisar para entregarlo/venderlo | P |

### RF-CLI Clientas
| ID | Requerimiento | Prio |
|---|---|---|
| CLI-01 | Nombre, número de clienta, teléfono, fecha de alta, notas | M |
| CLI-02 | Importar desde contactos del teléfono | P |
| CLI-03 | Perfil: compras, productos, fechas, importes, abonos, saldo, ventas liquidadas y pendientes | M |
| CLI-04 | Registrar **saldo anterior** de la libreta (deuda previa) con o sin detalle de piezas | M |
| CLI-05 | Lista de clientas con adeudo ordenada por monto o antigüedad | M |

### RF-VEN Ventas
| ID | Requerimiento | Prio |
|---|---|---|
| VEN-01 | Venta de uno o varios productos a una clienta | M |
| VEN-02 | Cantidad, precio de venta (editable), descuento por línea o venta, fecha, observaciones | M |
| VEN-03 | Contado (liquidada) o crédito con pago inicial opcional | M |
| VEN-04 | Guardar copia histórica de precio, costo, nombre y código en cada línea | M |
| VEN-05 | Cancelación y devolución con efecto en inventario y saldo | M |
| VEN-06 | Venta rápida sin clienta registrada (solo contado) | M |

### RF-ABO Abonos y cuentas por cobrar
| ID | Requerimiento | Prio |
|---|---|---|
| ABO-01 | Abono a un producto específico de una venta | M |
| ABO-02 | Abono general a una venta, distribuido entre sus líneas | M |
| ABO-03 | Abono global de la clienta repartido entre sus ventas pendientes | M |
| ABO-04 | Saldo por línea, por venta y por clienta; estado pendiente / parcial / liquidada | M |
| ABO-05 | Historial completo de pagos con fecha, monto, forma de pago | M |
| ABO-06 | Anular abonos con motivo (sin borrar) | M |
| ABO-07 | Prevenir pagos duplicados y sobrepagos | M |

### RF-GAN Descuentos y ganancias
| ID | Requerimiento | Prio |
|---|---|---|
| GAN-01 | Reglas de descuento configurables por marca y nivel (✅ F1), por producto (✅ F1), por periodo (P) | M |
| GAN-02 | Costo real editable al recibir mercancía (prevalece sobre la regla) | M |
| GAN-03 | Ganancia por producto, por venta y acumulada | M |
| GAN-04 | Valor del inventario al costo y valor potencial de venta | M |

### RF-REP Reportes
Ver sección 12.8. Prioridad M: tablero de inicio, ventas por periodo, cobrado, por cobrar, ganancia, clientas con adeudo, agotados, valor de inventario. El resto P.

### RF-RES Respaldo
| ID | Requerimiento | Prio |
|---|---|---|
| RES-01 | Respaldo manual a archivo cifrado (datos + fotos) | M ✅ |
| RES-02 | Restauración en el mismo u otro teléfono | M ✅ |
| RES-03 | Respaldo automático periódico local y recordatorio de copia externa | M ✅ |
| RES-04 | Respaldo automático a Google Drive del usuario | P |
| RES-05 | Revisión de consistencia (existencias, saldos, abonos) con reparación de existencias | M ✅ |

## 7. Requerimientos no funcionales

| ID | Requerimiento |
|---|---|
| RNF-01 | **Offline primero:** todas las funciones (incluida la importación de PDF) operan sin internet. |
| RNF-02 | **Integridad:** ventas, inventario y abonos se guardan en una sola transacción; nunca queda una venta sin descontar inventario ni un abono sin aplicar. |
| RNF-03 | **Dinero exacto:** montos en centavos enteros, nunca decimales flotantes. |
| RNF-04 | **Historial inmutable:** ventas y pagos no se borran; se anulan con registro de motivo. |
| RNF-05 | **Rendimiento:** búsqueda < 200 ms con 5,000 productos; pantallas a 60 fps en teléfonos de gama baja; importar un catálogo de 30 páginas en < 2 min en segundo plano. |
| RNF-06 | **Compatibilidad:** Android 8.0 (API 26) o superior; teléfonos de 5" a tabletas; modo claro y oscuro. |
| RNF-07 | **Accesibilidad:** textos escalables, contraste AA, áreas táctiles ≥ 48 dp, TalkBack, lenguaje sin tecnicismos. |
| RNF-08 | **Privacidad:** datos solo en el teléfono salvo que la vendedora los exporte; sin analítica de terceros con datos personales. |
| RNF-09 | **Mantenibilidad:** reglas de negocio en código Kotlin puro y probado; cobertura ≥ 80 % en dominio. |
| RNF-10 | **Evolución:** migraciones de base de datos probadas; actualizar la app nunca borra datos. |
| RNF-11 | **Extensibilidad:** marcas, reglas de descuento y formatos de catálogo se agregan sin cambiar el núcleo. |
| RNF-12 | **Costo operativo:** $0 en servidores para la versión 1. |

## 8. Tecnologías seleccionadas y justificación

### 8.1 Evaluación de la propuesta inicial (Android Studio + Kotlin + SQLite)

La propuesta es **correcta y se mantiene**, con dos precisiones:

- **SQLite sí, pero a través de Room**, no con SQL manual. Room valida consultas al compilar, maneja migraciones y expone datos reactivos (Flow). Room 3 además es compatible con Kotlin Multiplatform, lo que deja abierta la puerta a iOS ([anuncio de Room 3.0](https://android-developers.googleblog.com/2026/03/room-30-modernizing-room.html)).
- **Interfaz con Jetpack Compose**, no con XML: menos código, más rápido de iterar y es el estándar actual de Android.

Alternativas evaluadas:

| Opción | A favor | En contra | Decisión |
|---|---|---|---|
| **Kotlin nativo + Compose** | Mejor rendimiento en gama baja, acceso directo a cámara, PDF y archivos, ecosistema oficial, propuesta del usuario | Solo Android (mitigable con KMP) | ✅ **Elegida** |
| Flutter | Android + iOS con un código | Dart, manejo de PDF y recorte de imágenes depende de plugins de terceros, menos control en gama baja | Descartada |
| React Native / web (PWA) | Multiplataforma | Procesar PDF de 28 MB y SQLite fiable offline es más frágil; peor experiencia de cámara y archivos | Descartada |
| Kotlin Multiplatform completo desde el día 1 | iOS listo | Complejidad innecesaria hoy | **Preparada, no activada**: dominio en Kotlin puro |

Las vendedoras objetivo usan mayoritariamente Android en México, por lo que empezar en Android cubre al público principal.

### 8.2 Pila tecnológica

| Área | Tecnología | Justificación |
|---|---|---|
| Lenguaje | **Kotlin** (última estable) | Oficial para Android, seguro ante nulos, corrutinas, base para KMP |
| IDE / build | **Android Studio**, **Gradle (Kotlin DSL)** con *version catalog* (`libs.versions.toml`) | Versiones centralizadas, un solo lugar para actualizar dependencias |
| UI | **Jetpack Compose + Material 3** | Declarativa, temas, modo oscuro, accesibilidad incorporada |
| Navegación | **Navigation Compose** con rutas tipadas | Estándar, soporta *deep links* (p. ej. abrir una clienta desde una notificación) |
| Estado / asincronía | **Coroutines + Flow / StateFlow** | Reactivo: los saldos se actualizan solos al registrar un abono |
| Inyección de dependencias | **Hilt** | Estándar Android, menos código repetido, facilita pruebas |
| Base de datos | **Room (SQLite)** | Transacciones ACID, migraciones, consultas verificadas, FTS para búsqueda |
| Búsqueda | **SQLite FTS4** vía Room | Búsqueda instantánea por código, nombre, marca, categoría, sin acentos |
| Preferencias | **DataStore** | Configuración (tema, mínimos de stock, estrategia de abonos) |
| Trabajo en segundo plano | **WorkManager** | Importación de PDF, respaldos automáticos, recordatorios; sobrevive a cierres de la app |
| PDF: render | **`android.graphics.pdf.PdfRenderer`** (sistema) | Sin dependencias, convierte páginas a imagen para recortar fotos |
| PDF: texto con coordenadas | **PdfBox-Android** (puerto de Apache PDFBox) | Texto con posición en todas las versiones de Android. En Android 15+ se evaluará la API nativa de texto de `PdfRenderer` ([PdfPageTextContent](https://developer.android.com/reference/android/graphics/pdf/content/PdfPageTextContent)) para reducir tamaño |
| Imágenes | **Coil** (carga y caché) + compresión **JPEG** a 1280 px | Ligero, integrado con Compose |
| Cámara / galería | **Photo Picker** del sistema + `TakePicture` (ActivityResult) | No requiere permisos de almacenamiento ni cámara propia; menos código. CameraX solo si se agrega escaneo de códigos |
| Gráficas | **Vico** | Gráficas nativas para Compose |
| Serialización | **kotlinx.serialization** | Formato de respaldo (JSON versionado) |
| Seguridad | **Android Keystore**, **BiometricPrompt** | Cifrado de respaldos y bloqueo opcional de la app |
| Calidad | **ktlint/Detekt**, **GitHub Actions** | Estilo uniforme y compilación/pruebas automáticas en cada cambio |

#### Versiones fijadas (Fase 1, diciembre 2026)

Todas viven en [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

| Componente | Versión | Nota |
|---|---|---|
| Gradle | 9.9.4 | Wrapper incluido |
| Android Gradle Plugin | 9.5.3 | Kotlin integrado en AGP 9 (no se aplica `kotlin-android`) |
| Kotlin | 2.4.21 | **Fijado:** Hilt 2.61 aún no lee metadatos de Kotlin 2.5 (ADR-013) |
| KSP | 2.3.16 | |
| compileSdk / targetSdk / minSdk | 37.2 / 37 / 26 | Compose 1.13 exige compilar con 37.1+ (ADR-014) |
| Compose BOM | 2026.12.00 | Compose 1.13.1, Material 3 1.5.0 |
| Navigation Compose | 2.10.2 | Rutas tipadas con kotlinx.serialization |
| Room | 2.8.5 | Esquemas exportados a `core/data/schemas/` |
| Hilt | 2.61 (+ hilt-lifecycle-viewmodel-compose 1.4.0) | |
| DataStore | 1.3.0 | |
| Coroutines / Serialization | 1.11.0 / 1.13.0 | |
| Coil | 3.7.0 (`coil-compose`) | Fase 1: fotos de productos |
| ExifInterface | 1.4.2 | Fase 1: corregir la rotación de fotos de cámara |
| Pruebas | JUnit 6.1.3 (dominio), JUnit 4 + Robolectric 4.18.1 (Android), Truth 1.4.5, Hilt testing 2.61 | Hilt testing desde Fase 1 (UI de punta a punta con base de datos en memoria) |

| pdfbox-android | 2.0.27.0 | Fase 4: texto con coordenadas del PDF (ADR-035). En pruebas de computadora se usa Apache PDFBox 2.0.37, misma API (por eso lint avisa de PDFBox 3: es intencional) |

Se agregarán cuando su fase lo requiera (no antes, para no cargar dependencias sin uso): Vico, BiometricPrompt.

## 9. Arquitectura

### 9.1 Estilo

**Clean Architecture ligera + MVVM con flujo de datos unidireccional (UDF)**, organizada por capas y por funcionalidad.

```mermaid
flowchart TB
  subgraph UI["Capa de presentación (Compose)"]
    S[Pantallas] --> VM[ViewModels<br/>estado inmutable]
  end
  subgraph DOM["Dominio (Kotlin puro, sin Android)"]
    UC[Casos de uso<br/>RegistrarVenta, AplicarAbono...]
    M[Modelos y reglas<br/>Money, Saldo, PricingRule]
    RI[Interfaces de repositorio]
  end
  subgraph DATA["Datos"]
    R[Repositorios] --> DB[(Room / SQLite)]
    R --> FS[Archivos: fotos, PDF]
    R --> DS[DataStore]
  end
  subgraph IMP["Motor de importación de catálogos"]
    REG[Registro de parsers] --> P1[NiceLabelParser v1]
    REG --> P2[Futuras marcas...]
  end
  VM --> UC --> RI
  R -. implementa .-> RI
  UC --> IMP
```

**Por qué:**

- Las reglas críticas (saldos, distribución de abonos, ganancias, inventario) viven en el **dominio en Kotlin puro**: se prueban rápido sin emulador y pueden reutilizarse en iOS o en un servidor.
- La UI solo muestra estado; no calcula dinero.
- Cambiar la base de datos, agregar sincronización o un nuevo formato de catálogo no toca la UI ni las reglas.
- Se evita la sobreingeniería: no hay microservicios, ni servidor, ni decenas de módulos al inicio.

### 9.2 Patrones de diseño

| Patrón | Dónde | Para qué |
|---|---|---|
| Repository | Capa de datos | Aislar Room del resto |
| Use Case / Interactor | Dominio | Una operación de negocio = una clase probada (`RegistrarVenta`, `AplicarAbono`, `RecibirPedido`) |
| Unit of Work (transacción) | Casos de uso que tocan varias tablas | Venta + inventario + abono inicial: todo o nada |
| Strategy | Distribución de abonos; reglas de precio por marca | Cambiar la forma de calcular sin `if` por marca |
| Plugin / Registry | Parsers de catálogos | Agregar marcas registrando un nuevo parser |
| Pipeline | Importación de PDF | Pasos independientes y reemplazables |
| Ledger (libro mayor, *append-only*) | Inventario y pagos | Historial auditable; los saldos se pueden recalcular |
| Snapshot | Líneas de venta y pedido | Conservar precio y datos históricos aunque cambie el producto |
| State machine | Estados de venta y de pedido | Transiciones válidas explícitas |
| Value Object | `Money`, `Quantity`, `CatalogCode` | Evitar errores de unidades y redondeo |

## 10. Modelo de datos

### 10.1 Principios

- **IDs UUID** generados en el teléfono (listos para sincronizar sin choques).
- Cada tabla tiene `created_at`, `updated_at` y, si aplica, `archived_at` (borrado lógico).
- **Dinero en centavos (`Long`)**. Ejemplo: $849.00 = `84900`.
- **Ledgers inmutables:** `inventory_movement`, `payment` y `payment_allocation` nunca se editan; se corrigen con movimientos inversos o anulaciones.
- Totales en caché (existencias, saldo) se actualizan **en la misma transacción** y pueden recalcularse desde el ledger con una herramienta de verificación.

### 10.2 Diagrama entidad-relación

```mermaid
erDiagram
  BRAND ||--o{ CATALOG_EDITION : publica
  BRAND ||--o{ PRICING_RULE : define
  BRAND ||--o{ PRODUCT : tiene
  CATALOG_EDITION ||--o{ CATALOG_PAGE : contiene
  CATALOG_PAGE ||--o{ CATALOG_ITEM : muestra
  CATALOG_ITEM }o--o| PRODUCT : "se vincula a"
  CATEGORY ||--o{ PRODUCT : clasifica
  PRODUCT ||--|{ PRODUCT_VARIANT : "tiene (mín. 1)"
  PRODUCT_VARIANT ||--o{ INVENTORY_MOVEMENT : registra
  CUSTOMER ||--o{ SALE : compra
  SALE ||--|{ SALE_LINE : incluye
  SALE_LINE }o--o| PRODUCT_VARIANT : "referencia"
  CUSTOMER ||--o{ PAYMENT : abona
  PAYMENT ||--|{ PAYMENT_ALLOCATION : "se reparte en"
  PAYMENT_ALLOCATION }o--|| SALE_LINE : "aplica a"
  SUPPLIER_ORDER ||--|{ ORDER_LINE : incluye
  ORDER_LINE }o--o| CATALOG_ITEM : "desde"
  ORDER_LINE }o--o| PRODUCT_VARIANT : "recibido como"
  ORDER_LINE }o--o| CUSTOMER : "para"
  AUDIT_LOG }o--|| CUSTOMER : "(cualquier entidad)"
```

### 10.3 Tablas principales

| Tabla | Campos clave | Notas |
|---|---|---|
| `brand` | id, name, code_pattern, default_rule_id | NICE es una fila, no código |
| `category` | id, name, parent_id | Árbol: Joyería › Collares… |
| `catalog` | id, brand_id, edition (`1026`), title, file_name, sha256 (único), page_count, page_width/height, parser_id, pdf_path, imported_at | ✅ v4. `sha256` evita reimportar el mismo PDF; el PDF se guarda en la app para ver páginas y recortar |
| `catalog_item` | id, catalog_id, brand_id, code (`1026032L`), name, page, tone_may_vary, material, attributes, options (`6\|7\|8`), public_price_cents, previous_price_cents, category (sugerida), notes (textos legales), label_* y crop_* (recuadros en puntos de la página), photo_path, photo_confidence, status (PENDING/ACCEPTED/DISCARDED), edited, search_text | ✅ v4. Lo inferido se marca como sugerido; `edited` protege las correcciones de la vendedora. Las notas legales se guardan por producto en vez de una tabla `catalog_page` |
| `product` | id, brand_id, category_id, name, brand_code (nullable), description, default_public_price, default_sale_price, photo_path, notes, archived_at | Producto propio de la vendedora |
| `product_variant` | id, product_id, label (`Talla 7`, `Única`), sku, cost_price, sale_price_override, stock_cached, min_stock | Existencias por variante; todo producto tiene al menos "Única" |
| `inventory_movement` | id, variant_id, type (INICIAL, ENTRADA_PEDIDO, ENTRADA_MANUAL, VENTA, DEVOLUCION, AJUSTE, CANCELACION), qty (+/-), unit_cost, ref_type, ref_id, reason, occurred_at | Ledger |
| `customer` | id, number (único, opcional), name, name_key, phone, notes, created_at, archived_at | ✅ v3 |
| `sale` | id, folio (consecutivo), customer_id (nulo en contado sin clienta), type (CASH, CREDIT, PREVIOUS_BALANCE), sold_at, notes, cancelled_at | ✅ v3. Total y saldo **se calculan**, no se guardan (ADR-024) |
| `sale_line` | id, sale_id, position, product_id, variant_id (nulo en saldo de libreta), name, code, variant_label, quantity, unit_list_cents, unit_price_cents, discount_cents, unit_cost_cents, total_cents, returned_at | ✅ v3. **Snapshot** histórico |
| `payment` | id (= clave de idempotencia), customer_id, amount_cents, method (CASH, TRANSFER, CARD, OTHER), paid_at, note, voided_at, void_reason | ✅ v3 |
| `payment_allocation` | id, payment_id, sale_id, sale_line_id, amount_cents, reversed_at | ✅ v3. Se revierte (no se borra) si la pieza se devuelve |
| `pricing_rule` | id, brand_id, name, type (PORCENTAJE, FACTOR, TABLA, MANUAL), params_json, scope (marca/categoría/nivel), valid_from, valid_to | Sin valores precargados para NICE |
| `supplier_order` | id, brand_id, edition_id, status, created_at, sent_at, received_at, estimated_total, real_cost_total, notes | |
| `order_line` | id, order_id, catalog_item_id, product_variant_id, customer_id, snapshot_code, qty_wanted, qty_ordered, qty_received, status, substitute_of_line_id, unit_public_price, unit_real_cost | |
| `audit_log` | id, entity, entity_id, action, before_json, after_json, at | Para correcciones seguras |

### 10.4 Cálculos derivados (no se guardan como verdad)

- `existencia(variante) = Σ inventory_movement.qty`
- `saldo(línea) = line_total − Σ allocations válidas`
- `saldo(venta) = Σ saldo(líneas)`
- `deuda(clienta) = Σ saldo(ventas no canceladas)`
- `ganancia(línea) = (unit_sale_price − descuento − unit_cost) × qty`

## 11. Estructura del proyecto

Pocos módulos al inicio, separados donde la frontera aporta valor real. Estado actual (✅ existe, ⏳ llega en su fase):

```
ventaclara/
├── README.md                         ← este documento
├── .github/workflows/android.yml     ✅ CI: pruebas, lint y APK en cada cambio
├── gradle/libs.versions.toml         ✅ versiones de dependencias
├── docs/
│   ├── screenshots/                  ✅ capturas de la app
│   ├── paleta.png                    ✅ paleta de colores con todos los tonos
│   ├── COMO_EJECUTAR.md              ✅ guía paso a paso para Android Studio
│   └── productos-extraidos-prototipo.csv ✅ 146 productos extraídos en la Etapa 0
├── tools/catalog-prototype/          ✅ prototipo Python del extractor (referencia)
├── app/                              ✅ Android: UI, navegación, DI
│   └── src/main/kotlin/com/ventaclara/app/
│       ├── MainActivity.kt, VentaClaraApplication.kt
│       ├── navigation/               ✅ rutas tipadas y barra/riel adaptable
│       └── feature/
│           ├── home/                 ✅ tablero con bloques de color
│           ├── inventory/            ✅ lista, ficha, editor de producto, movimientos
│           ├── more/  settings/      ✅ menú "Más", Ajustes (apariencia, mi descuento NICE)
│           ├── common/               ✅ formato, foto de producto, campos, "Próximamente"
│           ├── customers/            ✅ lista, cuenta de la clienta, alta/edición
│           ├── sales/                ✅ ventas, nueva venta, detalle, hoja de abono
│           ├── backup/               ✅ crear/restaurar respaldo, copias automáticas, revisar datos
│           ├── catalog/              ✅ importar PDF, revisión, ficha, ajuste de foto, búsqueda
│           └── orders/ reports/      ⏳
├── core/
│   ├── domain/                       ✅ Kotlin puro: Money, precios/descuentos, productos, inventario, interfaces de repositorio
│   ├── data/                         ✅ Room v4 (inventario, clientas, ventas, abonos, catálogos importados), fotos, repositorios, Hilt
│   │   ├── backup/                   ✅ BackupManager, cifrado (BackupCrypto), exportación genérica de tablas (DatabaseSnapshot)
│   │   ├── catalog/                  ✅ lector de PDF de Android, CatalogImporter, CatalogRepositoryImpl
│   │   └── schemas/                  ✅ esquemas de la base por versión
│   └── designsystem/                 ✅ paleta, tipografía, formas, componentes
└── catalog-import/                   ✅ motor de importación (Kotlin puro): renglones, etiquetas NICE, atributos, fotos
    ├── src/test/                     ✅ pruebas sintéticas + golden con los PDF reales
    └── testdata/                     catálogos reales para las pruebas golden (no se suben a Git)
```

Las funcionalidades empiezan como paquetes dentro de `app`; se separan en módulos propios solo cuando el tiempo de compilación o el tamaño lo justifique.

## 12. Módulos y funcionalidades

### 12.1 Inicio (tablero)
Tarjetas grandes: **Por cobrar**, **Vendido este mes**, **Ganancia del mes**, **Agotados / por agotarse**, **Pedido en curso**. Botones rápidos: *Nueva venta*, *Registrar abono*, *Buscar*.

### 12.2 Catálogos ✅ (Fase 4)
*Más › Catálogos*: importar PDF, buscar en todos los catálogos por código o nombre, lista de ediciones (productos, páginas, pendientes de revisión) → cuadrícula de revisión con filtros (por revisar, aceptados, todos, descartados) y "Aceptar N listos" → ficha del producto (foto, página, opciones, aviso de cambio de precio; nombre, categoría, precio y detalles editables) → *Ajustar foto* sobre la página original y *Agregar a mi inventario* (abre el alta de producto ya llenada). *Agregar a pedido* y la selección múltiple llegan con Pedidos (Fase 5).

### 12.3 Productos e inventario ✅ (Fase 1)
- **Inventario:** bloques de resumen (valor al costo, por agotarse, agotados), búsqueda por nombre o código sin importar acentos, filtros *Todos / Por agotarse / Agotados*, tarjetas con foto, precio y estado.
- **Ficha:** foto grande, bloques de precio, costo y ganancia por pieza, existencias por variante (talla/color), historial de movimientos, botones **Entrada** y **Ajustar** (hoja inferior con −/+ y motivo), archivar.
- **Editor:** foto de galería o cámara (se reduce a 1280 px y se corrige la rotación), nombre, código, marca, categoría (con alta rápida), precio público, costo sugerido según tu nivel NICE (editable), variantes opcionales, cantidad inicial y mínimo para aviso.
- **Inventario inicial:** la cantidad capturada al crear se registra como movimiento *Inventario inicial*; después solo cambia con movimientos (nunca se edita el número directo).

### 12.4 Pedidos
Una lista activa "Por pedir" siempre disponible. Ver flujo en sección 13.4.

### 12.5 Clientas ✅ (Fase 2)
- **Lista:** bloque ciruela "Por cobrar" con el total y cuántas clientas deben; buscador sin acentos por nombre, número o teléfono; filtro *Con adeudo* (ordenado de mayor a menor deuda); cada clienta con su etiqueta "Debe $X" o "Pagado".
- **Alta/edición:** nombre, teléfono, número de clienta opcional (único) y **saldo anterior** de la libreta, que se registra como una venta "Saldo de libreta" sin mover inventario ni contar como venta del mes.
- **Cuenta de la clienta:** bloque grande "Debe" (ciruela) o "Al corriente" (verde azulado), botones *Nueva venta* y *Registrar abono* (a toda la deuda), compras y abonos con su historial. *Enviar estado de cuenta* llega en la Fase 6.

### 12.6 Ventas ✅ (Fase 2)
- **Lista:** bloques del mes (por cobrar, vendido con lo cobrado, ganancia) y filtro *Pendientes de pago*.
- **Nueva venta** en una sola pantalla: clienta (o sin clienta, solo contado) → piezas desde un buscador de productos con existencias (elige talla/color si hay varias) con cantidad, precio editable y descuento → *Contado* o *Crédito* con abono inicial opcional y forma de pago → resumen dorado con total, ganancia estimada y "Quedará debiendo".
- **Detalle de venta:** bloques de total, saldo y ganancia; cada pieza con su saldo y botones *Abonar a esta pieza* y *Devolver*; *Cancelar venta* en el menú. Devolver o cancelar pregunta si la pieza regresa al inventario.

### 12.7 Abonos ✅ (Fase 2)
Desde la cuenta de la clienta (toda la deuda), desde la venta o desde una pieza: cantidad (con botón *Todo*), forma de pago, nota y **vista previa del reparto** antes de confirmar. Un abono equivocado se **anula** con motivo y queda tachado. Ver sección 16.

### 12.8 Reportes (evaluados por utilidad real)

| Reporte | Utilidad | Prio |
|---|---|---|
| Dinero por cobrar total y por clienta (con antigüedad: < 15 días, 15-30, > 30) | Crítica: es su "dinero en la calle" | M |
| Cobrado en el periodo (lo que realmente entró) | Crítica: diferente de lo vendido | M |
| Vendido por día/semana/mes/año | Alta | M |
| Ganancia del periodo (sobre ventas y sobre lo cobrado) | Alta | M |
| Valor del inventario al costo y a precio de venta | Alta | M |
| Agotados y por agotarse | Alta | M |
| Más vendidos (por código y por categoría) | Media: guía qué pedir | P |
| Historial de pedidos y movimientos, entradas/salidas | Media | P |
| Clientas inactivas / mejores clientas | Media | P |
| Producto "dormido" (sin venta en 60 días) | Media: dinero inmovilizado | P |
| Exportar a PDF / Excel | Media | P |

## 13. Reglas de negocio

### 13.1 Productos
1. El código de catálogo es opcional y único **por marca** cuando existe (el mismo código en dos ediciones es el mismo producto).
2. Todo producto tiene al menos una variante; si no tiene tallas, la variante se llama "Única".
3. Un producto con movimientos o ventas no se borra: se archiva.

### 13.2 Inventario
1. Las existencias no pueden quedar negativas, salvo que la vendedora confirme explícitamente "vender sin existencia" (configurable) para no frenar una venta.
2. Todo cambio de existencias genera un movimiento con tipo, motivo y referencia.
3. El inventario inicial se registra como movimiento `INICIAL` con costo opcional; no exige historial de compras.
4. Valor al costo = Σ existencia × costo de la variante (costo promedio ponderado al recibir mercancía con costo distinto).

### 13.3 Ventas
1. Venta de contado: el pago se registra en la misma transacción y la venta nace liquidada.
2. Venta a crédito: requiere clienta; el abono inicial es opcional.
3. Cada línea guarda copia del nombre, código, precio público, precio de venta, descuento y costo vigentes.
4. Confirmar una venta descuenta inventario; cancelarla lo repone y anula sus abonos (con opción de convertirlos en saldo a favor).
5. Devolución parcial: repone la pieza, reduce el total de la venta; si ya estaba pagada, genera saldo a favor de la clienta.
6. **Saldo anterior:** venta tipo `SALDO_ANTERIOR` con una línea "Adeudo de libreta" (o piezas detalladas), sin afectar inventario ni ganancias del periodo actual.

### 13.4 Pedidos

```mermaid
stateDiagram-v2
  [*] --> PorPedir: agregar desde catálogo/inventario/venta
  PorPedir --> Pedido: enviar pedido (WhatsApp/copiar)
  Pedido --> Disponible: confirmado por la marca/líder
  Pedido --> NoDisponible
  NoDisponible --> Sustituido: elegir otro código
  NoDisponible --> PorPedir: volver a pedir después
  Disponible --> Recibido: recepción (entrada a inventario)
  Recibido --> [*]
```

1. Se distinguen tres cantidades por línea: **deseada**, **pedida**, **recibida**.
2. Recibir mercancía pide confirmar el **costo real** por pieza (prellenado con la regla de descuento) y crea la entrada a inventario.
3. Si el artículo no existe como producto, se crea automáticamente desde el artículo de catálogo.
4. Formato de WhatsApp propuesto (configurable):
   ```
   Pedido NICE – CAT 1026 – 18/12/2026
   1026031 x1
   1026032L x2
   926256 x1 (talla 7)
   Total público estimado: $2,236
   ```

### 13.5 Dinero
1. Todos los montos en centavos enteros; redondeo al centavo con reglas explícitas (sección 16).
2. Un abono no puede exceder la deuda del destino elegido salvo que se registre como saldo a favor.
3. Un pago tiene clave de idempotencia; un doble toque no crea dos pagos.

## 14. Extractor de catálogos PDF

### 14.1 Decisión principal

**Extracción por capa de texto con coordenadas + recorte de fotos asistido, ejecutada en el teléfono.** El análisis mostró que ambos catálogos traen el texto real (código, medida, precio) con su posición exacta, por lo que no se necesita OCR ni inteligencia artificial en la nube para los datos. Esto da precisión cercana al 100 % en datos, funciona sin internet y no tiene costo.

La foto es la parte difícil porque las imágenes del PDF no están separadas por producto (mosaicos en 1026, página completa en MEN). Por eso: la página se **renderiza como imagen** y se **recorta** la región de cada producto.

### 14.2 Pipeline

```mermaid
flowchart LR
  A[PDF] --> B[Huella SHA-256<br/>¿ya importado?]
  B --> C[Detectar marca/edición<br/>registro de parsers]
  C --> D[Texto con coordenadas<br/>por página]
  D --> E[Detectar etiquetas<br/>código + medida + precio]
  E --> F[Clasificar atributos<br/>e inferir categoría]
  D --> G[Renderizar página<br/>150-200 dpi]
  G --> H[Segmentar piezas<br/>sobre fondo claro]
  E --> I[Asociar foto ↔ etiqueta]
  H --> I
  F --> J[Borrador de importación<br/>con nivel de confianza]
  I --> J
  J --> K[Revisión de la vendedora]
  K --> L[Fusionar con catálogo<br/>sin duplicados]
```

### 14.3 Detalle de cada paso

1. **Huella del archivo:** SHA-256; si ya existe, se ofrece abrir la edición existente.
2. **Detección de formato:** cada parser expone `canParse(documento): Confianza`. `NiceLabelParser` busca códigos `^\*?\d{6,7}L?$`, precios `^\$[\d,]+$` y textos legales de NICE. La edición se toma del nombre (`CAT_NICE_1026`), del texto "CAT 1026" o del prefijo de códigos.
3. **Etiquetas:** se agrupan palabras por líneas y columnas: una etiqueta empieza en un código y toma las líneas centradas debajo de él hasta el precio. (El prototipo con un umbral simple falló en 4 de 146; el agrupamiento por líneas lo corrige.)
4. **Atributos:** clasificación por reglas del perfil de marca, sin inventar:
   - `\d+ cm` (+ `ext.`) → *medida/largo*
   - `6 al 10`, `9 al 12`, `6/7, 8/9` → *tallas* (se pueden convertir en variantes)
   - `Poste`, `Patente`, `Ear Cuff` → *tipo de cierre / tipo de arete*
   - `Ajustable`, `Medida Única`, `Set de 5` → atributos literales
   - `DIAMONICE MR` → *línea/material*
   - `*` → "el tono puede variar"
5. **Categoría inferida** (marcada como *sugerida*, la vendedora la confirma): tallas de anillo → Anillo; Poste/Patente/Ear Cuff → Aretes; 34-80 cm → Collar/Cadena; 14-23 cm → Pulsera; página con "Protección UV400" → Lentes. Cuando no hay certeza, queda "Sin categoría".
6. **Foto:** renderizar la página; detectar regiones de producto (píxeles que difieren del fondo claro, componentes conectados, descartando zonas fotográficas grandes de ambiente); asignar cada región a la etiqueta más cercana; generar el recorte con margen. Si la confianza es baja, se propone un recuadro alrededor de la etiqueta y la vendedora lo ajusta con los dedos.
7. **Revisión:** pantalla tipo "tarjetas": verde (completo), ámbar (revisar foto/categoría), rojo (falta precio o código). Acciones: aceptar todo lo verde, corregir, descartar.
8. **Fusión sin duplicados:** clave = `marca + código`. Si el código ya existía (p. ej. `926256` en la edición 0926), se crea la aparición en la nueva edición y se muestra si **cambió el precio**. Las correcciones manuales previas de la vendedora (nombre, categoría, foto) **no se sobrescriben**.

### 14.4 Extensibilidad para otras marcas

```kotlin
interface CatalogParser {
    val id: String                       // "nice.labels.v1"
    fun canParse(doc: PdfDocumentModel): Float   // 0..1
    fun parse(doc: PdfDocumentModel): ImportDraft
}
```

- Cada marca aporta un **perfil** (expresiones regulares, palabras clave, reglas de categoría) y, si hace falta, su propio parser.
- El motor (`catalog-import`) es Kotlin puro: recibe un modelo abstracto (páginas, palabras con coordenadas, imágenes renderizadas) y no sabe de Android.
- Formatos futuros previstos: PDF sin texto (OCR en el teléfono con ML Kit), hojas de Excel/CSV de precios, captura manual asistida.
- Se guardan PDF de ejemplo como **pruebas de regresión**: cada parser debe seguir extrayendo los mismos 91 y 55 productos.

### 14.5 Dónde corre

En el teléfono, sin internet. La importación corre en un alcance de la aplicación (no de la pantalla): la vendedora puede salir de *Catálogos* y el avance ("Recortando fotos: página 5 de 16") sigue al volver (ADR-036). Se procesa página por página: el PDF se abre con memoria temporal en disco y solo hay una página renderizada a la vez (2 px por punto ≈ 144 ppp). Las fotos se guardan como JPEG de máx. 900 px.

### 14.6 Implementación y resultados (Fase 4)

| Paso | Implementación |
|---|---|
| Lectura | `pdfbox-android` entrega cada carácter con posición y tamaño; `PdfRenderer` del sistema dibuja la página (ADR-035) |
| Renglones | `LineBuilder` une caracteres por cercanía, tolerando interletrado negativo y versalitas ("D" grande + "IAMONICE" chico) |
| Etiquetas | `NiceCatalogParser`: un renglón que es código abre la etiqueta; se baja por renglones centrados (±35 pt, huecos ≤ 4.5 pt) hasta el precio |
| Atributos | `AttributeRules`: tallas (`6 al 10` → 6, 7, 8, 9, 10; `6/7, 8/9`), varias medidas → opciones para variantes; categoría solo cuando la regla es clara ("Ajustable" o "Medida Única" quedan sin categoría) |
| Edición y título | Del nombre del archivo o del prefijo más común de los códigos: "NICE 1026 (octubre 2026)", "NICE 1126 MEN (noviembre 2026)" |
| Fotos | `PhotoLocator`: píxeles saturados o más oscuros que su entorno, sin texto ni bandera; regiones conectadas; descarta fotos de ambiente (enormes o grandes y sólidas); cada región va a la etiqueta más cercana y, si dos etiquetas quedan a distancia parecida, la foto se marca "Revisar" |
| Guardado | Huella SHA-256, una transacción, precio anterior del mismo código (otra edición) y correcciones previas de la vendedora conservadas |

**Resultados con los catálogos reales** (pruebas golden, `catalog-import/testdata/`):

| Catálogo | Productos | Con precio | Atributos como el análisis | Con foto | Foto segura |
|---|---|---|---|---|---|
| 1026 | 91 / 91 | 91 (el prototipo: 87) | ✅ | 143 de 146 en total | 97 de 146 (66 %) |
| 1126 MEN | 55 / 55 | 55 | ✅ | | |

Las fotos "seguras" suelen quedar bien; las dudosas y las 3 sin foto (piezas blancas o plateadas sobre fondo claro, collares cruzados) se corrigen en segundos con *Ajustar foto*. Esta es la parte que más mejorará con el uso real.

## 15. Precios, descuentos y ganancias

### 15.1 Conceptos

| Concepto | Origen |
|---|---|
| **Precio público** | Catálogo (o captura manual) |
| **Descuento de la vendedora** | Nivel del plan de carrera (sección 5.6), "otro descuento" propio, o descuento por producto |
| **Costo de adquisición** | Calculado por la regla **o** capturado real al recibir mercancía (prevalece el real) |
| **Precio de venta** | Por defecto el público; editable por producto y por venta |
| **Ganancia** | Precio de venta cobrado − descuento a la clienta − costo |

### 15.2 Reglas de precio flexibles (sin datos inventados)

Los catálogos no incluyen descuentos; la tabla viene del **plan de carrera NICE 2018** (sección 5.6), cargada como niveles editables con su fuente. Implementado en Fase 1 (prioridad de mayor a menor): **descuento propio del producto → "otro descuento" de la vendedora → nivel elegido**. Si no hay ninguno, el costo se captura a mano. El costo sugerido es `público × (1 − descuento)`; el costo real de cada entrada actualiza el **costo promedio ponderado** de la variante. Tipos previstos para otras marcas (patrón Strategy):

| Tipo | Ejemplo de uso |
|---|---|
| `PORCENTAJE` | costo = público × (1 − d%) |
| `FACTOR` | costo = público × factor |
| `TABLA` | % según monto del pedido, nivel de la vendedora o categoría |
| `MANUAL` | sin regla; costo capturado en cada recepción |

Cada regla tiene vigencia (desde/hasta) para que un cambio de condiciones no altere costos históricos.

### 15.3 Ganancia reconocida
- **Por venta:** al confirmarla (visión comercial).
- **Cobrada:** proporcional a lo pagado (visión de flujo de efectivo).

Los reportes muestran ambas, porque en ventas a crédito la ganancia "vendida" puede no haber entrado aún.

## 16. Abonos y cuentas por cobrar

### 16.1 Modelo
Cada **pago** se reparte en una o más **asignaciones** a **líneas de venta**. Así existe siempre el saldo por pieza, por venta y por clienta, y el abono individual y el general usan el mismo mecanismo.

Ejemplo del requerimiento:

| Línea | Total | Abono $200 al collar | Saldo |
|---|---|---|---|
| Collar | $600 | $200 | **$400** |
| Aretes | $400 | — | **$400** |
| **Venta** | $1,000 | $200 | **$800** |

### 16.2 Estrategia para abonos generales

Se evaluaron tres opciones; el motor soporta todas (Strategy) y la vendedora elige la predeterminada en Ajustes:

| Estrategia | Cómo reparte $300 entre Collar $400 y Aretes $400 | Ventaja | Desventaja |
|---|---|---|---|
| **Proporcional al saldo** *(predeterminada)* | $150 / $150 | Justa; si después se devuelve una pieza, el saldo de cada una es coherente | Ninguna pieza se liquida pronto |
| Primero la de menor saldo | Aretes $300 / Collar $0 | Liquida piezas completas pronto | Arbitraria si los saldos son iguales |
| En orden de la venta | Collar $300 / Aretes $0 | Simple de explicar | Depende del orden de captura |

**Recomendación:** proporcional por defecto, con **vista previa editable** antes de confirmar: la vendedora ve el reparto y puede mover montos o dirigir todo a una pieza. Redondeo: se reparte en centavos y el residuo va a la línea con mayor saldo, para que la suma sea exacta.

Para un **abono a la deuda total** de la clienta, primero se reparte entre ventas (por defecto la más antigua primero) y dentro de cada venta con la estrategia anterior.

### 16.3 Estados

```mermaid
stateDiagram-v2
  [*] --> Pendiente: venta a crédito sin pago
  Pendiente --> Parcial: abono < saldo
  Parcial --> Parcial: más abonos
  Parcial --> Liquidada: saldo = 0
  Pendiente --> Liquidada: pago total
  Liquidada --> Parcial: anulación de un abono
  Pendiente --> Cancelada
  Parcial --> Cancelada
```

### 16.4 Integridad
1. Abono y asignaciones se guardan en una sola transacción. Los saldos no se guardan: se calculan de líneas y asignaciones (ADR-024).
2. Clave de idempotencia por operación: el id del abono y de la venta se genera al abrir la pantalla, así un doble toque no crea dos registros (✅ probado). *Pendiente:* aviso de mismo monto en menos de 2 minutos.
3. No se permite asignar más que el saldo de una línea.
4. **Corrección segura:** un abono equivocado se **anula** (queda visible tachado con motivo y fecha) y se registra el correcto. Nunca se borra.
5. **Verificación de consistencia (implementado, Fase 3):** *Más › Respaldo › Revisar mis datos* cuenta existencias que no coinciden con sus movimientos, existencias negativas, piezas con más abonado que su precio y abonos repartidos de más. Las existencias se pueden reparar recalculándolas desde los movimientos; lo demás solo se informa (nunca se cambian montos de dinero automáticamente).
6. **Devoluciones y cancelaciones (implementado):** la pieza devuelta deja de cobrarse y sus asignaciones se **revierten** (`reversed_at`); el abono muestra "Devuelto a la clienta: $X". Así la deuda nunca queda negativa y el dinero devuelto queda registrado (ADR-025).
7. **Estrategia de reparto** elegible en *Ajustes › Abonos generales* (proporcional por defecto). Ninguna pieza recibe más que su saldo y la suma es exacta al centavo (prueba de propiedad con 3,000 casos aleatorios por estrategia).

## 17. Interfaz y experiencia de usuario

Principios para usuarias acostumbradas a la libreta:

- **Navegación inferior con 5 secciones:** Inicio · Inventario · Ventas · Clientas · Más (Catálogos, Pedidos, Reportes, Respaldo, Ajustes) (ADR-019).
- **Botón flotante "+"** contextual: nueva venta, abono, producto.
- **Lenguaje de la libreta:** "Debe", "Abonó", "Pagado", "Por pedir"; nada de "transacción" o "registro".
- **Saldos con color y texto** (no solo color): rojo "Debe $800", verde "Pagado".
- **Fotos grandes** en catálogo e inventario; búsqueda por código visible en todas las listas.
- **Formularios cortos** con teclado numérico para montos y valores sugeridos (precio público, saldo completo).
- **Confirmaciones claras** con resumen antes de guardar dinero; "Deshacer" de 5 s para acciones reversibles.
- **Accesibilidad:** tipografía escalable, contraste AA, botones ≥ 48 dp, descripciones para TalkBack.
- **Adaptable:** una columna en teléfono, lista + detalle en tableta.
- **Identidad visual:** paleta "Ciruela y oro" (abajo), personalizable con el color y logo de la vendedora (P).
- Se validarán prototipos con al menos una vendedora real antes de cerrar cada fase.

### 17.1 Paleta "Ciruela y oro"

| Rol | Claro | Oscuro | Uso |
|---|---|---|---|
| Primario (ciruela) | `#7B3F6E` | `#EDB1DB` | Botones principales, títulos destacados |
| Contenedor primario | `#FFD7F0` | `#622858` | Íconos de sección, fondos suaves |
| Secundario (oro viejo) | `#7A5A1E` | `#EBC17A` | Acentos, "Próximamente", indicador de navegación |
| Terciario (verde azulado) | `#1F6A5B` | `#8AD5C1` | Estado **Pagado** |
| Error (rojo) | `#BA1A1A` | `#FFB4AB` | Estado **Debe** |
| Superficie | `#FFF8F9` | `#171215` | Fondo |

- Todos los pares texto/fondo cumplen contraste **WCAG AA**.
- No se usan "colores dinámicos" del sistema: la identidad y el contraste revisado son iguales en todos los teléfonos (ADR-016).
- El estado de dinero siempre combina **color + ícono + texto** (`BalanceBadge`), nunca solo color.
- Modo claro, oscuro o "igual que el teléfono", elegible en Ajustes.

**Bloques de color (`Tone`).** Cada sección de información (ventas, ganancias, por cobrar, inventario…) vive en un cuadro con fondo de color de la paleta, ícono en círculo de acento y texto con contraste AA. El tono depende del significado, no de la pantalla, para que la vendedora aprenda los colores:

| Tono | Significado | Fondo claro | Texto | Acento | Fondo oscuro |
|---|---|---|---|---|---|
| Ciruela | Por cobrar | `#FFD7F0` | `#33002B` | `#7B3F6E` | `#622858` |
| Oro | Ventas, descuentos | `#FFDEA6` | `#271900` | `#7A5A1E` | `#5D4208` |
| Verde azulado | Ganancias | `#A6F2DD` | `#00201A` | `#1F6A5B` | `#005143` |
| Lavanda | Valor de inventario, costo | `#ECDCFF` | `#25005A` | `#6B4FA0` | `#4A3577` |
| Durazno | Por agotarse | `#FFDBCC` | `#351000` | `#9A4521` | `#7A2F0B` |
| Rosa | Agotados, pérdidas | `#FFDAD6` | `#410002` | `#BA1A1A` | `#93000A` |

Paleta completa en imagen: [docs/paleta.png](docs/paleta.png). El encabezado de Inicio usa un degradado ciruela → oro (`HeroCard`).

### 17.2 Tamaño de letra (responsivo)

- Todo texto usa `sp` y la escala tipográfica de Material 3: respeta el tamaño de letra del teléfono, de pequeño a ×2.
- Ninguna tarjeta tiene altura fija; los textos pueden ocupar varias líneas.
- Las cuadrículas calculan el ancho mínimo de columna multiplicado por la escala de letra (`Dp.scaledByFont()`): con letra normal se ven 2 columnas en teléfono y 4 en tableta; con letra muy grande, 1 columna, sin recortar texto.
- La navegación es barra inferior en teléfono y riel lateral en tableta/horizontal (`NavigationSuiteScaffold`).
- Única excepción: las etiquetas de la barra inferior crecen hasta ×1.3; con más, cinco etiquetas no caben y se cortarían (ADR-015).
- Pruebas automáticas navegan toda la app con letra ×2.

| Clientas | Cuenta de la clienta | Abono con vista previa |
|---|---|---|
| ![Clientas](docs/screenshots/customers.jpg) | ![Cuenta](docs/screenshots/customer_detail.jpg) | ![Abono](docs/screenshots/payment.jpg) |

| Ventas | Nueva venta | Detalle de venta |
|---|---|---|
| ![Ventas](docs/screenshots/sales.jpg) | ![Nueva venta](docs/screenshots/new_sale.jpg) | ![Detalle](docs/screenshots/sale_detail.jpg) |

| Inicio | Inicio, letra ×2 | Modo oscuro |
|---|---|---|
| ![Inicio](docs/screenshots/home.jpg) | ![Inicio letra grande](docs/screenshots/home_big.jpg) | ![Inicio oscuro](docs/screenshots/home_dark.jpg) |

| Inventario | Inventario, letra ×2 | Ficha del producto |
|---|---|---|
| ![Inventario](docs/screenshots/inventory.jpg) | ![Inventario letra grande](docs/screenshots/inventory_big.jpg) | ![Ficha](docs/screenshots/detail.jpg) |

| Nuevo producto | Mi descuento NICE |
|---|---|
| ![Editor](docs/screenshots/editor.jpg) | ![Ajustes](docs/screenshots/settings.jpg) |
- Se validarán prototipos con al menos una vendedora real antes de cerrar cada fase.

## 18. Seguridad, respaldo y confiabilidad

| Riesgo | Mecanismo |
|---|---|
| Robo o préstamo del teléfono | Bloqueo opcional con huella/PIN (BiometricPrompt); datos en almacenamiento privado de la app, cifrado por el sistema (FBE) |
| Pérdida o cambio de teléfono | ✅ Respaldo `.vcbackup` = ZIP con base de datos exportada (JSON versionado) + fotos, **cifrado AES-256-GCM con contraseña** de la vendedora; guardado donde elija (Drive, WhatsApp a sí misma, computadora) vía selector de archivos del sistema |
| Olvidar respaldar | ✅ Copia local automática diaria al abrir la app (últimas 7) + aviso en Inicio si no hay copia externa o tiene 7 días o más |
| Restaurar datos corruptos | ✅ Validación de formato, versión y suma de verificación antes de restaurar; copia previa automática de los datos actuales (últimas 3) |
| Datos inconsistentes | Transacciones, restricciones (FK, `CHECK qty > 0`, únicos), verificación de saldos y existencias |
| Duplicados | Únicos por marca+código, número de clienta, hash de PDF, idempotencia de pagos; detección de clientas con mismo teléfono |
| Errores de captura | Validación en dominio (no solo en UI), mensajes claros, anulaciones en vez de borrados, bitácora de auditoría |
| Fallos de la app | Operaciones atómicas; importación reanudable por página; registro de errores local (sin datos personales) |
| Actualizaciones | Migraciones de Room con pruebas automatizadas de cada versión de esquema; respaldo automático antes de migrar |
| Privacidad | Sin servidores ni analítica de terceros en v1; aviso de privacidad sencillo; exportar/borrar datos de una clienta a petición |

### 18.1 Respaldo implementado (Fase 3)

**Formato del archivo `.vcbackup`:**

| Parte | Contenido |
|---|---|
| Encabezado (33 bytes, sin cifrar) | `VCBK` · versión de formato (1) · iteraciones PBKDF2 · sal aleatoria (16 bytes) · IV aleatorio (12 bytes) |
| Cuerpo | ZIP cifrado con **AES-256-GCM**; la llave se deriva de la contraseña con **PBKDF2-HMAC-SHA256, 600,000 iteraciones** (recomendación OWASP). El encabezado va como dato autenticado: si alguien lo altera, el archivo se rechaza |
| `manifest.json` | app, formato, versión de la app, versión del esquema de base, fecha, conteos y **SHA-256 de `data.json`** |
| `data.json` | Cada tabla de negocio como lista de filas (`{"tabla": [{columna: valor}]}`) |
| `photos/` | Fotos de productos tal como están en el teléfono |

**Flujo de la vendedora:**
1. *Más › Respaldo › Crear respaldo*: escribe una contraseña (mínimo 8 caracteres, dos veces; se advierte que no se puede recuperar) y elige dónde guardar `VentaClara-AAAA-MM-DD.vcbackup` con el selector del sistema (Drive, Descargas, etc.).
2. *Restaurar un respaldo*: elige el archivo, escribe la contraseña, ve un resumen (fecha, productos, clientas, ventas, abonos, fotos) y confirma.
3. *Copias automáticas en este teléfono*: lista de copias diarias y previas a restaurar, cada una con su botón *Restaurar*.

**Restauración segura:** se valida todo antes de tocar nada (contraseña, formato, suma de verificación, versión de esquema). Luego se guarda una copia de los datos actuales, se preparan las fotos en una carpeta aparte, se reemplazan todas las tablas **en una sola transacción** (con revisión de llaves foráneas al final) y solo entonces se cambia la carpeta de fotos. Si algo falla, la base queda como estaba.

**Compatibilidad:** un respaldo de una versión anterior del esquema se restaura (las columnas nuevas toman su valor por defecto); uno de una versión más nueva se rechaza con el mensaje "Actualiza VentaClara".

**Probado:** ida y vuelta completa con fotos; contraseña equivocada, archivo alterado y archivo ajeno rechazados; que el archivo no contenga texto legible; copia diaria, restauración desde ella y límite de 7; revisión y reparación de existencias; que el respaldo incluya todas las tablas de la base (una prueba falla si se agrega una tabla nueva y se olvida incluirla).

**Decisión:** no se usa SQLCipher en v1. El cifrado del sistema protege los datos en reposo; SQLCipher añade peso y complejidad sin una amenaza concreta que lo justifique hoy. Se reconsiderará si se agregan cuentas multiusuario o dispositivos compartidos.

## 19. Funcionamiento sin conexión y crecimiento futuro

- **v1 es 100 % offline.** Internet solo se usa si la vendedora comparte por WhatsApp o guarda un respaldo en la nube.
- **Preparado para sincronizar:** UUID, marcas de tiempo, borrado lógico y ledgers *append-only* permiten sincronizar después con un backend (p. ej. Supabase/PostgreSQL o Firebase) sin rediseñar la base.
- **Otras plataformas:** el dominio y el motor de importación son Kotlin puro y Room es compatible con KMP; un cliente iOS con Compose Multiplatform es viable reutilizando esa lógica.
- **Otros perfiles:** el modelo admite agregar `business_id` y `user_id` para líderes con equipo de vendedoras.
- **Otras marcas:** marca, regla de precio y parser son datos/plugins, no código del núcleo.

## 20. Funcionalidades adicionales propuestas

Importancia/Utilidad: Alta, Media, Baja. Complejidad: Baja, Media, Alta.

| # | Funcionalidad | Utilidad | Complejidad | Fase |
|---|---|---|---|---|
| 1 | **Saldo anterior de la libreta** (migrar deudas existentes) | Alta | Baja | MVP |
| 2 | **Respaldo y restauración cifrados** | Alta | Media | MVP |
| 3 | **Compartir estado de cuenta por WhatsApp** (texto + imagen) | Alta | Baja | MVP+ (F6) |
| 4 | **Comprobante de venta / abono** (imagen o PDF para WhatsApp) | Alta | Media | F6 |
| 5 | **Recordatorios de cobro** (fecha de próximo abono por clienta) | Alta | Media | F6 |
| 6 | **Apartados**: producto reservado para una clienta con anticipo | Alta | Media | F6 |
| 7 | **Devoluciones y cancelaciones** | Alta | Media | MVP (básico) |
| 8 | **Compartir producto o selección del catálogo** con foto y precio a una clienta | Alta | Baja | F6 |
| 9 | **Pedido para clienta**: vincular pieza pedida con quien la encargó | Alta | Baja | F5 |
| 10 | Control de gastos (envíos, bolsas, inscripción) para ganancia neta | Media | Baja | F7 |
| 11 | Exportar reportes a PDF/Excel | Media | Media | F7 |
| 12 | Respaldo automático a Google Drive | Media | Media | F7 |
| 13 | Personalización (logo, color, nombre del negocio en comprobantes) | Media | Baja | F7 |
| 14 | Lectura de código QR/barras (etiquetas propias impresas) | Baja | Media | F8 |
| 15 | Metas de venta y premios del periodo | Media | Baja | F8 |
| 16 | Sincronización multi-dispositivo / cuenta en la nube | Media | Alta | F9 |
| 17 | Gestión de equipo (líder con vendedoras) | Media | Alta | F9 |
| 18 | OCR para catálogos sin texto | Media | Alta | Según marcas |

## 21. Estrategia de desarrollo

1. **Incremental por fases verticales:** cada fase entrega algo usable de punta a punta (pantalla + dominio + base de datos + pruebas).
2. **Dominio primero:** reglas de dinero e inventario con pruebas antes de la UI.
3. **Flujo de cada funcionalidad:** análisis → diseño → implementación → pruebas → corrección → documentación (README + ADR).
4. **Control de versiones en Git** con ramas por funcionalidad, *pull requests* revisados y CI (compilación, lint, pruebas) en GitHub Actions.
5. **Versionado semántico** de la app y del esquema de base de datos.
6. **Validación con usuaria real** al cerrar F2, F4 y F5.
7. **Definición de terminado:** pruebas verdes, sin advertencias de lint nuevas, migraciones probadas, README actualizado.

## 22. Estrategia de pruebas

| Nivel | Herramientas | Qué cubre |
|---|---|---|
| Unitarias de dominio | JUnit 5, Kotest/Truth | Money y redondeo, distribución de abonos, saldos, reglas de precio, máquina de estados de pedidos |
| Propiedades | Kotest property testing | "La suma de asignaciones = monto del abono" para miles de casos aleatorios |
| Base de datos | Room in-memory, MigrationTestHelper | DAOs, transacciones, restricciones, migraciones entre todas las versiones |
| Extractor | Pruebas *golden* con los PDF reales | ✅ 91 y 55 productos con código, precio y atributos exactos contra la lista revisada; ≥ 95 % con foto; hojas de revisión visual en `catalog-import/build/photo-review/`. Se omiten si los PDF no están en `testdata/` |
| ViewModels | Turbine, coroutines-test | Estados de pantalla |
| UI | Compose UI Test, Robolectric; capturas con Roborazzi | Flujos críticos: venta, abono, respaldo, producto del catálogo → inventario; recepción de pedido (Fase 5) |
| Respaldo | Robolectric (`BackupTest`) | ✅ Respaldar → modificar → restaurar = mismos datos y fotos; contraseña equivocada, archivo alterado, tablas completas |
| Manuales | Lista de verificación en teléfono de gama baja | Rendimiento, accesibilidad, TalkBack |

Meta de cobertura: ≥ 80 % en `core/domain` y `catalog-import`.

## 23. Plan de implementación por fases y MVP

```mermaid
gantt
  dateFormat X
  axisFormat %s
  section MVP
  F0 Base del proyecto        :f0, 0, 1
  F1 Productos e inventario   :f1, after f0, 2
  F2 Clientas, ventas, abonos :f2, after f1, 3
  F3 Respaldo y restauración  :f3, after f2, 1
  F4 Importador y catálogo    :f4, after f3, 3
  F5 Pedidos                  :f5, after f4, 2
  section Posterior
  F6 Comunicación y cobranza  :f6, after f5, 2
  F7 Reportes avanzados/extras:f7, after f6, 2
```

*(Duraciones relativas en semanas de trabajo, orientativas.)*

| Fase | Contenido | Entregable verificable |
|---|---|---|
| **F0** | Proyecto Android, módulos, version catalog, Hilt, Room vacío, tema y navegación, CI, `Money` | App que abre con navegación y pruebas en CI |
| **F1** | Marcas, categorías, productos, variantes, fotos, inventario inicial, movimientos, agotados, valor de inventario | Capturar inventario actual y consultarlo |
| **F2** | Clientas, ventas contado/crédito, abonos individuales y generales, anulaciones, saldo anterior, tablero básico | Reemplazar la libreta de cobranza |
| **F3** | Respaldo cifrado, restauración, respaldo automático local, verificación de consistencia | Cambiar de teléfono sin perder nada |
| **F4** | Importador NICE, revisión, catálogo digital, búsqueda, alta a inventario desde catálogo, gestión de ediciones | Importar los dos PDF y usar sus productos |
| **F5** | Pedidos: por pedir → pedido → recibido, WhatsApp, sustituciones, costo real, entrada a inventario | Ciclo completo de pedido |
| **F6** | Estado de cuenta y comprobantes por WhatsApp, recordatorios de cobro, apartados, compartir productos | |
| **F7** | Reportes avanzados, gastos, exportación, Drive, personalización | |

**MVP = F0 a F5 + tablero básico.** Justificación: el respaldo (F3) va antes del importador porque en cuanto la vendedora capture deudas reales no puede arriesgarse a perderlas; el importador va antes de pedidos porque los pedidos se arman desde el catálogo. F1 y F2 permiten usar la app desde el primer momento aun sin catálogos.

## 24. Requisitos de instalación y ejecución

**Requisitos**

- Android Studio (versión estable reciente compatible con AGP 9.5)
- JDK 17 o superior (Android Studio trae uno; la CI usa JDK 21)
- Android SDK Platform **37.2** (Android Studio lo ofrece al abrir el proyecto)
- Teléfono con Android 8.0+ o emulador
- Git

**Abrir y ejecutar en Android Studio** (guía detallada con capturas de menús y problemas comunes: [docs/COMO_EJECUTAR.md](docs/COMO_EJECUTAR.md))

1. *File › Open* y elegir la carpeta del proyecto (la que contiene `settings.gradle.kts`); aceptar *Trust Project*.
2. Esperar la sincronización de Gradle (la primera vez descarga dependencias, 5–15 min).
3. Si aparece *"Failed to find target android-37.2"*, pulsar **Install missing SDK package(s)** (o *Tools › SDK Manager* › Android 37.2).
4. Conectar el teléfono con depuración USB activada (o crear un emulador en *Device Manager*).
5. Elegir el dispositivo y pulsar **Run ▶** (configuración `app`).

Recomendación: no compilar dentro de una carpeta sincronizada por OneDrive (bloquea archivos generados); copiar el proyecto a, por ejemplo, `C:\Proyectos\Inventario`.

**Línea de comandos**

```bash
./gradlew assembleDebug        # APK en app/build/outputs/apk/debug/
./gradlew test                 # pruebas unitarias (dominio, Room, UI con Robolectric)
./gradlew :app:lintDebug       # análisis estático
./gradlew installDebug         # instalar en el teléfono conectado
```

En Windows usar `gradlew.bat` en lugar de `./gradlew`.

**Prototipo del extractor** (referencia, no forma parte de la app):

```bash
pip install pdfplumber numpy pillow
python tools/catalog-prototype/extract.py CATALOGO.pdf carpeta_salida 3,4,5
```

## 25. Estado actual del desarrollo

| Elemento | Estado |
|---|---|
| Análisis de catálogos | ✅ Terminado |
| Análisis de audios | ✅ No necesario (confirmado por el usuario) |
| Tabla de descuentos NICE | ✅ Plan de carrera 2018 cargado como niveles editables |
| Requerimientos, arquitectura, modelo de datos, plan | ✅ Documentados |
| Prototipo de extracción (Python) | ✅ Texto: 142/146 completos; fotos: prueba de concepto |
| **Fase 0: base del proyecto** | ✅ **Terminada** (2026-12-18) |
| Repositorio en GitHub | ⏳ Pendiente de crear por el usuario (ver Próximos pasos) |
| **Fase 1: productos e inventario** | ✅ **Terminada** (2026-12-18) |
| **Fase 2: clientas, ventas y abonos** | ✅ **Terminada** (2026-12-18) |
| **Fase 3: respaldo y restauración** | ✅ **Terminada** (2026-12-18) |
| **Fase 4: importador de catálogos PDF** | ✅ **Terminada** (2026-12-18) |
| Fase 5: pedidos | ⏳ Siguiente |

### Funcionalidades implementadas (Fase 0)

- Proyecto Android multimódulo (`app`, `core:domain`, `core:data`, `core:designsystem`) que compila con Gradle 9.9 / AGP 9.5.
- Tema "Ciruela y oro" claro/oscuro con contraste AA, tipografía escalable y componentes base: `StatCard`, `EmptyState`, `BalanceBadge`.
- Navegación de 5 secciones adaptable (barra inferior / riel lateral) con rutas tipadas.
- Tablero de inicio con indicadores (muestran "—" hasta que existan ventas) y "Primeros pasos".
- Pantallas "Próximamente" que explican cada sección y su fase.
- Ajustes: apariencia (sistema / claro / oscuro) guardada con DataStore.
- Base de datos Room v1 con tabla `brand` y NICE precargada; esquema exportado.
- Dominio: `Money` en centavos (suma, resta, porcentaje en puntos básicos, **reparto proporcional exacto** para abonos generales, formato `$1,234.50` y lectura de montos escritos).
- Pantalla de inicio (splash), ícono adaptable, respaldo automático de Android desactivado a propósito (ADR-017).
- **14 pruebas automáticas en verde:** 9 de `Money` (incluye 5,000 repartos aleatorios), 3 de Room, 2 de navegación con letra normal y ×2. Lint sin errores.
- CI en GitHub Actions: pruebas, lint y APK descargable en cada cambio.

### Funcionalidades implementadas (Fase 1)

- **Productos:** alta y edición con foto (galería o cámara), código validado y único por marca, categoría (9 base + nuevas), precio público, costo, variantes de talla/color o "Única", archivado sin borrar historial.
- **Inventario como libro de movimientos:** inventario inicial, entrada por compra, ajustes con motivo (dañado, extraviado, regalo, conteo), sin permitir existencias negativas; existencia guardada en caché y verificable contra la suma de movimientos.
- **Costos y ganancia:** costo sugerido con el descuento de tu nivel NICE, costo promedio ponderado en cada entrada, ganancia por pieza y ganancia potencial del inventario.
- **Inventario:** valor al costo y al público, avisos de "por agotarse" (mínimo por variante) y "agotado", búsqueda sin acentos por nombre o código, filtros.
- **Ajustes › Mi descuento NICE:** elegir nivel del plan de carrera o capturar otro porcentaje.
- **Diseño:** bloques de color por significado (`Tone`), encabezado con degradado, `StockBadge`, cuadrículas que pasan a una columna con letra grande (`ResponsiveTiles`).
- **Base de datos v2** con migración automática desde v1 probada (`MigrationTest`) y datos semilla (niveles NICE y categorías).
- **40 pruebas automáticas en verde** y lint sin errores (solo avisos intencionales de la versión de Kotlin, ADR-013).
- **Pruebas:** dominio (dinero, precios, validación de producto y movimientos, texto), Room y repositorios (alta, códigos duplicados, movimientos, costo promedio, migración) y UI de punta a punta con Robolectric (crear producto con 3 piezas y verlo en su ficha). Una prueba de UI encontró y corrigió un error real: el campo cantidad venía con "0" y al escribir "3" quedaba "30".

### Funcionalidades implementadas (Fase 2)

- **Clientas** con número opcional único, teléfono, notas y **saldo anterior de la libreta**; lista con búsqueda, filtro de adeudo y "Por cobrar" total.
- **Ventas** de contado (con o sin clienta) y a crédito (con abono inicial opcional), varias piezas, precio y descuento por pieza, forma de pago (efectivo, transferencia, tarjeta, otro), notas y folio consecutivo.
- Cada línea guarda **copia histórica** de nombre, código, talla, precio público, precio de venta, descuento y costo.
- **Inventario integrado:** vender descuenta existencias (movimiento *Venta #N*); devolver o cancelar puede reponerlas (movimiento *Devolución*). Las existencias se vuelven a verificar dentro de la transacción.
- **Abonos** a una pieza, a una venta o a toda la deuda de la clienta (la venta más antigua primero, incluido el saldo de libreta), con vista previa, sin sobrepagos, idempotentes y anulables con motivo.
- **Estados** Pendiente / Abonada / Pagada / Cancelada con color + ícono + texto.
- **Tablero de inicio y Ventas con datos reales del mes:** por cobrar, vendido, cobrado y ganancia (solo de piezas con costo conocido; se avisa cuántas no lo tienen).
- **Ajustes › Abonos generales:** proporcional, menor saldo primero o en orden.
- **Base de datos v3** (5 tablas nuevas) con migración automática desde v2 probada.
- **66 pruebas automáticas en verde** (+26): reparto de abonos con prueba de propiedad, validación de ventas y clientas, repositorio (crédito, abono a pieza y general, doble toque, sobrepago, anulación, saldo anterior, devolución, cancelación, contado sin clienta, existencias insuficientes, número duplicado) y UI de punta a punta (venta a crédito con abono inicial y abono posterior). Lint sin errores.

### Funcionalidades implementadas (Fase 3)

- **Crear respaldo** cifrado con contraseña (AES-256-GCM + PBKDF2 de 600,000 iteraciones) con datos y fotos, guardado donde la vendedora elija.
- **Restaurar** desde archivo con resumen previo y copia automática de los datos actuales antes de reemplazarlos.
- **Copias automáticas en el teléfono:** una diaria al abrir la app (se guardan 7) y una antes de cada restauración (se guardan 3), restaurables desde la misma pantalla.
- **Aviso en Inicio** (bloque durazno) cuando hay datos y no existe respaldo externo o tiene 7 días o más; estado del último respaldo en verde, durazno o rosa.
- **Revisar mis datos:** detecta existencias descuadradas o negativas, piezas sobrepagadas y abonos repartidos de más; repara existencias.
- **74 pruebas automáticas en verde** (+8): 7 de respaldo (`BackupTest`) y 1 de UI (aviso en Inicio → pantalla de Respaldo → revisión, con letra ×2). Lint sin errores.

| Respaldo | Respaldo, letra ×2 | Aviso en Inicio |
|---|---|---|
| ![Respaldo](docs/screenshots/backup.jpg) | ![Respaldo letra grande](docs/screenshots/backup_big.jpg) | ![Aviso](docs/screenshots/home_backup.jpg) |

### Funcionalidades implementadas (Fase 4)

- **Importar catálogo PDF** desde WhatsApp, Descargas o Drive, en el teléfono y sin internet, con avance por página; el mismo PDF no se importa dos veces.
- **Extracción** de código, precio, material (DIAMONICE®), medidas, tallas, "el tono puede variar", textos legales, edición y título; categoría sugerida solo cuando es clara; nombre provisional sin inventar ("Aretes 1026032L").
- **Foto recortada** de cada producto, marcada como segura o "Revisar".
- **Revisión** con semáforo (verde listo, durazno revisar, rosa sin precio), filtros, búsqueda y "Aceptar N listos"; corregir nombre, categoría, precio y detalles; descartar.
- **Ajustar foto** arrastrando el recuadro sobre la página original.
- **Nueva edición:** detecta cambio de precio del mismo código ("Antes $849") y conserva los nombres y categorías que la vendedora ya corrigió.
- **Buscar en todos los catálogos** por código o nombre, sin acentos.
- **Agregar a mi inventario:** abre el alta del producto con código, nombre, categoría, precio, costo sugerido con tu descuento NICE, foto y tallas como variantes; la ficha luego muestra "En tu inventario".
- **Base de datos v4** con migración automática desde v3 probada. Los catálogos no entran al respaldo (se recuperan importando el PDF otra vez, ADR-037).
- **90 pruebas automáticas en verde** (+16): motor con datos sintéticos (6), golden con los 2 catálogos reales (3), importación y repositorio en Android incluyendo el lector real con el PDF 1026 (5), migración v3→v4 (1) y UI de punta a punta (corregir un producto del catálogo y agregarlo al inventario). Lint sin errores. APK de tienda: 4.8 MB.

| Catálogos | Revisión | Revisión, letra ×2 |
|---|---|---|
| ![Catálogos](docs/screenshots/catalogs.jpg) | ![Revisión](docs/screenshots/catalog_review.jpg) | ![Revisión letra grande](docs/screenshots/catalog_review_big.jpg) |

| Ficha del producto | Ajustar foto |
|---|---|
| ![Ficha](docs/screenshots/catalog_item.jpg) | ![Ajustar foto](docs/screenshots/catalog_crop.jpg) |

### Funcionalidades pendientes
Desde la Fase 5 (pedidos), según el plan de la sección 23. De la Fase 4 quedan para después: seleccionar varios productos del catálogo a la vez (llega con Pedidos), perfiles para otras marcas (CAT-09) y catálogos escaneados (OCR). De la Fase 3: respaldo automático a Google Drive (RES-04) y bloqueo con huella o PIN. De la Fase 2 quedan para después: cambiar la fecha de una venta (hoy se registra con la fecha actual), editar a mano el reparto de un abono, devolver solo algunas piezas de una línea con cantidad mayor a 1, saldo a favor de la clienta y el aviso de abono repetido en menos de 2 minutos.

## 26. Limitaciones conocidas e información pendiente

**Información que falta (no se inventó):**

1. **Proceso de pedido** (a quién se envía, formato, frecuencia, cómo se paga a NICE): se resolverá al llegar a la Fase 5 con el flujo descrito en la sección 13.4.
2. **Vigencia del plan de carrera:** el documento es de 2018; si NICE cambió porcentajes, basta editarlos en Ajustes. Tampoco se conocen descuentos distintos por línea de producto (se cubren con el descuento por producto) ni costos de envío.
3. **Significado del sufijo `L`** en los códigos (¿línea, lote, liquidación?).
4. **Cómo se identifican tallas al pedir** (¿el código lleva la talla? ¿se indica aparte?).
5. ¿La vendedora usa **número de clienta** en su libreta? (La app lo permite como opcional.) ¿Qué formas de pago usan sus clientas? (Se incluyen efectivo, transferencia, tarjeta y otro.)
6. Nombre definitivo y logotipo de la app.

**Limitaciones técnicas conocidas:**

- El recorte automático de fotos acierta con seguridad en 2 de cada 3 productos; falla más con piezas blancas o plateadas sobre fondo claro, collares que se cruzan y piezas junto a fotos de ambiente. Se compensa con *Ajustar foto*.
- La primera importación de un catálogo grande (30 MB) puede tardar uno o dos minutos en teléfonos de gama baja (no medido aún en un teléfono real).
- Si NICE cambia el diseño de sus catálogos, el parser puede requerir actualización (las pruebas *golden* lo detectarán).
- Catálogos escaneados (solo imagen) requerirán OCR (no incluido en MVP).
- Los catálogos son material con derechos de NICE: la app los procesa solo para uso personal de la vendedora; no se redistribuyen.
- Sin sincronización en v1: un negocio = un teléfono (con respaldo para migrar).

## 27. Próximos pasos

1. **Crear el repositorio privado `ventaclara` en GitHub** y conectarlo al proyecto para subir el historial.
2. Probar las Fases 1 a 4 en el teléfono con datos reales ([docs/COMO_EJECUTAR.md](docs/COMO_EJECUTAR.md)): importar los dos catálogos NICE, revisar las fotos y medir cuánto tarda.
3. Resolver las preguntas de la sección 26 (sufijo `L`, tallas, proceso de pedido).
4. **Fase 5:** pedidos armados desde el catálogo (selección múltiple con cantidades y clienta), envío por WhatsApp y recepción que alimenta el inventario.

## 28. Registro de decisiones (ADR)

| # | Decisión | Motivo |
|---|---|---|
| 001 | Android nativo con Kotlin y Jetpack Compose | Rendimiento en gama baja, acceso a PDF/cámara/archivos, público mayormente Android; dominio en Kotlin puro para KMP futuro |
| 002 | Room sobre SQLite | Transacciones, migraciones, consultas verificadas, compatible con KMP |
| 003 | Offline primero, sin backend en v1 | Costo $0, simplicidad, conectividad irregular de las usuarias |
| 004 | Dinero en centavos `Long` | Evitar errores de redondeo |
| 005 | Inventario y pagos como ledgers inmutables | Auditoría, correcciones seguras, sincronización futura |
| 006 | Snapshot de precios en líneas de venta y pedido | Historial correcto aunque cambien los productos |
| 007 | Abonos mediante asignaciones a líneas; estrategia proporcional por defecto con vista previa editable | Un solo modelo para abono individual y general; justo ante devoluciones |
| 008 | Extracción por texto con coordenadas en el teléfono, foto por recorte de página renderizada | Los PDF tienen capa de texto; las imágenes no están separadas por producto |
| 009 | Parsers de catálogo como plugins con perfiles por marca | Agregar marcas sin tocar el núcleo |
| 010 | Reglas de descuento configurables por marca | No inventar condiciones comerciales (ver 020) |
| 011 | Respaldo cifrado con contraseña en archivo portátil; sin SQLCipher en v1 | Protección suficiente con menor complejidad |
| 012 | Pocos módulos Gradle al inicio | Evitar complejidad innecesaria; separar cuando haga falta |
| 013 | Kotlin fijado en 2.4.21 | Hilt 2.61 falla con metadatos de Kotlin 2.5 ("maximum supported version is 2.4.0"). Subir cuando Hilt lo soporte |
| 014 | compileSdk 37.2, targetSdk 37, minSdk 26 | Compose 1.13 exige compilar contra 37.1+; minSdk 26 cubre teléfonos de gama baja antiguos |
| 015 | Etiquetas de la barra inferior limitadas a ×1.3 de letra | Con ×2 las cinco etiquetas se cortaban ("Catá…"); el resto de la app escala completo |
| 016 | Sin colores dinámicos (Material You) | Identidad visual y contraste verificados iguales en todos los teléfonos |
| 017 | Respaldo automático de Android desactivado | Los datos sensibles se respaldan con el respaldo cifrado propio (Fase 3), restaurable en cualquier teléfono y bajo control de la vendedora |
| 018 | Dependencias se agregan en la fase que las usa | Evitar peso y mantenimiento de librerías sin uso |
| 019 | Pestaña **Inventario** en la barra inferior; **Catálogos** pasa a "Más" | El inventario se usa a diario desde la Fase 1; el catálogo llega en la Fase 4 y se consulta menos |
| 020 | Niveles NICE del plan de carrera 2018 precargados como valores **editables**, con fuente visible | Datos reales entregados por el usuario, pero de 2018 y "según línea de producto": la vendedora debe poder corregirlos |
| 021 | Existencia guardada en caché en `variant.stock` y actualizada en la misma transacción que el movimiento | Listas rápidas sin sumar el historial; `countInconsistentVariants` verifica que caché y movimientos coincidan |
| 022 | Fotos copiadas a almacenamiento interno, reducidas a 1280 px JPEG | La foto no se pierde si se borra de la galería y entra en el respaldo (Fase 3) sin pesar demasiado |
| 023 | Bloques de color (`Tone`) asignados por significado | Pedido del usuario: cada sección en un cuadro de color de la paleta; el mismo color significa siempre lo mismo |
| 024 | Saldos **calculados** con SQL desde líneas y asignaciones, sin columnas `balance_cached` | Un saldo guardado puede desfasarse; con decenas o cientos de ventas por vendedora la consulta es instantánea. Se reconsidera si el volumen lo exige |
| 025 | Devolver o cancelar **revierte** las asignaciones del abono (dinero devuelto a la clienta) en lugar de crear saldo a favor | Más simple de entender ("te regresé tu dinero") y la deuda nunca queda negativa; el saldo a favor queda para una fase posterior si se necesita |
| 026 | Saldo anterior de la libreta como venta tipo `PREVIOUS_BALANCE` con una línea | Usa el mismo mecanismo de abonos; se excluye de ventas y ganancia del mes |
| 027 | Id de venta y de abono generado al abrir la pantalla (idempotencia) | Un doble toque o un reintento no duplica dinero |
| 028 | "Por cobrar" a todo lo ancho, arriba de vendido y ganancia | Es el dato que la vendedora consulta más; los tres bloques en dos columnas dejaban uno suelto |
| 029 | Respaldo como JSON genérico por tabla (`DatabaseSnapshot`) en lugar de copiar el archivo SQLite | Independiente de la versión de Room y del formato interno; al restaurar solo se insertan las columnas que existen, así un respaldo viejo entra en un esquema nuevo. Una prueba exige que toda tabla de la base esté en la lista |
| 030 | AES-256-GCM con llave de PBKDF2-HMAC-SHA256 (600,000 iteraciones), solo con `javax.crypto` | Cifrado autenticado (detecta alteraciones y contraseña equivocada) sin dependencias externas; Argon2 requeriría librería nativa |
| 031 | Copias automáticas locales **sin cifrar** en el almacenamiento privado de la app | Android ya cifra ese almacenamiento y ninguna otra app lo lee; cifrarlas exigiría guardar una llave en el mismo teléfono sin ganar seguridad real. No salen del teléfono |
| 032 | Copia diaria al abrir la app (si pasaron 20 h) en lugar de WorkManager | La vendedora abre la app a diario; evita una dependencia y tareas en segundo plano que algunos fabricantes matan. Si la app no se abre, tampoco hubo cambios que respaldar |
| 033 | Restaurar **reemplaza todo** (no mezcla), con copia previa automática | Mezclar dos historiales de dinero e inventario produciría saldos incorrectos; la copia previa permite deshacer |
| 034 | Se rechazan respaldos de un esquema más nuevo | Un esquema viejo no puede interpretar columnas nuevas sin perder datos; el mensaje pide actualizar la app |
| 035 | Texto del PDF con `pdfbox-android` (Apache 2.0) y dibujo con `PdfRenderer` del sistema | Android no da texto con coordenadas antes de la API 35; MuPDF es AGPL. PdfRenderer es nativo y rápido. Se excluyen las tablas poscuánticas de Bouncy Castle (~7 MB) y R8 deja el APK de tienda en 4.8 MB |
| 036 | Importación en un alcance de la aplicación en lugar de WorkManager | Es una tarea que la vendedora inicia y espera (1-2 min); sigue aunque cambie de pantalla. Si Android cierra la app, se vuelve a importar el mismo PDF sin duplicados. Se reconsidera si las pruebas en teléfono muestran cierres frecuentes |
| 037 | Catálogos fuera del respaldo | El PDF y sus fotos pesan decenas de MB y se recuperan importando el PDF otra vez; los productos que pasaron al inventario sí se respaldan con su foto |
| 038 | Motor del importador como módulo Kotlin puro (`catalog-import`) con pruebas golden opcionales | Se prueba en segundos en la computadora con los PDF reales; los PDF (material de NICE) no se suben al repositorio y las pruebas se omiten si faltan |
| 039 | Foto dudosa se marca "Revisar" en lugar de adivinar | Mejor pedir una revisión de segundos que mostrar a una clienta la pieza equivocada |

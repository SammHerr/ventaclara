# Prototipo del extractor de catálogos (Python)

Prueba de concepto usada en la Etapa 0 para validar la estrategia de la sección 14 del README principal.
No forma parte de la app; la implementación real será en Kotlin (`catalog-import/`).

- Lee el texto del PDF con coordenadas (pdfplumber), detecta etiquetas `código / atributos / precio`.
- Recorta fotos asignando píxeles no blancos a la etiqueta más cercana (método simple; falla con fotos de ambiente).

Uso: `python extract.py CATALOGO.pdf salida/ 3,4,5 [x]` (el cuarto argumento omite el recorte de fotos).

Resultado: `../../docs/productos-extraidos-prototipo.csv` (146 productos; 4 del CAT 1026 sin precio por un umbral de agrupación que la versión real corrige).

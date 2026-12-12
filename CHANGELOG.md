# Historial de cambios y avances

Todos los cambios relevantes del proyecto se registran en este archivo.

El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto usa [Versionado Semántico](https://semver.org/lang/es/).

Tipos de cambio: **Añadido**, **Cambiado**, **Obsoleto**, **Eliminado**, **Corregido**, **Seguridad**. La sección **Avances** resume el progreso respecto a la [hoja de ruta](ROADMAP.md).

## [Sin publicar]

### Añadido

- **Configuración inicial y Ajustes** (paso 1 del plan de ventas):
  - La moneda se elige de una lista (lempira, córdoba, colón, quetzal, dólar, etc.) o se escribe su código si es otra.
  - El nombre de la caja (por defecto "Caja 1") identifica a la tablet; se guarda con su id y su letra para usarlo en las ventas.
  - Nueva sección **Ajustes**: cambiar el nombre de la caja y la moneda. La moneda queda **bloqueada después de la primera venta** (de cualquier caja).
- **Registro rápido con cámara** (sección **Cargar**, paso 2):
  - La cámara queda abierta en modo continuo. Si el código ya existe, se pide la cantidad que llega y el costo (propuesto con el de la última compra) y se suma al stock.
  - Si el código no existe, formulario mínimo: nombre, precio de venta, **costo de compra (obligatorio, se usa para la ganancia)** y cantidad. Al guardar vuelve a la cámara.
  - "Producto sin código": la app le genera un código de barras propio (EAN-13 interno con prefijo 20).
  - Cada carga es una compra que crea un lote, en exhibición o almacén según se elija arriba (los productos que se venden del almacén entran siempre al almacén).
  - También funciona con lector USB/Bluetooth o escribiendo el código.
  - El escaneo con cámara (CameraX + ML Kit, sin internet) vive en el módulo `:core:scanner` para reutilizarlo en Vender.

- **Almacén, exhibición y seguimiento por lote** (pedido de David tras la beta 1; ver [docs/DISENO-LOTES.md](docs/DISENO-LOTES.md)):
  - Cada entrada es un lote con **fecha de entrega** editable y llega al almacén (o directo a exhibición si se marca).
  - **Traslados** entre almacén y exhibición, del lote más antiguo primero; no cambian el stock total y se corrigen con el traslado contrario.
  - Las salidas descuentan de exhibición (del almacén en productos marcados "se vende directo del almacén") y bloquean si no alcanza, avisando dónde está la mercancía.
  - El conteo físico se hace por ubicación.
  - El producto muestra almacén, exhibición y cada lote con entrega, "en exhibición desde", "agotado el" y ritmo de venta.
  - Pantalla **Rotación**: lo que no se mueve (con el costo detenido), lo que se vende y cuánto tarda cada lote en agotarse.
  - Base de datos v3 con migración desde v2: los movimientos y hashes existentes no cambian; el stock anterior cuenta como exhibición.

### Corregido

- Beta 1 en teléfono (pruebas de David, 2026-12-10):
  - Tocar "Productos" volvía a Categorías, porque el menú restauraba la pila de la sección. Ahora cada sección abre siempre su pantalla principal, y "Ir a categorías" abre la sección Categorías.
  - Diseño adaptable: en pantallas de menos de 600 dp el menú pasa abajo, y categorías, detalle de producto, resumen e historial se apilan en una columna. En tablet no cambia.
  - Registrar entradas y salidas ya no exige escribir un código: la lista de productos aparece al abrir la pantalla y se elige con un toque. Los textos aclaran que el lector es opcional.

### Cambiado

- Paquete e ID de la aplicación: `com.inventaux.inventory` → **`com.ccjd.inventario`** (D13, indicación de David, 2026-12-11). Se movieron las carpetas de código de todos los módulos y el directorio de esquemas de Room. Android lo trata como otra app: la beta instalada con el ID anterior no se actualiza; hay que desinstalarla e instalar la nueva (sus datos no pasan).
- Alcance reenfocado en un núcleo sencillo (indicación de David, 2026-12-09): estructura modular, motor de cálculo, entradas y salidas, registro por código, validación de datos y sincronización entre tablets por WLAN. Escaneo, reportes, exportación y respaldo pasan a la Fase 3.
- `docs/ARQUITECTURA.md` v0.2: nuevos módulos `:core:engine`, `:core:validation` y `:core:sync`; modelo de datos preparado para varias tablets (`device`, `device_seq`, cadena de hashes, `sync_state`); se quitan `stock_after` y `current_stock` de los datos replicados.
- `BACKLOG.md` y `ROADMAP.md` reorganizados en 7 fases (0 a 6).
- Decisiones de arquitectura D1–D12 confirmadas por David (2026-12-10); D13 definida: paquete `com.inventaux.inventory`.
- Arquitectura: `:core:domain` define las interfaces de repositorio y `:core:data` las implementa (la dependencia va de `data` a `domain`), para que el dominio siga siendo Kotlin puro.

### Añadido

- **Fase 1, núcleo usable en una tablet:**
  - Configuración inicial: nombre del negocio, moneda y nombre de la tablet, que queda con la letra A. (E1-1, E1-2)
  - Categorías con prefijo de 3 letras único e inmutable, lista sugerida y cambio de nombre. (E2-1)
  - Productos con código interno `PPP-LNNNN-C` generado (verificador Luhn mod 36), código de barras del fabricante validado (GS1) o EAN-13 interno con prefijo 20, búsqueda por nombre, código con o sin guiones o código de barras, edición sin cambiar el código y archivado. Un lector USB o Bluetooth funciona como teclado en el buscador. (E2-1 a E2-8)
  - Entradas (compra, devolución) y salidas (venta, merma) con bloqueo de stock negativo, conteo físico con ajuste automático y corrección con movimiento compensatorio (una sola vez por movimiento). (E3-4, E4-1 a E4-4)
  - Historial con fecha, hora, producto, cantidad, tipo, motivo y tablet, con filtros por periodo, tipo, tablet y producto. (E4-5, E4-6)
  - Resumen: valor del inventario a costo y a precio de venta, ganancia potencial, agotados, bajo mínimo y margen por producto. (E3-3, E3-5)
  - Validación en `:core:validation` con errores tipados y mensajes en español. (E5-1, E5-2)
  - Cadena de hashes SHA-256 por tablet y verificación al abrir la app, con aviso si hay alteraciones. (E5-4, E5-5)
  - Base de datos v2: columna `corrects_id`, movimientos imposibles de modificar o borrar y restricciones con *triggers*; migración 1→2 probada con datos. (E5-3)
  - Módulos nuevos `:feature:setup`, `:feature:catalog` y `:feature:movements`.
- Proyecto Android multimódulo (Gradle 9.6.1, AGP 9.5.3, Kotlin 2.4.21, *version catalog* y plugins de convención en `build-logic`): `:core:model`, `:core:validation`, `:core:engine`, `:core:domain`, `:core:database`, `:core:data`, `:core:ui` y `:app`. Paquete `com.inventaux.inventory` (D13). (E0-1, E0-2)
- Motor de cálculo `:core:engine` en Kotlin puro: stock completo e incremental, costo promedio ponderado con redondeo half-even, valor del inventario, márgenes, ajuste por conteo físico, disponibilidad, agotados y bajo mínimo, conversión kg↔g y lt↔ml. Pruebas unitarias y de propiedades (el orden de llegada y los duplicados no cambian el resultado). (E3-1 a E3-7)
- Room: entidades del modelo de datos v0.2, DAO básicos, esquema v1 exportado y pruebas con Robolectric (unicidad por tablet y secuencia, claves foráneas, esquema exportado al día). (E0-5)
- Tarea `checkModuleGraph` que falla si un módulo rompe las reglas de dependencia o si un módulo Kotlin puro aplica Android. (E0-3)
- CI en GitHub Actions: reglas de dependencia, pruebas, esquema de Room versionado, lint y APK debug en cada PR. (E0-4)
- Arquitectura: motor de cálculo con costo promedio ponderado; evaluación de sincronización P2P (recomendada: misma WLAN + NSD + Ktor, con emparejamiento por QR y cifrado AES‑GCM); validación y seguridad de datos de entrada y salida; nomenclatura de códigos de producto `PPP-LNNNN-C` y código de barras interno EAN‑13 con prefijo 20; convenciones de nombres en el código.

- `docs/ARQUITECTURA.md`: propuesta de arquitectura (capas, módulos Gradle, mecanismo de módulos por negocio, modelo de datos, almacenamiento y respaldo, librerías) con decisiones pendientes de confirmar.
- `BACKLOG.md`: épicas e historias de usuario priorizadas por fase (Fase 0 a Fase 4).
- `ROADMAP.md`: fases, hitos, criterios de salida y riesgos.
- `CHANGELOG.md`: este archivo.
- `README.md`: descripción del proyecto y enlaces a la documentación.

### Avances

- Fase 0, hito H0.1 (documentación inicial): documentos creados y fusionados en `main` (PR #1 y #2); decisiones D1–D13 confirmadas.
- Fase 0, hitos H0.2 (esqueleto modular) y H0.3 (CI y reglas): listos. Falta H0.4 (prueba técnica de red con dos tablets reales).
- Fase 1: hitos H1.1 a H1.4 hechos (motor, validación, catálogo por código, entradas y salidas con cadena de hashes). Falta probarlo en una tablet real antes de publicar la versión 0.2.0.

<!--
Plantilla para nuevas versiones:

## [0.1.0] - AAAA-MM-DD

### Añadido
- ...

### Cambiado
- ...

### Corregido
- ...

### Avances
- Hito Hx.y: ...
-->

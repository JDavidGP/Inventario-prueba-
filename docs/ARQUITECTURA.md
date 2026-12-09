# Arquitectura — Inventario para pymes (Android)

> Estado: **propuesta v0.1** (2026-12-09). Las decisiones marcadas con **[CONFIRMAR]** necesitan el visto bueno de David antes de escribir código. Las marcadas con **[SUPOSICIÓN]** son hipótesis tomadas para poder avanzar.

## 1. Contexto y restricciones

| Restricción | Origen | Impacto en la arquitectura |
|---|---|---|
| 100 % offline | Documento de proyecto | Sin backend. Toda la lógica y los datos viven en el dispositivo. Nada de servicios que requieran red (ni para descargar modelos). |
| Tablets Android económicas | Documento de proyecto | Rendimiento modesto y poca RAM: librerías ligeras, consultas indexadas, layouts adaptativos (pantalla ancha). |
| Historial completo de movimientos | Documento de proyecto | El stock se deriva de un **libro de movimientos** inmutable, no de un campo editable. |
| Núcleo común + módulos por negocio | Documento de proyecto | Proyecto Gradle multimódulo; módulos de negocio activables sin tocar el núcleo. |
| Kotlin nativo, Jetpack Compose + Room | Confirmado por David (2026-12-09) | Stack base fijado. |
| Usuarios/roles llegan en Fase 3 | Hoja de ruta | El modelo de datos reserva `user_id` desde el inicio (nullable). |

## 2. Vista general

Patrón: **arquitectura en capas recomendada por Android** (UI → dominio → datos) con **MVVM + flujo de datos unidireccional (UDF)**, una sola Activity y navegación con Compose.

```
┌──────────────────────────────────────────────────────────┐
│ :app  (Activity única, navegación, DI raíz, tema)        │
├──────────────────────────────────────────────────────────┤
│ :feature:*      Pantallas Compose + ViewModel por función │
│ :business:*     Módulos por tipo de negocio (Fase 4)      │
├──────────────────────────────────────────────────────────┤
│ :core:domain    Casos de uso (reglas de negocio puras)    │
│ :core:data      Repositorios (única fuente de verdad)     │
│ :core:database  Room: entidades, DAO, migraciones         │
│ :core:model     Modelos de dominio (Kotlin puro)          │
│ :core:export    Generación PDF / Excel                    │
│ :core:scanner   Cámara + lectura de códigos               │
│ :core:ui        Sistema de diseño, componentes comunes    │
│ :core:common    Utilidades (fechas, dinero, cantidades)   │
└──────────────────────────────────────────────────────────┘
```

Reglas de dependencia:

- `feature` → `domain` → `data` → `database`. Nunca al revés.
- Un `feature` no depende de otro `feature`; se comunican por navegación.
- `core:model` y `core:domain` no dependen de Android (testeables con JUnit puro).
- Un módulo `business:*` puede depender del núcleo, pero el núcleo nunca depende de un `business:*`.

### Flujo de una pantalla (UDF)

```
Usuario ──evento──▶ ViewModel ──llama──▶ Caso de uso ──▶ Repositorio ──▶ Room
   ▲                    │                                              │
   └──── UiState ◀──────┴────────── Flow<datos> ◀──────────────────────┘
```

El ViewModel expone un único `StateFlow<UiState>`; la UI solo dibuja estado y envía eventos.

## 3. Módulos de Gradle

| Módulo | Contenido | Fase |
|---|---|---|
| `:app` | `MainActivity`, `NavHost`, configuración Hilt, selección de tipo de negocio | 1 |
| `:core:model` | `Product`, `Category`, `StockMovement`, `Quantity`, `Money`… | 1 |
| `:core:database` | `InventoryDatabase`, entidades, DAO, migraciones, `TypeConverters` | 1 |
| `:core:data` | `ProductRepository`, `MovementRepository`, `SettingsRepository`, backup | 1 |
| `:core:domain` | `RegisterMovementUseCase`, `FindProductByCodeUseCase`, cálculos de reportes | 1 |
| `:core:ui` | Tema Material 3, componentes (teclado numérico, tarjetas, tablas) | 1 |
| `:core:scanner` | Vista de cámara + análisis de códigos de barras | 1 |
| `:core:export` | `PdfExporter`, `ExcelExporter`, compartir archivo | 1 |
| `:core:common` | Formateo de fechas, moneda, cantidades | 1 |
| `:feature:products` | Lista, detalle, alta/edición, categorías | 1 |
| `:feature:inventory` | Entrada, salida, ajuste, historial | 1 |
| `:feature:scan` | Flujo de escaneo rápido | 1 |
| `:feature:reports` | Reportes y exportación | 1 |
| `:feature:settings` | Datos del negocio, respaldo/restauración | 1 |
| `:feature:stats` | Estadísticas mensuales/trimestrales, alertas | 2 |
| `:feature:audit` | Consulta de auditoría | 2 |
| `:feature:users` | Usuarios, roles, PIN, permisos | 3 |
| `:business:pulperia`, `:business:ferreteria`, … | Funciones especializadas | 4 |

Para no frenar el arranque, en Fase 0 se pueden crear solo `:app`, `:core:*` y un `feature`, y añadir el resto a medida que se trabaje en ellos.

## 4. Mecanismo de módulos por negocio

**Recomendación:** todos los módulos se compilan dentro del mismo APK y se **activan en tiempo de ejecución** según la configuración guardada en la base de datos.

- Cada módulo de negocio implementa una interfaz del núcleo, por ejemplo:

```kotlin
interface BusinessModule {
    val id: String                       // "pulperia", "ferreteria"
    val displayName: String
    fun navigationEntries(): List<NavEntry>      // pantallas que añade
    fun productExtensions(): List<ProductFieldExtension> // campos extra
    fun movementReasons(): List<MovementReason>  // p. ej. "FIADO"
}
```

- Hilt recoge las implementaciones con multibinding (`@IntoSet`); el núcleo muestra solo las activas (`app_setting.enabled_modules`).
- Los datos propios de un módulo van en **tablas propias** que referencian al núcleo (`product_variant` → `product`), nunca columnas nuevas en tablas del núcleo.

| Alternativa | Ventaja | Desventaja | Decisión |
|---|---|---|---|
| **Activación en tiempo de ejecución (un APK)** | Simple, funciona sin Play Store, una sola versión que mantener | APK algo más grande | ✅ Recomendada |
| Dynamic Feature Modules (Play) | APK más pequeño | Requiere Google Play para descargar módulos; incompatible con offline/instalación directa | ❌ |
| *Product flavors* (un APK por negocio) | APK mínimo por sector | Multiplica builds y pruebas; cambiar de sector exige reinstalar | ❌ por ahora |

## 5. Modelo de datos (núcleo, Fase 1)

### Principios

1. **Libro de movimientos inmutable.** Cada cambio de stock es una fila en `stock_movement`. No se editan ni se borran: un error se corrige con un movimiento de ajuste compensatorio.
2. **Stock en caché.** `product.current_stock` se actualiza en **la misma transacción** que inserta el movimiento, para que las listas sean rápidas. Se puede recalcular sumando movimientos (verificación de integridad).
3. **Productos con baja lógica.** Un producto con historial no se borra físicamente: se marca `archived = 1`. Solo se borra físicamente si no tiene movimientos.
4. **Sin decimales flotantes.** Dinero en **centavos** (`Long`). Cantidades en **milésimas** (`Long`; 1,5 kg = 1500) para soportar ventas por peso o medida (ferretería, pulpería).
5. **Fotografía de precios.** Cada movimiento guarda el costo y precio unitario vigentes, para calcular ganancia histórica aunque luego cambie el precio.
6. **IDs UUID (texto).** Evita choques si en el futuro se combinan datos de varios dispositivos o se importan respaldos.

### Tablas

```
category
  id              TEXT PK (UUID)
  name            TEXT NOT NULL UNIQUE
  created_at      INTEGER (epoch ms)

product
  id              TEXT PK (UUID)
  name            TEXT NOT NULL
  internal_code   TEXT NOT NULL UNIQUE        -- código interno
  barcode         TEXT UNIQUE NULL            -- EAN/UPC/Code128…
  category_id     TEXT NULL → category.id
  unit            TEXT NOT NULL               -- UNIT | KG | G | L | M | BOX
  cost_price      INTEGER NOT NULL DEFAULT 0  -- centavos
  sale_price      INTEGER NOT NULL DEFAULT 0  -- centavos
  min_stock       INTEGER NOT NULL DEFAULT 0  -- milésimas
  current_stock   INTEGER NOT NULL DEFAULT 0  -- milésimas (caché)
  archived        INTEGER NOT NULL DEFAULT 0
  created_at      INTEGER NOT NULL
  updated_at      INTEGER NOT NULL
  INDEX(name), INDEX(category_id)

stock_movement
  id              TEXT PK (UUID)
  product_id      TEXT NOT NULL → product.id
  type            TEXT NOT NULL               -- IN | OUT | ADJUST
  reason          TEXT NOT NULL               -- PURCHASE, SALE, RETURN, LOSS, COUNT, CORRECTION…
  quantity        INTEGER NOT NULL            -- delta con signo, milésimas
  stock_after     INTEGER NOT NULL            -- saldo resultante
  unit_cost       INTEGER NOT NULL            -- centavos, fotografía
  unit_price      INTEGER NOT NULL            -- centavos, fotografía
  note            TEXT NULL
  created_at      INTEGER NOT NULL            -- fecha y hora
  user_id         TEXT NULL                   -- se usa desde Fase 3
  INDEX(product_id, created_at), INDEX(created_at), INDEX(type)

app_setting
  key             TEXT PK                     -- business_name, business_type, enabled_modules, currency…
  value           TEXT NOT NULL
```

### Tablas previstas para fases posteriores

- **Fase 2:** `audit_log(id, entity, entity_id, action, before_json, after_json, user_id, created_at)` para cambios que no son movimientos (editar precio, renombrar producto). Opcional: `monthly_summary` precalculado si las consultas de estadísticas resultan lentas.
- **Fase 3:** `user(id, name, pin_hash, role_id, active)`, `role(id, name)`, `role_permission(role_id, permission)`.
- **Fase 4:** tablas por módulo, por ejemplo `customer_credit` (fiado), `product_variant` (ferretería), `recipe` / `recipe_item` (restaurante).

### Regla de negocio central

```kotlin
// RegisterMovementUseCase — dentro de una transacción Room
val product = productDao.get(id)
val newStock = product.currentStock + delta
if (newStock < 0 && !settings.allowNegativeStock) error(StockInsuficiente)
movementDao.insert(movement.copy(stockAfter = newStock, unitCost = product.costPrice, unitPrice = product.salePrice))
productDao.updateStock(id, newStock)
```

## 6. Almacenamiento, respaldo y restauración

El documento pide "base de datos local almacenada en memoria del dispositivo/SD".

**Recomendación [CONFIRMAR]:** la base de datos activa vive en el **almacenamiento interno de la app** (ubicación por defecto de Room). La tarjeta SD se usa como **destino de respaldo**, no para la base activa.

- Motivos: desde Android 10 el almacenamiento con alcance (*scoped storage*) impide abrir SQLite directamente en rutas arbitrarias de la SD; las SD económicas son lentas y propensas a corrupción si se retiran con la app abierta.
- **Respaldo manual:** copia del archivo `.db` (tras `checkpoint` del WAL) a una carpeta elegida por el usuario mediante el selector de archivos del sistema (SAF), incluida la SD.
- **Respaldo automático:** copia diaria en la carpeta de la app con rotación (últimas N copias) usando WorkManager.
- **Restauración:** seleccionar un archivo de respaldo, validar versión de esquema, reemplazar y reiniciar.
- **Cifrado de la base [CONFIRMAR]:** no en Fase 1 (SQLCipher añade peso y complejidad). Reconsiderar en Fase 3 con usuarios.

## 7. Librerías propuestas

Las versiones exactas se fijan al crear el proyecto (Fase 0) con la última estable, en un *version catalog* (`gradle/libs.versions.toml`).

| Necesidad | Recomendación | Alternativas | Motivo |
|---|---|---|---|
| UI | Jetpack Compose + Material 3 | Vistas XML | Confirmado. |
| Layout para tablets | `material3-adaptive` (lista-detalle, *window size classes*) | Layouts manuales | Patrón lista-detalle nativo para pantallas anchas. |
| Navegación | Navigation Compose (rutas tipadas) | Voyager, Decompose | Oficial, bien soportada. |
| Base de datos | Room (SQLite) con KSP | SQLDelight, Realm | Confirmado. Migraciones y `Flow` integrados. |
| Inyección de dependencias | **Hilt** | Koin, manual | Verificación en compilación, integración con ViewModel y WorkManager. Koin es más simple pero falla en ejecución. |
| Asincronía | Coroutines + Flow | RxJava | Estándar actual en Kotlin. |
| Cámara | CameraX | Camera2 | API simple, compatible con muchos dispositivos. |
| Lectura de códigos | **ML Kit Barcode Scanning, modelo empaquetado** (*bundled*) | ZXing (zxing-android-embedded), Google Code Scanner | Funciona sin red y es rápido. La variante "no empaquetada" y Google Code Scanner descargan el modelo vía Play Services, lo que rompe el modo offline. ZXing es la opción si el dispositivo no tiene Play Services. |
| PDF | `android.graphics.pdf.PdfDocument` (nativo) | iText (licencia AGPL/comercial), OpenPDF | Sin dependencias ni licencias; suficiente para tablas. |
| Excel (.xlsx) | **[CONFIRMAR tras prueba técnica]** `fastexcel` (dhatim) solo escritura | Apache POI, CSV | POI es pesado (varios MB, problemas en Android). fastexcel es ligero; hay que validar que compila y funciona en Android en Fase 0. Plan B: CSV compatible con Excel. |
| Tareas en segundo plano | WorkManager | AlarmManager | Respaldo automático y alertas. |
| Preferencias simples | DataStore | SharedPreferences | Preferencias de UI; los datos de negocio van en `app_setting` (Room) para que viajen en el respaldo. |
| Fechas | `java.time` (con *desugaring* si minSdk < 26) | kotlinx-datetime | Nativo. |
| Pruebas | JUnit, Turbine, Room en memoria, Compose UI Test, Robolectric | — | Cobertura de dominio y DAO como prioridad. |
| Calidad | ktlint o Detekt, Android Lint | — | Estilo uniforme. |

## 8. Plataforma objetivo

| Parámetro | Propuesta | Estado |
|---|---|---|
| `minSdk` | 26 (Android 8.0) | **[CONFIRMAR]** cubre la gran mayoría de tablets económicas en uso; bajar a 24 es posible con *desugaring*. |
| `targetSdk` / `compileSdk` | El último exigido por Google Play al iniciar | — |
| Orientación | Horizontal y vertical; diseño principal horizontal en tablet | **[SUPOSICIÓN]** |
| Teléfonos | Funciona, pero no es el foco | **[SUPOSICIÓN]** |
| Distribución | Google Play y APK directo | **[SUPOSICIÓN]** |

## 9. Convenciones

- **Idioma del código [CONFIRMAR]:** identificadores y comentarios en **inglés**; textos de UI en **español** en `strings.xml` (deja abierta la traducción). Documentación del proyecto en español.
- Paquete base: `com.<dominio>.inventario` **[CONFIRMAR]** el nombre de paquete (difícil de cambiar tras publicar en Play).
- Ramas: `main` estable; trabajo en ramas por función con *pull request*.
- Versionado: SemVer (`0.x` hasta el MVP); cada versión se registra en `CHANGELOG.md`.

## 10. Calidad y pruebas

- Pruebas unitarias obligatorias para casos de uso de stock (entrada, salida, ajuste, stock negativo, recálculo).
- Pruebas de DAO con Room en memoria y pruebas de **migración** para cada cambio de esquema (`exportSchema = true`, esquemas versionados en el repo).
- Objetivo de rendimiento **[SUPOSICIÓN]:** búsqueda por código < 200 ms con 10 000 productos y 500 000 movimientos en una tablet de gama baja.
- CI con GitHub Actions: build, lint y pruebas en cada PR (Fase 0).

## 11. Decisiones pendientes de confirmar

| # | Decisión | Recomendación |
|---|---|---|
| D1 | Activación de módulos por negocio | Un solo APK, activación en ejecución |
| D2 | Ubicación de la base de datos | Interna; SD solo para respaldos |
| D3 | Inyección de dependencias | Hilt |
| D4 | Lector de códigos | ML Kit empaquetado (ZXing como respaldo) |
| D5 | Exportación Excel | fastexcel tras prueba; CSV como plan B |
| D6 | `minSdk` | 26 |
| D7 | Idioma del código | Inglés en código, español en UI y docs |
| D8 | Nombre de paquete / ID de aplicación | Pendiente de que David lo defina |
| D9 | ¿Permitir stock negativo? | No por defecto, configurable |
| D10 | Moneda | Una sola moneda configurable, sin conversión |
| D11 | Cifrado de la base | No en Fase 1 |

## 12. Suposiciones

- S1. Un negocio = una tablet en Fase 1 (sin sincronización entre dispositivos).
- S2. Sin facturación fiscal ni punto de venta completo en el MVP; "salida por venta" registra la venta para estadísticas, pero no emite comprobantes.
- S3. Un producto tiene una sola unidad de medida en Fase 1; ventas por caja/unidad y variantes llegan con el módulo de ferretería (Fase 4).
- S4. Los reportes se generan en el dispositivo y se comparten con el menú del sistema (correo, WhatsApp, guardar en archivos).

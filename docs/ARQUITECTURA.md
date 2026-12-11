# Arquitectura — Inventario para pymes (Android)

> Estado: **v0.2 aprobada** (2026-12-10). David confirmó las recomendaciones D1–D12 y definió D13 (`com.ccjd.inventario`, 2026-12-11). Reenfocada en un núcleo sencillo: estructura modular, motor de cálculo, entradas y salidas, registro por código, validación de datos y sincronización entre tablets por WLAN.
> **[CONFIRMAR]** = decisión que David debe aprobar. **[SUPOSICIÓN]** = hipótesis para poder avanzar.

## 1. Alcance del núcleo (primera entrega)

| Incluido | Fuera por ahora (fases posteriores, ver [ROADMAP.md](../ROADMAP.md)) |
|---|---|
| Estructura modular con dependencias separadas | Escaneo con cámara |
| Motor de cálculo (stock, valorización, márgenes) | Reportes y exportación PDF/Excel |
| Registro de productos por código, con nomenclatura definida | Respaldo a SD |
| Entradas, salidas y ajustes con historial | Estadísticas, alertas, auditoría |
| Validación y seguridad de datos que entran y salen | Usuarios y roles |
| Sincronización entre tablets por WLAN (peer to peer) | Módulos por tipo de negocio |

## 2. Restricciones

| Restricción | Impacto |
|---|---|
| Sin Internet | Sin servidor central. Cada tablet tiene su base completa; se sincronizan entre ellas en la red local. |
| Tablets económicas | Librerías ligeras, consultas indexadas, cálculos incrementales. |
| Historial completo | El stock se deriva de un **libro de movimientos** que solo crece. |
| Varias tablets por negocio (P2P) | IDs globales (UUID), movimientos inmutables y fusión sin conflictos. |
| Kotlin, Compose, Room | Confirmado por David. |

## 3. Estructura modular

Capas: **UI → dominio → datos**, con MVVM y flujo unidireccional. Cada caja es un módulo Gradle.

```
                       ┌──────────┐
                       │   :app   │  Activity, navegación, DI raíz
                       └────┬─────┘
          ┌─────────────────┼──────────────────┐
   ┌──────▼──────┐  ┌───────▼───────┐  ┌───────▼──────┐
   │:feature:    │  │:feature:      │  │:feature:     │
   │ catalog     │  │ movements     │  │ sync         │
   └──────┬──────┘  └───────┬───────┘  └───────┬──────┘
          └─────────────────┼──────────────────┘
                     ┌──────▼──────┐
                     │ :core:domain│  casos de uso
                     └──┬───────┬──┘
           ┌────────────┘       └─────────────┐
   ┌───────▼───────┐                  ┌───────▼───────┐
   │ :core:engine  │                  │  :core:data   │  repositorios
   │ (Kotlin puro) │                  └──┬─────────┬──┘
   └───────┬───────┘          ┌──────────┘         └─────────┐
           │          ┌───────▼────────┐            ┌────────▼───────┐
           │          │ :core:database │            │ :core:sync     │
           │          │ (Room)         │            │ (red local)    │
           │          └───────┬────────┘            └────────┬───────┘
           └──────────────────┴───────────┬──────────────────┘
                     ┌────────────────────▼───────────────────┐
                     │ :core:model  ·  :core:validation        │  Kotlin puro
                     └─────────────────────────────────────────┘
                     :core:ui (tema, componentes, formatos y mensajes) lo usan los :feature
```

| Módulo | Responsabilidad | Depende de | Android |
|---|---|---|---|
| `:core:model` | Tipos de dominio: `Product`, `Movement`, `ProductCode`, `Quantity`, `Money`, `DeviceId` | — | No |
| `:core:validation` | Reglas de validación de entrada y salida (sección 7) | model | No |
| `:core:engine` | Motor de cálculo (sección 5) | model | No |
| `:core:database` | Room: entidades, DAO, migraciones, restricciones SQL | model | Sí |
| `:core:sync` | Descubrimiento, emparejamiento, transporte cifrado, protocolo (sección 6) | model, validation | Sí |
| `:core:data` | Implementa los repositorios del dominio; única fuente de verdad; aplica movimientos recibidos | domain, database, sync, engine, validation | Sí |
| `:core:domain` | Casos de uso (`RegisterProduct`, `RegisterMovement`, `SyncWithPeer`) e interfaces de repositorio | model, engine, validation | No |
| `:core:ui` | Tema Material 3, componentes táctiles, formato de importes y cantidades, mensajes de error en español | domain | Sí |
| `:feature:setup` | Configuración inicial del negocio y la tablet | domain, ui | Sí |
| `:feature:catalog` | Productos (alta, edición, búsqueda, ficha, conteo físico), categorías y resumen del inventario | domain, ui | Sí |
| `:feature:movements` | Entradas, salidas, ajustes, historial | domain, ui | Sí |
| `:feature:sync` | Emparejar tablets y sincronizar | domain, ui | Sí |
| `:app` | Ensambla todo | feature:* | Sí |

**Inversión de dependencias (ajuste de la Fase 0):** `:core:domain` define las interfaces de repositorio y es Kotlin puro; `:core:data` (Android) las implementa y depende de `:core:domain`, no al revés. Un módulo Kotlin puro no puede depender de un módulo Android, y así el dominio se prueba sin emulador. El diagrama de arriba muestra las capas; la dependencia real va de `data` hacia `domain`. `:app` une las implementaciones con Hilt.

**Reglas de dependencia** (se verifican en CI):

1. Las dependencias solo apuntan hacia abajo. Un `feature` nunca depende de otro `feature`.
2. `model`, `validation` y `engine` son **Kotlin puro**: se prueban con JUnit sin emulador y son la parte más estable.
3. Room y la red quedan encerrados en `database` y `sync`; ningún `feature` los ve directamente.
4. Un módulo nuevo (por ejemplo `:feature:reports`) se añade sin tocar los existentes, salvo registrarlo en `:app`.

## 4. Modelo de datos

### Principios

1. **Movimientos inmutables.** Nunca se editan ni borran. Un error se corrige con un movimiento compensatorio.
2. **IDs globales.** UUID para filas; además, cada tablet tiene un `device_id` y numera sus movimientos con una **secuencia propia** (`device_seq`). Así dos tablets nunca generan el mismo ID y la sincronización sabe exactamente qué falta.
3. **Stock derivado.** `stock = suma de cantidades` de los movimientos del producto. `product_stock` es una caché que el motor recalcula; no se replica.
4. **Enteros, no decimales flotantes.** Dinero en centavos; cantidades en milésimas (1,5 kg = 1500).
5. **Fotografía de costos.** Cada entrada guarda su costo unitario; cada salida, su precio unitario. El motor calcula el costo promedio a partir de ellas.

### Tablas

```
device
  id              TEXT PK (UUID)            -- una fila por tablet conocida
  letter          TEXT NOT NULL UNIQUE      -- A..Z, se usa en los códigos (sección 8)
  name            TEXT NOT NULL             -- "Caja 1", "Bodega"
  is_self         INTEGER NOT NULL          -- 1 = esta tablet
  paired_at       INTEGER NOT NULL

category
  id              TEXT PK (UUID)
  prefix          TEXT NOT NULL UNIQUE      -- 3 letras, p. ej. BEB (sección 8)
  name            TEXT NOT NULL
  updated_at      INTEGER NOT NULL          -- para fusión (sección 6)
  updated_by      TEXT NOT NULL → device.id

product
  id              TEXT PK (UUID)
  code            TEXT NOT NULL UNIQUE      -- código interno, p. ej. BEB-A0042-7
  barcode         TEXT UNIQUE NULL          -- EAN/UPC del fabricante o interno
  name            TEXT NOT NULL
  category_id     TEXT NOT NULL → category.id
  unit            TEXT NOT NULL             -- UND | KG | G | LT | ML | MT | CJA
  sale_price      INTEGER NOT NULL          -- centavos
  min_stock       INTEGER NOT NULL DEFAULT 0
  archived        INTEGER NOT NULL DEFAULT 0
  created_at      INTEGER NOT NULL
  updated_at      INTEGER NOT NULL
  updated_by      TEXT NOT NULL → device.id
  CHECK (sale_price >= 0), CHECK (min_stock >= 0)

movement                                   -- se replica entre tablets
  id              TEXT PK (UUID)
  device_id       TEXT NOT NULL → device.id
  device_seq      INTEGER NOT NULL          -- 1, 2, 3… por tablet
  product_id      TEXT NOT NULL → product.id
  type            TEXT NOT NULL             -- IN | OUT | ADJ
  reason          TEXT NOT NULL             -- PURCHASE, RETURN, SALE, LOSS, COUNT, CORRECTION
  quantity        INTEGER NOT NULL          -- delta con signo, milésimas
  unit_cost       INTEGER NULL              -- obligatorio en IN
  unit_price      INTEGER NULL              -- obligatorio en OUT por venta
  note            TEXT NULL
  occurred_at     INTEGER NOT NULL          -- fecha y hora local (epoch ms)
  prev_hash       TEXT NOT NULL             -- hash del movimiento anterior de la misma tablet
  hash            TEXT NOT NULL             -- SHA-256 de este movimiento (sección 7)
  corrects_id     TEXT NULL UNIQUE          -- movimiento que corrige (motivo CORRECTION); v2
  user_id         TEXT NULL                 -- fase de usuarios
  UNIQUE (device_id, device_seq)
  CHECK (quantity <> 0)
  CHECK ((type = 'IN'  AND quantity > 0) OR (type = 'OUT' AND quantity < 0) OR type = 'ADJ')

product_stock                              -- caché local, no se replica
  product_id      TEXT PK → product.id
  quantity        INTEGER NOT NULL
  avg_cost        INTEGER NOT NULL          -- costo promedio ponderado, centavos
  last_movement_at INTEGER NOT NULL

sync_state                                 -- qué se ha recibido de cada tablet
  device_id       TEXT PK → device.id
  max_seq         INTEGER NOT NULL
  last_sync_at    INTEGER NOT NULL

code_sequence                              -- contadores locales: CODE:<prefijo>-<letra> y EAN:<letra>
  prefix          TEXT PK                   -- clave del contador
  next_value      INTEGER NOT NULL

app_setting
  key TEXT PK, value TEXT NOT NULL         -- nombre del negocio, moneda, permitir stock negativo…
```

Cambio respecto a v0.1: se quitan `stock_after` y `current_stock` de los datos replicados, porque con varias tablets el orden de llegada de los movimientos varía; el saldo lo calcula el motor.

**Implementación (Fase 1, esquema v2):** Room no permite declarar `CHECK`, así que las restricciones marcadas arriba se imponen con *triggers* SQLite (`DatabaseIntegrity`): reglas de tipo, motivo, signo, importes y longitud de hash al insertar un movimiento; movimientos imposibles de actualizar o borrar; precio y mínimo no negativos, unidad conocida y código interno inmutable en productos; prefijo de 3 letras e inmutable en categorías.

## 5. Motor de cálculo (`:core:engine`)

Kotlin puro, sin base de datos ni Android: recibe datos, devuelve resultados. Determinista y 100 % cubierto por pruebas unitarias.

| Función | Entrada | Salida |
|---|---|---|
| `stockOf(movements)` | Movimientos de un producto | Cantidad actual |
| `applyMovement(state, movement)` | Estado actual + 1 movimiento | Nuevo estado (cálculo incremental, sin releer todo) |
| `averageCost(state, movement)` | Estado + entrada | Nuevo costo promedio ponderado |
| `inventoryValue(states)` | Estados de productos | Valor a costo y a precio de venta |
| `margin(price, cost)` | Precio y costo | Margen absoluto y porcentual |
| `adjustmentFor(counted, current)` | Conteo físico y stock | Movimiento ADJ con la diferencia |
| `checkAvailability(state, qty, policy)` | Estado + salida | OK o `StockInsuficiente` |
| `belowMinimum(states)` | Estados | Productos bajo mínimo / agotados |
| `convert(qty, from, to)` | Cantidad y unidades | Cantidad convertida (kg↔g, lt↔ml) |

**Método de valorización [CONFIRMAR]:**

| Método | Ventaja | Desventaja | Decisión |
|---|---|---|---|
| **Costo promedio ponderado** | Simple, un solo número por producto, no depende del orden exacto de llegada (bueno para P2P) | Menos preciso si los costos cambian mucho | ✅ Recomendado |
| PEPS / FIFO | Refleja el costo real de cada lote | Requiere lotes y orden estricto; complica la sincronización | Fase posterior si se necesita |
| Último costo | Trivial | Distorsiona márgenes | ❌ |

Redondeo: aritmética entera con redondeo *half-even* (bancario) solo al final de cada operación.

## 6. Sincronización peer to peer por WLAN

### Viabilidad

**Es viable** sin Internet. Opciones evaluadas:

| Opción | Cómo funciona | Ventaja | Desventaja | Decisión |
|---|---|---|---|---|
| **Misma red Wi‑Fi local + NSD (mDNS) + servidor HTTP embebido** | Las tablets se conectan al mismo router (no necesita Internet). Cada una anuncia un servicio `_inventario._tcp` con `NsdManager` y expone un pequeño servidor (Ktor CIO). | Simple, estable, APIs estándar de Android, sin Google Play Services, depurable | Requiere un router o punto de acceso (puede ser un router barato sin Internet o el *hotspot* de un teléfono) | ✅ **Recomendada** |
| Wi‑Fi Direct (`WifiP2pManager`) | Conexión directa tablet a tablet, sin router | No necesita router | Comportamiento inconsistente entre fabricantes, una tablet hace de "dueño de grupo", permisos extra en Android 13+ | Plan B, fase posterior |
| Google Nearby Connections | Biblioteca de Google sobre Bluetooth + Wi‑Fi | Descubre y conecta sola | Depende de Play Services; no todas las tablets económicas lo tienen | ❌ |
| Bluetooth | — | Sin router | Lento para catálogos grandes | ❌ |

**[SUPOSICIÓN]** El negocio tiene (o puede tener) un router Wi‑Fi local, aunque no tenga Internet.

### Modelo de sincronización (la parte sencilla)

Como los movimientos **solo se añaden** y tienen ID global, fusionar dos tablets es una **unión de conjuntos**: nunca hay conflicto en movimientos.

```
Tablet A                                   Tablet B
  │── 1. HELLO {device_id, versión, firma} ──▶│
  │◀─ 2. mi vector {A:120, B:87, C:40} ───────│   (máximo device_seq recibido de cada tablet)
  │── 3. te faltan A:88..120 + catálogo ─────▶│
  │◀─ 4. me faltan B:61..87 ──────────────────│
  │   5. cada lado valida, guarda en una transacción y recalcula stock de los productos tocados
```

- **Movimientos:** se envían los que el otro no tiene según el vector `device_id → max_seq`. Idempotente: recibir dos veces no duplica (`UNIQUE(device_id, device_seq)`).
- **Catálogo (productos, categorías):** sí puede haber conflicto si dos tablets editan el mismo producto. Regla: **gana la edición más reciente** (`updated_at`, desempate por `device_id`). Los códigos nunca chocan gracias a la letra de tablet (sección 8).
- **Stock negativo tras fusionar:** si dos tablets vendieron la última unidad a la vez, el stock queda en −1. No se rechaza (ya ocurrió físicamente): se marca el producto para revisión y se corrige con un ajuste.
- **Relojes:** se usa la hora de cada tablet solo para mostrar y para "gana el más reciente". Si una tablet tiene la hora muy desfasada (> 5 min respecto a la otra), se avisa al sincronizar.

### Seguridad de la sincronización

1. **Emparejamiento por QR:** la primera tablet crea el "negocio" y genera una **clave secreta de 256 bits**. Para unir otra tablet, se escanea un QR que contiene `{business_id, clave, letra asignada}`. Sin ese QR una tablet no puede sincronizar.
2. La clave se guarda en el **Android Keystore** (no en la base de datos).
3. **Autenticación mutua:** reto‑respuesta con HMAC‑SHA256 usando la clave compartida al iniciar la sesión.
4. **Cifrado del contenido:** cada lote viaja cifrado con **AES‑256‑GCM** (cifra y detecta alteraciones). Así no hace falta montar certificados TLS en la red local.
5. Solo se aceptan conexiones de la subred local; el servidor escucha únicamente mientras la pantalla de sincronización está abierta o durante la sincronización automática.
6. Todo lo recibido pasa por la **validación de entrada** (sección 7) antes de tocar la base.

**Decisiones [CONFIRMAR]:** sincronización manual (botón) en la primera versión y automática cada N minutos después.

## 7. Validación y seguridad de datos

Tres puntos de control: lo que escribe el usuario, lo que llega de otra tablet o archivo, y lo que sale de la app.

### 7.1 Entrada desde la interfaz

Reglas en `:core:validation`, reutilizadas por la UI (mensajes inmediatos) y por el dominio (barrera final):

| Campo | Regla |
|---|---|
| Código interno | Formato de la sección 8 y dígito verificador correcto; único |
| Código de barras | Solo dígitos; longitud 8, 12, 13 o 14; dígito verificador GS1 válido; único |
| Nombre | 2–80 caracteres, sin caracteres de control, espacios recortados y normalizados (Unicode NFC) |
| Cantidad | > 0 al capturar (el signo lo pone el tipo); máximo configurable; decimales solo si la unidad lo permite (KG, LT, MT) |
| Precio / costo | ≥ 0; máximo configurable; dos decimales |
| Nota | ≤ 200 caracteres |
| Salida | No deja stock negativo salvo que el ajuste lo permita |

Errores tipados (`ValidationError.InvalidCheckDigit`, `.DuplicateCode`, …) en lugar de texto, para que la UI muestre mensajes en español.

### 7.2 Integridad en la base

- Restricciones SQL (`UNIQUE`, `FOREIGN KEY` y *triggers* que hacen de `CHECK`) como segunda barrera, aunque la app valide antes.
- Los movimientos son **inmutables también en la base**: un *trigger* rechaza cualquier `UPDATE` o `DELETE`.
- Todo cambio de stock en **una sola transacción** (movimiento + caché).
- **Cadena de hashes por tablet:** cada movimiento guarda `hash = SHA-256(campos + prev_hash)`. Si alguien modifica o borra un movimiento directamente en la base, la cadena se rompe y la app lo detecta (verificación al abrir y al sincronizar). Los campos se serializan como `longitud:valor;` para que una nota no pueda hacerse pasar por otro campo; el primer movimiento de cada tablet usa 64 ceros como `prev_hash`.

### 7.3 Datos que llegan (sincronización, importación, restauración)

- Versión de protocolo/esquema obligatoria; si no coincide, se rechaza con mensaje claro.
- Autenticación y descifrado AES‑GCM correctos (si falla, se descarta todo el lote).
- Cada registro pasa por las mismas reglas de 7.1 y se verifica su hash y su encadenamiento.
- Límites de tamaño por lote y por registro (evita bloquear una tablet con un envío gigante).
- Se aplica todo o nada (transacción). Los rechazos se guardan en un registro local de sincronización.

### 7.4 Datos que salen (exportaciones futuras, respaldos, sincronización)

- Exportaciones CSV/Excel: neutralizar **inyección de fórmulas** (celdas que empiezan por `=`, `+`, `-`, `@` se prefijan con `'`).
- Respaldos: cifrados con la clave del negocio **[CONFIRMAR]**, para que una SD perdida no exponga los datos.
- No se escriben datos del negocio en los registros (logs) de Android.

## 8. Nomenclatura de códigos de producto

Cada producto tiene **dos identificadores distintos**:

- **Código interno** (`code`): lo genera la app, siempre existe, legible por personas, impreso en etiquetas y estantes.
- **Código de barras** (`barcode`): el del fabricante (EAN‑13, UPC‑A…) si lo trae, o uno interno generado para productos sin código (a granel, artesanales).

### 8.1 Código interno: alternativas

| Opción | Ejemplo | Ventaja | Desventaja |
|---|---|---|---|
| A. Secuencial puro | `000042` | Simplísimo | No dice nada; dos tablets generan el mismo número |
| B. Jerárquico por categoría y subcategoría | `BEB-GAS-0042` | Muy legible | Si el producto cambia de categoría el código "miente" o hay que cambiarlo; largo |
| C. Atributos en el código (marca, tamaño) | `BEB-COCA-600ML` | Autoexplicativo | Inconsistente, se rompe con variantes, difícil de mantener |
| **D. Prefijo de categoría + letra de tablet + secuencia + verificador** | `BEB-A0042-7` | Legible, corto, **sin choques entre tablets**, detecta errores de digitación | Hay que asignar letra a cada tablet (se hace al emparejar) |

**Recomendación [CONFIRMAR]: opción D.**

```
BEB - A 0042 - 7
 │    │  │     └─ dígito verificador (Luhn mod 36 sobre "BEBA0042")
 │    │  └─────── secuencia de 4 dígitos por prefijo y tablet (0001–9999)
 │    └────────── letra de la tablet que lo creó (A–Z)
 └─────────────── prefijo de categoría, 3 letras
```

Reglas:

1. Solo mayúsculas A–Z y dígitos 0–9; guiones como separador visual (se aceptan con o sin guiones al buscar).
2. El prefijo se fija **al crear** el producto y **no cambia** si después se recategoriza: el código es identidad, no clasificación.
3. Un código nunca se reutiliza, aunque el producto se archive.
4. Capacidad: 9 999 productos por categoría y tablet; si se agota, la secuencia pasa a 5 dígitos sin romper los existentes.
5. Al escribir un código a mano, el verificador detecta casi todos los errores de un carácter y de caracteres intercambiados.

Prefijos sugeridos (editables por el negocio):

| Prefijo | Categoría | Prefijo | Categoría |
|---|---|---|---|
| ABA | Abarrotes | FER | Ferretería general |
| BEB | Bebidas | ELE | Eléctrico |
| LAC | Lácteos | PLO | Plomería |
| CAR | Carnes y embutidos | PIN | Pinturas |
| FRU | Frutas y verduras | HER | Herramientas |
| LIM | Limpieza | TOR | Tornillería |
| HIG | Higiene personal | CON | Construcción |
| SNK | Snacks y golosinas | VAR | Varios |

### 8.2 Código de barras interno (productos sin código del fabricante)

**Recomendación [CONFIRMAR]:** EAN‑13 del rango GS1 de **circulación restringida** (prefijo `2`), reservado para uso interno en tiendas:

```
2 0 D NNNNNNNNN C
│ │ │     │     └─ dígito verificador EAN-13
│ │ │     └─────── secuencia de 9 dígitos
│ │ └───────────── número de tablet (0–9)
│ └─────────────── 0 = producto fijo (no de peso variable)
└───────────────── circulación restringida GS1
```

Así se pueden imprimir etiquetas escaneables más adelante. **[SUPOSICIÓN]** Algunos países usan los prefijos `21`–`29` para balanzas de peso variable; por eso se reserva `20`. Confirmar con la normativa local si se usarán balanzas.

### 8.3 Convenciones de nombres en el código fuente

| Elemento | Convención | Ejemplo |
|---|---|---|
| Paquete base | `com.ccjd.inventario` (D13); cada módulo usa `<base>.<capa>.<nombre>` | `com.ccjd.inventario.core.engine` |
| Módulos Gradle | `:capa:nombre` en minúsculas | `:core:engine`, `:feature:movements` |
| Clases | Inglés, PascalCase, sufijo por rol | `ProductRepository`, `RegisterMovementUseCase`, `MovementsViewModel` |
| Tablas y columnas | Inglés, snake_case, singular | `movement.device_seq` |
| Textos de UI | Español, en `strings.xml` | `movement_type_in` = "Entrada" |
| Ramas | `tipo/descripcion-corta` | `feat/motor-calculo`, `fix/validacion-codigo` |
| Commits | Conventional Commits | `feat(engine): costo promedio ponderado` |

## 9. Librerías

Versiones exactas: última estable al crear el proyecto, en `gradle/libs.versions.toml`.

| Necesidad | Recomendación | Alternativa |
|---|---|---|
| UI | Jetpack Compose + Material 3 (+ `material3-adaptive` para tablets) | — |
| Navegación | Navigation Compose | — |
| Base de datos | Room + KSP | SQLDelight |
| Inyección de dependencias | Hilt | Koin |
| Asincronía | Coroutines + Flow | — |
| Descubrimiento en red local | `NsdManager` (Android) | jmDNS |
| Servidor/cliente HTTP local | Ktor (servidor CIO + cliente) | NanoHTTPD + OkHttp |
| Serialización | kotlinx.serialization (JSON; CBOR si hace falta compactar) | Protobuf |
| Criptografía | `javax.crypto` (AES‑GCM, HMAC) + Android Keystore | Tink |
| Generar/leer QR de emparejamiento | ZXing core (generar) + CameraX/ML Kit (leer) | — |
| Pruebas | JUnit 5, Kotest (propiedades para el motor), Turbine, Room en memoria | — |
| Reglas de dependencia | Detekt + chequeo de grafo de módulos en CI | — |

## 10. Decisiones

| # | Decisión | Resolución | Estado |
|---|---|---|---|
| D1 | Nomenclatura del código interno | Opción D: `PPP-LNNNN-C` | ✅ Confirmada (2026-12-10) |
| D2 | Código de barras interno | EAN‑13 con prefijo `20` | ✅ Confirmada (2026-12-10) |
| D3 | Método de valorización | Costo promedio ponderado | ✅ Confirmada (2026-12-10) |
| D4 | Transporte P2P | Misma WLAN + NSD + Ktor; Wi‑Fi Direct como plan B | ✅ Confirmada (2026-12-10) |
| D5 | Seguridad P2P | Emparejamiento por QR, HMAC + AES‑256‑GCM | ✅ Confirmada (2026-12-10) |
| D6 | Conflictos de catálogo | Gana la edición más reciente | ✅ Confirmada (2026-12-10) |
| D7 | Stock negativo | Bloqueado al capturar; permitido (y marcado) si viene de una fusión | ✅ Confirmada (2026-12-10) |
| D8 | Sincronización | Manual primero; automática después | ✅ Confirmada (2026-12-10) |
| D9 | Respaldos cifrados | Sí, con la clave del negocio | ✅ Confirmada (2026-12-10) |
| D10 | Hilt para DI | Sí | ✅ Confirmada (2026-12-10) |
| D11 | `minSdk` | 26 (Android 8.0) | ✅ Confirmada (2026-12-10) |
| D12 | Idioma del código | Inglés en código; español en UI y docs | ✅ Confirmada (2026-12-10) |
| D13 | Paquete / ID de aplicación | `com.ccjd.inventario` | ✅ Confirmada (2026-12-11; antes `com.inventaux.inventory`) |

## 11. Suposiciones

- S1. Hasta 5 tablets por negocio; catálogo de hasta 10 000 productos.
- S2. Las tablets comparten una red Wi‑Fi local (router sin Internet o *hotspot*).
- S3. Mientras no haya usuarios, la tablet emparejada es la unidad de confianza: quien tenga la tablet puede operar.
- S4. Una sola moneda por negocio, sin conversión.
- S5. Un producto tiene una unidad de medida; conversiones caja/unidad llegan con los módulos por negocio.

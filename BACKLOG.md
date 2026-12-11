# Backlog

> Última actualización: 2026-12-10 (Fase 1: núcleo con productos por código, entradas y salidas). Fuente: documento de proyecto, indicaciones de David y [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md).

**Prioridad (MoSCoW):** **M** = imprescindible para cerrar la fase · **S** = debería · **C** = podría · **W** = no ahora.
**Estado:** `Pendiente` · `En curso` · `Hecho`.
**ID:** `E<épica>-<n>`.

Se trabaja de arriba hacia abajo. Al terminar una historia se actualiza su estado aquí y se anota en [CHANGELOG.md](CHANGELOG.md).

---

## Fase 0 — Fundaciones

### E0 · Proyecto y estructura modular

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E0-1 | Como desarrollador, quiero el proyecto Android creado (Kotlin, Compose, *version catalog*) para empezar a construir. | M | Hecho |
| E0-2 | Como desarrollador, quiero los módulos `:core:model`, `:core:validation`, `:core:engine`, `:core:database`, `:core:data`, `:core:domain`, `:core:ui` y `:app` con sus dependencias separadas. | M | Hecho |
| E0-3 | Como desarrollador, quiero que CI falle si un módulo rompe las reglas de dependencia (por ejemplo, `engine` importando Android). | M | Hecho |
| E0-4 | Como desarrollador, quiero CI en GitHub Actions (build, lint, pruebas) en cada *pull request*. | M | Hecho |
| E0-5 | Como desarrollador, quiero Room con esquema exportado y pruebas de migración desde el inicio. (Hecho: esquema v1 exportado y prueba que lo compara con las entidades; las pruebas de migración se añaden con la versión 2.) | M | Hecho |
| E0-6 | Como desarrollador, quiero una prueba técnica de NSD + Ktor entre dos tablets en la misma WLAN para confirmar D4. | S | Pendiente |

---

## Fase 1 — Núcleo

### E1 · Configuración del negocio y la tablet

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E1-1 | Como dueño, al abrir la app por primera vez quiero crear el negocio (nombre, moneda) y que esta tablet quede registrada con la letra A. | M | Hecho |
| E1-2 | Como dueño, quiero ponerle nombre a la tablet ("Caja 1", "Bodega"). | S | Hecho |

### E2 · Registro de productos por código

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E2-1 | Como encargado, quiero crear categorías con un prefijo de 3 letras (con una lista sugerida editable). | M | Hecho |
| E2-2 | Como encargado, quiero registrar un producto y que la app genere su código interno con el formato `PPP-LNNNN-C`. | M | Hecho |
| E2-3 | Como encargado, quiero asociar el código de barras del fabricante al producto. | M | Hecho |
| E2-4 | Como encargado, quiero que la app genere un código de barras interno (EAN‑13, prefijo 20) para productos que no traen. | S | Hecho |
| E2-5 | Como encargado, quiero buscar un producto escribiendo su código (con o sin guiones), su código de barras o su nombre. | M | Hecho |
| E2-6 | Como encargado, quiero editar nombre, categoría, unidad, precio y stock mínimo sin que cambie el código. | M | Hecho |
| E2-7 | Como encargado, quiero archivar un producto; su código nunca se reutiliza. | M | Hecho |
| E2-8 | Como encargado, quiero usar un lector de códigos USB/Bluetooth (actúa como teclado) para buscar más rápido. | C | Hecho |

### E3 · Motor de cálculo

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E3-1 | Como desarrollador, quiero el cálculo de stock a partir de movimientos, completo e incremental, con pruebas. | M | Hecho |
| E3-2 | Como dueño, quiero que el costo de cada producto se calcule por costo promedio ponderado. | M | Hecho |
| E3-3 | Como dueño, quiero ver el valor del inventario a costo y a precio de venta, y el margen por producto. | M | Hecho |
| E3-4 | Como encargado, quiero ingresar un conteo físico y que el motor genere el ajuste por la diferencia. | M | Hecho |
| E3-5 | Como dueño, quiero ver qué productos están agotados o bajo su mínimo. | S | Hecho |
| E3-6 | Como desarrollador, quiero conversión entre unidades compatibles (kg↔g, lt↔ml). | S | Hecho |
| E3-7 | Como desarrollador, quiero pruebas de propiedades (por ejemplo, el orden de llegada de los movimientos no cambia el stock final). | S | Hecho |

### E4 · Entradas y salidas

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E4-1 | Como encargado, quiero registrar una entrada (compra, devolución) con cantidad y costo unitario. | M | Hecho |
| E4-2 | Como encargado, quiero registrar una salida (venta, merma, consumo) con cantidad y precio. (El consumo interno se registra como merma.) | M | Hecho |
| E4-3 | Como encargado, quiero que la app impida una salida que deje stock negativo. | M | Hecho |
| E4-4 | Como encargado, quiero corregir un movimiento equivocado con uno compensatorio, sin borrar el original. | M | Hecho |
| E4-5 | Como dueño, quiero ver el historial de movimientos con fecha, hora, producto, cantidad, tipo, motivo y tablet. | M | Hecho |
| E4-6 | Como dueño, quiero filtrar el historial por fechas, producto, tipo y tablet. | S | Hecho |
| E4-7 | Como encargado, quiero registrar varios productos en una sola operación (una compra completa). | C | Pendiente |
| E4-8 | Como encargado, quiero registrar la fecha de entrega de cada compra (lote). Ver [DISENO-LOTES](docs/DISENO-LOTES.md). | M | Hecho |
| E4-9 | Como encargado, quiero trasladar mercancía del almacén a exhibición y devolverla. | M | Hecho |
| E4-10 | Como encargado, quiero que las salidas descuenten de exhibición, del lote más antiguo. | M | Hecho |
| E3-6 | Como dueño, quiero ver por producto y lote lo que hay en almacén y en exhibición. | M | Hecho |
| E4-11 | Como vendedor, quiero cobrar una venta de varios productos con un carrito que calcula subtotales, total y vuelto, y que registra todas las salidas juntas. | M | Hecho |

### E5 · Validación y seguridad de datos

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E5-1 | Como desarrollador, quiero el módulo `:core:validation` con reglas para códigos, códigos de barras (verificador GS1), nombres, cantidades y precios. | M | Hecho |
| E5-2 | Como encargado, quiero mensajes claros en español cuando un dato es inválido, antes de guardar. | M | Hecho |
| E5-3 | Como desarrollador, quiero restricciones SQL (`CHECK`, `UNIQUE`, claves foráneas) como segunda barrera. | M | Hecho |
| E5-4 | Como dueño, quiero que cada movimiento quede encadenado por hash para detectar si alguien lo altera. | M | Hecho |
| E5-5 | Como dueño, quiero que la app verifique la cadena al abrir y me avise si encuentra alteraciones. | S | Hecho |
| E5-6 | Como desarrollador, quiero que ningún dato del negocio se escriba en los logs de Android. | S | Hecho |

---

## Fase 2 — Sincronización entre tablets (WLAN)

### E6 · Sincronización peer to peer

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E6-1 | Como dueño, quiero unir una tablet nueva al negocio escaneando un QR desde la primera, y que reciba su letra. | M | Pendiente |
| E6-2 | Como encargado, quiero ver las tablets del negocio que están en la misma red Wi‑Fi. | M | Pendiente |
| E6-3 | Como encargado, quiero sincronizar con un botón y que cada tablet reciba los movimientos que le faltan. | M | Pendiente |
| E6-4 | Como dueño, quiero que los cambios de catálogo se fusionen con la regla "gana la edición más reciente". | M | Pendiente |
| E6-5 | Como dueño, quiero que la comunicación esté autenticada y cifrada (HMAC + AES‑GCM) y que la clave quede en el Keystore. | M | Pendiente |
| E6-6 | Como dueño, quiero que todo lo recibido se valide (versión, hash, reglas) y se aplique todo o nada. | M | Pendiente |
| E6-7 | Como dueño, quiero que un producto con stock negativo tras sincronizar quede marcado para revisión. | M | Pendiente |
| E6-8 | Como encargado, quiero un aviso si la hora de una tablet está desfasada. | S | Pendiente |
| E6-9 | Como dueño, quiero ver un registro de sincronizaciones (cuándo, con quién, cuántos datos, rechazos). | S | Pendiente |
| E6-10 | Como encargado, quiero sincronización automática cada N minutos cuando las tablets están en la misma red. | C | Pendiente |
| E6-11 | Como dueño, quiero poder retirar una tablet perdida del negocio (rotar la clave). | S | Pendiente |
| E6-12 | Como encargado, quiero sincronizar sin router usando Wi‑Fi Direct. | W | Pendiente |

---

## Fase 3 — Operación diaria

### E7 · Escaneo con cámara

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E7-1 | Como encargado, quiero escanear un código de barras con la cámara y ver el producto. | M | Pendiente |
| E7-2 | Si el código no existe, quiero registrarlo con el código ya llenado. | M | Pendiente |
| E7-3 | Quiero un modo rápido: escanear, cantidad, confirmar, siguiente. | M | Pendiente |

### E8 · Reportes y exportación

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E8-1 | Reportes de inventario actual, entradas, salidas, agotados y bajo mínimo. | M | Pendiente |
| E8-2 | Exportar reportes a PDF y Excel, con protección contra inyección de fórmulas. | M | Pendiente |
| E8-3 | Compartir el archivo exportado. | M | Pendiente |

### E9 · Respaldo

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E9-1 | Respaldo manual cifrado en la carpeta que elija el usuario (incluida la SD). | M | Pendiente |
| E9-2 | Restaurar un respaldo validando versión e integridad. | M | Pendiente |
| E9-3 | Respaldo automático diario con rotación. | S | Pendiente |

---

## Fase 4 — Análisis

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E10-1 | Ventas y ganancias por mes y trimestre. | M | Pendiente |
| E10-2 | Productos más y menos vendidos; rotación. | M | Pendiente |
| E10-4 | Como dueño, quiero ver cuánto tarda en venderse cada lote y cuáles no se mueven. Ver [DISENO-LOTES](docs/DISENO-LOTES.md). | M | Hecho |
| E10-3 | Comparación entre períodos y gráficos de tendencia. | S | Pendiente |
| E11-1 | Alertas de stock mínimo y productos sin movimiento. | M | Pendiente |
| E12-1 | Auditoría de cambios de catálogo y configuración (antes/después, quién, cuándo). | M | Pendiente |

## Fase 5 — Usuarios y roles

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E13-1 | Usuarios con PIN y cambio rápido de usuario. | M | Pendiente |
| E13-2 | Roles (Dueño, Administrador, Cajero, Bodega) con permisos. | M | Pendiente |
| E13-3 | Movimientos firmados por usuario; usuarios sincronizados entre tablets. | M | Pendiente |
| E13-4 | Cifrado de la base de datos. | C | Pendiente |

## Fase 6 — Módulos por tipo de negocio

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E14-1 | Infraestructura `BusinessModule` y activación desde configuración. | M | Pendiente |
| E14-2 | Pulpería: venta rápida y fiado. | M | Pendiente |
| E14-3 | Ferretería: caja/unidad y variantes. | M | Pendiente |
| E14-4 | Restaurante, taller, distribuidora: por validar. | C | Pendiente |

---

## Ideas sin priorizar

- Valorización PEPS/FIFO por lotes.
- Impresión de etiquetas con código interno y código de barras.
- Proveedores y órdenes de compra.
- Tickets en impresora térmica Bluetooth.

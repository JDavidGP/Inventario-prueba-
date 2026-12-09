# Backlog

> Última actualización: 2026-12-09. Fuente: documento de proyecto y [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md).

**Prioridad (MoSCoW):** **M** = imprescindible para cerrar la fase · **S** = debería · **C** = podría · **W** = no ahora.
**Estado:** `Pendiente` · `En curso` · `Hecho`.
**Formato de ID:** `E<épica>-<n>` (por ejemplo, `E2-3`).

Las historias se toman de arriba hacia abajo dentro de cada fase. Al terminar una, se cambia su estado aquí y se anota en [CHANGELOG.md](CHANGELOG.md).

---

## Fase 0 — Fundaciones

### E0 · Proyecto base

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E0-1 | Como desarrollador, quiero el proyecto Android creado (Kotlin, Compose, Gradle con *version catalog*) para empezar a construir. | M | Pendiente |
| E0-2 | Como desarrollador, quiero la estructura multimódulo `:app` y `:core:*` con Hilt configurado para respetar la arquitectura desde el inicio. | M | Pendiente |
| E0-3 | Como desarrollador, quiero Room configurado con esquema exportado y una prueba de migración de ejemplo para no romper datos en el futuro. | M | Pendiente |
| E0-4 | Como desarrollador, quiero CI en GitHub Actions (build, lint, pruebas) en cada *pull request*. | M | Pendiente |
| E0-5 | Como desarrollador, quiero una prueba técnica de exportación a Excel en Android (fastexcel) para confirmar la decisión D5. | M | Pendiente |
| E0-6 | Como desarrollador, quiero una prueba técnica de ML Kit empaquetado en una tablet de gama baja para confirmar la decisión D4. | S | Pendiente |
| E0-7 | Como usuario, quiero un tema visual y componentes base (botones grandes, teclado numérico) pensados para uso táctil en tablet. | S | Pendiente |

---

## Fase 1 — MVP

### E1 · Configuración inicial del negocio

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E1-1 | Como dueño, quiero ingresar el nombre del negocio y la moneda la primera vez que abro la app para que aparezcan en los reportes. | M | Pendiente |
| E1-2 | Como dueño, quiero elegir el tipo de negocio (pulpería, tienda, ferretería, distribuidora) para preparar la app a mi caso. | S | Pendiente |

### E2 · Gestión de productos

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E2-1 | Como encargado, quiero registrar un producto con nombre, código interno, código de barras, categoría, unidad, costo, precio y stock mínimo. | M | Pendiente |
| E2-2 | Como encargado, quiero editar un producto para corregir datos o actualizar precios. | M | Pendiente |
| E2-3 | Como encargado, quiero eliminar un producto; si tiene movimientos se archiva en lugar de borrarse, para no perder historial. | M | Pendiente |
| E2-4 | Como encargado, quiero crear, renombrar y eliminar categorías. | M | Pendiente |
| E2-5 | Como encargado, quiero buscar productos por nombre, código interno o código de barras y filtrar por categoría. | M | Pendiente |
| E2-6 | Como encargado, quiero ver la lista y el detalle lado a lado en la tablet (lista-detalle). | S | Pendiente |
| E2-7 | Como encargado, quiero que el código interno se genere automáticamente si no lo escribo. | S | Pendiente |
| E2-8 | Como encargado, quiero importar productos desde un archivo CSV/Excel para no cargarlos uno por uno. | C | Pendiente |
| E2-9 | Como encargado, quiero agregar una foto al producto. | W | Pendiente |

### E3 · Escaneo con cámara

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E3-1 | Como encargado, quiero escanear un código de barras con la cámara y ver el producto encontrado. | M | Pendiente |
| E3-2 | Como encargado, si el código no existe, quiero que la app me ofrezca registrar el producto con el código ya llenado. | M | Pendiente |
| E3-3 | Como encargado, quiero un modo de registro rápido: escanear, indicar cantidad, confirmar y seguir escaneando. | M | Pendiente |
| E3-4 | Como encargado, quiero usar la linterna y recibir sonido/vibración al leer un código. | S | Pendiente |
| E3-5 | Como encargado, quiero usar un lector de códigos USB/Bluetooth (que actúa como teclado) además de la cámara. | C | Pendiente |

### E4 · Movimientos de inventario

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E4-1 | Como encargado, quiero registrar una entrada (compra, devolución) y que el stock suba automáticamente. | M | Pendiente |
| E4-2 | Como encargado, quiero registrar una salida (venta, merma, consumo) y que el stock baje automáticamente. | M | Pendiente |
| E4-3 | Como encargado, quiero hacer un ajuste manual indicando el conteo real y el motivo, y que la app registre la diferencia. | M | Pendiente |
| E4-4 | Como dueño, quiero que la app impida dejar stock negativo, salvo que lo permita en configuración. | M | Pendiente |
| E4-5 | Como encargado, quiero corregir un movimiento equivocado con un movimiento compensatorio, sin borrar el original. | M | Pendiente |
| E4-6 | Como encargado, quiero registrar varios productos en una sola operación (por ejemplo, una compra completa). | S | Pendiente |

### E5 · Historial

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E5-1 | Como dueño, quiero ver todos los movimientos con fecha, hora, producto, cantidad, tipo y saldo resultante. | M | Pendiente |
| E5-2 | Como dueño, quiero filtrar el historial por fechas, producto, tipo y motivo. | M | Pendiente |
| E5-3 | Como dueño, quiero ver el historial (kárdex) de un producto desde su detalle. | M | Pendiente |
| E5-4 | Como desarrollador, quiero una verificación que recalcule el stock a partir de los movimientos y avise si hay diferencias. | S | Pendiente |

### E6 · Reportes

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E6-1 | Como dueño, quiero un reporte de inventario actual con cantidades y valor (a costo y a precio de venta). | M | Pendiente |
| E6-2 | Como dueño, quiero reportes de entradas y de salidas por rango de fechas. | M | Pendiente |
| E6-3 | Como dueño, quiero un reporte de productos agotados. | M | Pendiente |
| E6-4 | Como dueño, quiero un reporte de productos con pocas existencias (por debajo del mínimo). | M | Pendiente |
| E6-5 | Como dueño, quiero ver en la pantalla de inicio un resumen: agotados, bajo mínimo y movimientos del día. | S | Pendiente |

### E7 · Exportación

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E7-1 | Como dueño, quiero exportar cualquier reporte a PDF con el nombre del negocio y la fecha. | M | Pendiente |
| E7-2 | Como dueño, quiero exportar cualquier reporte a Excel. | M | Pendiente |
| E7-3 | Como dueño, quiero compartir el archivo exportado (correo, WhatsApp, guardar en archivos). | M | Pendiente |

### E8 · Respaldo y restauración

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E8-1 | Como dueño, quiero hacer un respaldo manual de la base de datos en la carpeta que elija (incluida la SD). | M | Pendiente |
| E8-2 | Como dueño, quiero restaurar un respaldo si cambio de tablet o pierdo datos. | M | Pendiente |
| E8-3 | Como dueño, quiero respaldos automáticos diarios que conserven las últimas copias. | S | Pendiente |

---

## Fase 2 — Estadísticas y auditoría

### E9 · Estadísticas

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E9-1 | Como dueño, quiero ver ventas y ganancias por mes y por trimestre. | M | Pendiente |
| E9-2 | Como dueño, quiero ver los productos más vendidos y los menos vendidos en un período. | M | Pendiente |
| E9-3 | Como dueño, quiero ver la rotación de inventario por producto y categoría. | M | Pendiente |
| E9-4 | Como dueño, quiero comparar un período con el anterior (mes contra mes, trimestre contra trimestre). | S | Pendiente |
| E9-5 | Como dueño, quiero ver qué productos generan más ganancia (margen × volumen). | S | Pendiente |
| E9-6 | Como dueño, quiero gráficos simples de tendencia. | S | Pendiente |
| E9-7 | Como dueño, quiero exportar las estadísticas a PDF y Excel. | S | Pendiente |

### E10 · Alertas

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E10-1 | Como dueño, quiero una alerta cuando un producto baja del stock mínimo. | M | Pendiente |
| E10-2 | Como dueño, quiero ver los productos sin movimiento en los últimos N días. | S | Pendiente |
| E10-3 | Como dueño, quiero una estimación de cuándo se agotará un producto según su ritmo de salida. | C | Pendiente |

### E11 · Auditoría

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E11-1 | Como dueño, quiero que quede registrado cada cambio a productos y configuración (qué cambió, antes y después, fecha y hora). | M | Pendiente |
| E11-2 | Como dueño, quiero consultar y filtrar el registro de auditoría. | M | Pendiente |

---

## Fase 3 — Usuarios y roles

### E12 · Usuarios y permisos

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E12-1 | Como dueño, quiero crear usuarios con nombre y PIN. | M | Pendiente |
| E12-2 | Como dueño, quiero asignar roles (Dueño, Administrador, Cajero, Bodega) con permisos predefinidos. | M | Pendiente |
| E12-3 | Como usuario, quiero entrar con mi PIN y cambiar de usuario rápidamente en la misma tablet. | M | Pendiente |
| E12-4 | Como dueño, quiero que cada movimiento y cambio quede asociado al usuario que lo hizo. | M | Pendiente |
| E12-5 | Como dueño, quiero personalizar los permisos de un rol. | S | Pendiente |
| E12-6 | Como dueño, quiero proteger con PIN las acciones sensibles (ajustes, borrar, restaurar respaldo). | S | Pendiente |
| E12-7 | Como dueño, quiero cifrar la base de datos. | C | Pendiente |

---

## Fase 4 — Módulos especializados

### E13 · Infraestructura de módulos

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E13-1 | Como desarrollador, quiero la interfaz `BusinessModule` y el registro de módulos para añadir sectores sin tocar el núcleo. | M | Pendiente |
| E13-2 | Como dueño, quiero activar o desactivar módulos desde configuración. | M | Pendiente |

### E14 · Módulo Pulpería

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E14-1 | Como cajero, quiero una pantalla de venta rápida con productos frecuentes. | M | Pendiente |
| E14-2 | Como dueño, quiero registrar ventas al fiado por cliente y sus abonos. | M | Pendiente |

### E15 · Módulo Ferretería

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E15-1 | Como encargado, quiero vender por caja o por unidad con conversión automática. | M | Pendiente |
| E15-2 | Como encargado, quiero manejar variantes (medida, color) de un mismo producto. | M | Pendiente |

### E16 · Otros módulos (por validar)

| ID | Historia | Prioridad | Estado |
|---|---|---|---|
| E16-1 | Restaurante: ingredientes, recetas y descuento automático de materia prima. | C | Pendiente |
| E16-2 | Taller: repuestos, servicios e historial de clientes. | C | Pendiente |
| E16-3 | Distribuidora: definir necesidades específicas (rutas, clientes, listas de precios). | C | Pendiente |

---

## Ideas sin priorizar

- Sincronización opcional entre varias tablets del mismo negocio (requiere red; contradice el offline estricto).
- Impresión de etiquetas con código de barras.
- Proveedores y órdenes de compra.
- Impresión de tickets en impresora térmica Bluetooth.

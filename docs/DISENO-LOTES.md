# Diseño: almacén, exhibición y seguimiento por lote

> Estado: implementado en la rama del PR 4 (2026-12-10), pedido por David tras probar la beta 1. Decisiones de David: las fechas van **por cada entrega (lote)**; las ventas salen del lote más antiguo; no hacen falta más ubicaciones que almacén y exhibición; "se vende desde almacén" es una opción por producto. Objetivo del negocio: vender lo antiguo que no rindió para dar lugar a producto nuevo y distinto.

## 1. Qué se quiere

Separar la información de cada producto para saber qué se vende y qué no:

- Cantidad en **almacén** (guardada).
- Cantidad en **exhibición** (a la venta).
- Cantidad de **salida** (vendida o merma).
- **Fecha de entrega** de cada compra.
- **Desde cuándo se exhibe** esa mercancía.
- **Cuándo se agotó**.

## 2. Modelo

**Lote.** Cada entrada (compra) crea un lote. El identificador del lote es el del movimiento de entrada, así que es el mismo en todas las tablets al sincronizar.

| Dato del lote | Origen |
|---|---|
| Cantidad recibida y costo unitario | La entrada que lo creó. |
| Fecha de entrega | Campo de la entrada, editable; por defecto hoy. |
| En exhibición desde | Fecha del primer traslado del lote a exhibición. |
| Agotado el | Fecha del último movimiento que dejó el lote en cero. |
| Almacén, exhibición, vendido, merma | Se calculan reproduciendo los movimientos. |

Las fechas "exhibido desde" y "agotado" **no se guardan**: se derivan de los movimientos, igual que el stock. Así no se pueden contradecir con el historial.

**Ubicación.** Cada lote tiene cantidad en `ALMACEN` y en `EXHIBICION`. El stock del producto es la suma de todos sus lotes y ubicaciones; el motor de cálculo actual sigue valiendo para el total y el costo promedio.

**Movimientos nuevos** (se suman a entrada, salida, ajuste y corrección):

| Tipo | Efecto |
|---|---|
| `TRASLADO` a exhibición | Mueve cantidad de almacén a exhibición, de un lote. |
| `TRASLADO` a almacén | Devuelve cantidad de exhibición a almacén. |

El traslado no cambia el total del producto ni el costo promedio.

**Reglas.**
- Una salida (venta o merma) descuenta de **exhibición**, del lote más antiguo primero (PEPS). Si abarca varios lotes, se registra un movimiento por lote dentro de una sola operación atómica.
- Un traslado no puede mover más de lo que hay en el origen. Una salida no puede superar lo que hay en exhibición.
- El conteo físico se hace por ubicación y ajusta el lote correspondiente.
- La corrección sigue siendo un movimiento compensatorio, una sola vez, y no puede corregirse a sí misma.
- Todo entra en la cadena de hashes y en el orden canónico, así que la asignación PEPS da el mismo resultado en todas las tablets.

## 3. Seguimiento (pantalla "Rotación")

Por producto y por lote:

- Recibido, en almacén, en exhibición, vendido, merma.
- Días en almacén antes de exhibirse, días en exhibición y días hasta agotarse.
- Ventas por día en exhibición y porcentaje vendido.

Listas:
- **Se venden:** lotes agotados, de más rápido a más lento.
- **No se mueven:** lotes en exhibición hace N días (N configurable, por defecto 30) con menos de un umbral de ventas, y lotes que siguen en almacén sin exhibirse.

## 4. Datos y migración

- Room v3: columnas `lot_id`, `location` y `occurred_on` (fecha de entrega) en `movement`; tipo `TRANSFER`; nuevos triggers de integridad.
- Migración 2→3: cada entrada existente pasa a ser un lote; las salidas existentes se asignan PEPS; todo el stock actual queda en **exhibición** para no bloquear las ventas ya registradas.
- Se versiona el esquema `3.json` y se prueba la migración con datos.
- La sincronización (Fase 2) ya queda preparada: el lote se identifica por el movimiento de entrada.

## 5. Pantallas

- **Registrar entrada:** se añade la fecha de entrega.
- **Registrar → Trasladar:** producto, lote, cantidad y sentido (a exhibición o a almacén).
- **Detalle de producto:** almacén, exhibición y lotes con sus fechas.
- **Registrar salida:** sale de exhibición; si no alcanza, avisa cuánto falta y ofrece trasladar.
- **Rotación:** la pantalla de la sección 3, en el menú.

## 6. Historias

| ID | Historia | Prioridad |
|---|---|---|
| E4-8 | Como encargado, quiero registrar la fecha de entrega de cada compra (lote). | M |
| E4-9 | Como encargado, quiero trasladar mercancía del almacén a exhibición y devolverla. | M |
| E4-10 | Como encargado, quiero que las salidas descuenten de exhibición, del lote más antiguo. | M |
| E3-6 | Como dueño, quiero ver por producto y lote lo que hay en almacén y en exhibición. | M |
| E10-4 | Como dueño, quiero ver cuánto tarda en venderse cada lote y cuáles no se mueven. | M |

## 7. Decisiones (antes preguntas abiertas)

1. Las salidas descuentan del lote más antiguo (PEPS). Decidido.
2. Solo hay dos ubicaciones: almacén y exhibición. Decidido.
3. Un producto puede marcarse "se vende directo del almacén" (opción por producto). Decidido.

## 8. Cómo se usa para decidir qué liquidar

La pantalla Rotación (Resumen → Ver rotación) separa lo que no se mueve de lo que se vende y suma el costo de la mercancía detenida en lotes lentos. Con eso se decide qué liquidar o rebajar para liberar dinero y espacio. Los plazos (30 días y 50 % vendido) están en `RotationPolicy` y pueden volverse configurables.

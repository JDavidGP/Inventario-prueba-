# Hoja de ruta

> Última actualización: 2026-12-09. Detalle de cada historia en [BACKLOG.md](BACKLOG.md); decisiones técnicas en [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md).

**[SUPOSICIÓN]** No hay fechas comprometidas todavía. Las fases se ordenan por dependencia y se cierran por criterios de salida, no por calendario. Cuando haya disponibilidad de tiempo definida, se añaden fechas estimadas a cada hito.

## Resumen

| Fase | Objetivo | Versión | Estado |
|---|---|---|---|
| 0 · Fundaciones | Proyecto base, arquitectura y decisiones técnicas validadas | `0.1.0` | ✱ En curso (documentación) |
| 1 · MVP | Controlar inventario sin Internet: productos, escaneo, movimientos, reportes, exportación, respaldo | `0.2.0` → `1.0.0` | ○ Pendiente |
| 2 · Análisis | Estadísticas, alertas y auditoría | `1.1.0` | ○ Pendiente |
| 3 · Usuarios | Usuarios, roles y permisos | `1.2.0` | ○ Pendiente |
| 4 · Módulos | Funciones por tipo de negocio | `1.3.0+` | ○ Pendiente |

## Fase 0 — Fundaciones

Épica: E0.

| Hito | Contenido | Criterio de salida |
|---|---|---|
| H0.1 Documentación inicial | Arquitectura, backlog, hoja de ruta, changelog | Documentos en el repo y decisiones D1–D11 confirmadas o ajustadas |
| H0.2 Esqueleto del proyecto | E0-1, E0-2, E0-3, E0-7 | La app compila, abre una pantalla vacía y Room crea la base |
| H0.3 Pruebas técnicas | E0-5 (Excel), E0-6 (escaneo) | Decisiones D4 y D5 cerradas con evidencia |
| H0.4 Integración continua | E0-4 | Cada PR ejecuta build, lint y pruebas |

## Fase 1 — MVP

Épicas: E1–E8.

| Hito | Contenido | Criterio de salida |
|---|---|---|
| H1.1 Catálogo | E1, E2 (M) | Registrar, editar, archivar y buscar productos y categorías |
| H1.2 Movimientos | E4, E5 (M) | Entradas, salidas y ajustes actualizan el stock; historial filtrable; pruebas de dominio en verde |
| H1.3 Escaneo | E3 (M) | Escanear → encontrar o crear producto → registrar movimiento en pocos toques |
| H1.4 Reportes y exportación | E6, E7 (M) | Los cinco reportes del documento, exportables a PDF y Excel y compartibles |
| H1.5 Respaldo | E8 (M) | Respaldo manual en SD/carpeta y restauración probados |
| H1.6 Piloto | Prueba en un negocio real | Al menos un negocio usa la app 2 semanas; se recogen problemas y se priorizan |
| **Versión 1.0.0** | MVP estable | Todas las historias **M** de Fase 1 hechas y sin errores bloqueantes del piloto |

## Fase 2 — Estadísticas y auditoría

Épicas: E9–E11.

| Hito | Contenido | Criterio de salida |
|---|---|---|
| H2.1 Estadísticas | E9 (M) | Ventas/ganancias por mes y trimestre, más y menos vendidos, rotación |
| H2.2 Alertas | E10 (M) | Aviso de stock mínimo |
| H2.3 Auditoría | E11 | Todo cambio de producto/configuración queda registrado y consultable |

## Fase 3 — Usuarios y roles

Épica: E12.

| Hito | Contenido | Criterio de salida |
|---|---|---|
| H3.1 Usuarios | E12-1, E12-3 | Entrar con PIN y cambiar de usuario |
| H3.2 Roles y permisos | E12-2, E12-4 | Cada rol ve y hace solo lo permitido; movimientos firmados por usuario |

## Fase 4 — Módulos especializados

Épicas: E13–E16.

| Hito | Contenido | Criterio de salida |
|---|---|---|
| H4.1 Infraestructura | E13 | Un módulo se activa/desactiva sin cambios en el núcleo |
| H4.2 Pulpería | E14 | Venta rápida y fiado |
| H4.3 Ferretería | E15 | Caja/unidad y variantes |
| H4.4 Siguientes sectores | E16 | Se eligen según demanda observada en pilotos |

## Riesgos

| Riesgo | Mitigación |
|---|---|
| El alcance crece antes de validar el MVP | Respetar criterios de salida; todo lo nuevo entra al backlog, no a la fase en curso |
| Rendimiento en tablets de gama baja | Índices en Room, paginación, pruebas con 10 000 productos en dispositivo real |
| Pérdida de datos (tablet dañada, sin nube) | Respaldo automático y manual desde Fase 1 |
| Librería de Excel no funciona bien en Android | Prueba técnica en Fase 0; plan B CSV |
| Cambios de esquema rompen datos de usuarios | Esquemas exportados y pruebas de migración obligatorias |

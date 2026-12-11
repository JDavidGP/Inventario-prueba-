# Hoja de ruta

> Última actualización: 2026-12-10 (Fase 1: núcleo usable en una tablet). Detalle en [BACKLOG.md](BACKLOG.md); decisiones técnicas en [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md).

**[SUPOSICIÓN]** No hay fechas comprometidas. Cada fase se cierra por sus criterios de salida, no por calendario.

**Criterio de orden:** primero lo que todo lo demás necesita (estructura, motor, movimientos, validación), luego lo que distingue al producto (varias tablets sin Internet) y después la operación diaria y el análisis.

## Resumen

| Fase | Objetivo | Versión | Estado |
|---|---|---|---|
| 0 · Fundaciones | Proyecto, módulos con dependencias separadas, CI | `0.1.0` | ✓ H0.1–H0.3 hechos (PR #3); falta H0.4 (prueba con tablets reales) |
| 1 · Núcleo | Productos por código, motor de cálculo, entradas/salidas, validación | `0.2.0` | ✱ Historias M hechas (PR de Fase 1); falta prueba en tablet real |
| 2 · Sincronización WLAN | Varias tablets del mismo negocio comparten inventario sin Internet | `0.3.0` | ○ Pendiente |
| 3 · Operación diaria | Escaneo con cámara, reportes, exportación, respaldo | `1.0.0` | ○ Pendiente |
| 4 · Análisis | Estadísticas, alertas, auditoría | `1.1.0` | ○ Pendiente |
| 5 · Usuarios | Usuarios, roles y permisos | `1.2.0` | ○ Pendiente |
| 6 · Módulos | Funciones por tipo de negocio | `1.3.0+` | ○ Pendiente |

## Fase 0 — Fundaciones (E0)

| Hito | Contenido | Criterio de salida |
|---|---|---|
| H0.1 Documentación | Arquitectura, backlog, hoja de ruta, changelog | ✅ Decisiones D1–D13 confirmadas (2026-12-10) |
| H0.2 Esqueleto modular | E0-1, E0-2, E0-5 | Compila; cada módulo existe con su grafo de dependencias; Room crea la base |
| H0.3 CI y reglas | E0-3, E0-4 | Cada PR ejecuta build, lint, pruebas y chequeo de dependencias |
| H0.4 Prueba técnica de red | E0-6 | Dos tablets se descubren y se envían un mensaje por la WLAN |

## Fase 1 — Núcleo (E1–E5)

| Hito | Contenido | Criterio de salida |
|---|---|---|
| H1.1 Motor de cálculo | E3 | Stock, costo promedio, valor y márgenes con pruebas unitarias en verde (sin emulador). Adelantado en Fase 0: `:core:engine` listo con 34 pruebas |
| H1.2 Validación | E5-1, E5-3 | Reglas de códigos, cantidades y precios probadas; restricciones SQL activas |
| H1.3 Catálogo por código | E1, E2 | Crear negocio, categorías y productos con código `PPP-LNNNN-C`; buscar por código |
| H1.4 Entradas y salidas | E4, E5-4 | Entradas, salidas, ajustes y correcciones con historial; cadena de hashes verificada |
| **Versión 0.2.0** | Núcleo usable en una tablet | Todas las historias **M** de Fase 1 hechas |

## Fase 2 — Sincronización WLAN (E6)

| Hito | Contenido | Criterio de salida |
|---|---|---|
| H2.1 Emparejamiento | E6-1, E6-5 | Una segunda tablet se une por QR; la clave queda en el Keystore |
| H2.2 Sincronizar movimientos | E6-2, E6-3, E6-6 | Dos tablets con movimientos distintos terminan con el mismo stock; reenviar no duplica |
| H2.3 Catálogo y conflictos | E6-4, E6-7 | Ediciones simultáneas se resuelven; stock negativo marcado |
| H2.4 Prueba en campo | 2–3 tablets reales en un negocio | Una semana sincronizando sin pérdidas ni diferencias de stock |
| **Versión 0.3.0** | Multitablet | Todas las historias **M** de Fase 2 hechas |

## Fase 3 — Operación diaria (E7–E9)

| Hito | Contenido | Criterio de salida |
|---|---|---|
| H3.1 Escaneo | E7 | Escanear → encontrar o crear → registrar en pocos toques |
| H3.2 Reportes y exportación | E8 | Cinco reportes exportables a PDF y Excel |
| H3.3 Respaldo | E9 | Respaldo cifrado y restauración probados |
| **Versión 1.0.0** | Producto completo para piloto | Historias **M** de Fases 1–3 hechas y piloto sin errores bloqueantes |

## Fases 4–6

| Fase | Hitos |
|---|---|
| 4 · Análisis | H4.1 Estadísticas mensuales/trimestrales · H4.2 Alertas · H4.3 Auditoría |
| 5 · Usuarios | H5.1 Usuarios con PIN · H5.2 Roles y permisos sincronizados |
| 6 · Módulos | H6.1 Infraestructura · H6.2 Pulpería · H6.3 Ferretería · H6.4 Siguientes según demanda |

## Riesgos

| Riesgo | Mitigación |
|---|---|
| La sincronización P2P se complica | Libro de movimientos solo de adición (fusión sin conflictos); prueba técnica en Fase 0; Wi‑Fi Direct queda fuera hasta que la versión con router funcione |
| El negocio no tiene router | Usar el *hotspot* de un teléfono o un router barato sin Internet; Wi‑Fi Direct como plan B |
| Relojes de tablets desfasados | Aviso al sincronizar; los movimientos no dependen del orden para el stock |
| Tablet perdida con la clave del negocio | Retirar tablet y rotar clave (E6-11) |
| Alteración manual de la base | Cadena de hashes y verificación al abrir y sincronizar |
| El alcance crece antes de validar | Todo lo nuevo entra al backlog, no a la fase en curso |

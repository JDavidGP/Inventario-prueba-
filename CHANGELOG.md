# Historial de cambios y avances

Todos los cambios relevantes del proyecto se registran en este archivo.

El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto usa [Versionado Semántico](https://semver.org/lang/es/).

Tipos de cambio: **Añadido**, **Cambiado**, **Obsoleto**, **Eliminado**, **Corregido**, **Seguridad**. La sección **Avances** resume el progreso respecto a la [hoja de ruta](ROADMAP.md).

## [Sin publicar]

### Cambiado

- Alcance reenfocado en un núcleo sencillo (indicación de David, 2026-12-09): estructura modular, motor de cálculo, entradas y salidas, registro por código, validación de datos y sincronización entre tablets por WLAN. Escaneo, reportes, exportación y respaldo pasan a la Fase 3.
- `docs/ARQUITECTURA.md` v0.2: nuevos módulos `:core:engine`, `:core:validation` y `:core:sync`; modelo de datos preparado para varias tablets (`device`, `device_seq`, cadena de hashes, `sync_state`); se quitan `stock_after` y `current_stock` de los datos replicados.
- `BACKLOG.md` y `ROADMAP.md` reorganizados en 7 fases (0 a 6).
- Decisiones de arquitectura D1–D12 confirmadas por David (2026-12-10); D13 (nombre de paquete) pendiente.

### Añadido

- Arquitectura: motor de cálculo con costo promedio ponderado; evaluación de sincronización P2P (recomendada: misma WLAN + NSD + Ktor, con emparejamiento por QR y cifrado AES‑GCM); validación y seguridad de datos de entrada y salida; nomenclatura de códigos de producto `PPP-LNNNN-C` y código de barras interno EAN‑13 con prefijo 20; convenciones de nombres en el código.

- `docs/ARQUITECTURA.md`: propuesta de arquitectura (capas, módulos Gradle, mecanismo de módulos por negocio, modelo de datos, almacenamiento y respaldo, librerías) con decisiones pendientes de confirmar.
- `BACKLOG.md`: épicas e historias de usuario priorizadas por fase (Fase 0 a Fase 4).
- `ROADMAP.md`: fases, hitos, criterios de salida y riesgos.
- `CHANGELOG.md`: este archivo.
- `README.md`: descripción del proyecto y enlaces a la documentación.

### Avances

- Fase 0, hito H0.1 (documentación inicial): documentos creados y fusionados en `main` (PR #1); alcance reajustado; decisiones D1–D12 confirmadas; falta D13 (nombre de paquete).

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

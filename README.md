# Inventario para pymes (Android)

Aplicación Android de inventario **100 % offline**, optimizada para tablets, para pequeños y medianos negocios: pulperías, tiendas de barrio, ferreterías y distribuidoras.

Primera entrega: núcleo con productos por código, motor de cálculo, entradas y salidas, validación de datos y sincronización entre tablets por Wi‑Fi local.

Objetivo general: que el dueño sepa qué entra, qué sale, qué productos generan ganancia, cuáles se quedan almacenados y cómo evoluciona el negocio.

## Estado

Fase 0 (fundaciones): documentación y decisiones de arquitectura. Todavía no hay código.

## Documentación

- [Arquitectura](docs/ARQUITECTURA.md): decisiones técnicas y modelo de datos.
- [Hoja de ruta](ROADMAP.md): fases e hitos.
- [Backlog](BACKLOG.md): épicas e historias priorizadas.
- [Historial de cambios y avances](CHANGELOG.md).

## Stack

Kotlin · Jetpack Compose · Room (SQLite) · Hilt · Ktor + NSD (sincronización por WLAN) · arquitectura multimódulo.

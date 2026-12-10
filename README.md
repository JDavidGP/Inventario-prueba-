# Inventario para pymes (Android)

Aplicación Android de inventario **100 % offline**, optimizada para tablets, para pequeños y medianos negocios: pulperías, tiendas de barrio, ferreterías y distribuidoras.

Primera entrega: núcleo con productos por código, motor de cálculo, entradas y salidas, validación de datos y sincronización entre tablets por Wi‑Fi local.

Objetivo general: que el dueño sepa qué entra, qué sale, qué productos generan ganancia, cuáles se quedan almacenados y cómo evoluciona el negocio.

## Estado

Fase 0 (fundaciones): proyecto Android multimódulo, base de datos Room, CI y motor de cálculo con pruebas. Todavía no hay pantallas de catálogo ni de movimientos (Fase 1).

## Compilar y probar

Requisitos: JDK 17 o superior y Android SDK (Android Studio lo instala).

```bash
./gradlew checkModuleGraph   # reglas de dependencia entre módulos
./gradlew test               # pruebas unitarias (motor, dominio, base de datos con Robolectric)
./gradlew lint
./gradlew :app:assembleDebug # APK de depuración
```

Solo el motor de cálculo, sin Android: `./gradlew :core:engine:test`.

## Módulos

| Módulo | Contenido | Android |
|---|---|---|
| `:core:model` | Tipos de dominio (`Product`, `Movement`, `Money`, `Quantity`…) | No |
| `:core:validation` | Reglas de validación (base; reglas en Fase 1) | No |
| `:core:engine` | Motor de cálculo: stock, costo promedio, valor, márgenes, ajustes, alertas, conversiones | No |
| `:core:domain` | Casos de uso e interfaces de repositorio | No |
| `:core:database` | Room: entidades, DAO, esquema exportado en `core/database/schemas` | Sí |
| `:core:data` | Implementación de repositorios y módulos Hilt | Sí |
| `:core:ui` | Tema Material 3 | Sí |
| `:app` | Aplicación (`com.inventaux.inventory`) | Sí |

## Documentación

- [Arquitectura](docs/ARQUITECTURA.md): decisiones técnicas y modelo de datos.
- [Hoja de ruta](ROADMAP.md): fases e hitos.
- [Backlog](BACKLOG.md): épicas e historias priorizadas.
- [Historial de cambios y avances](CHANGELOG.md).

## Stack

Kotlin · Jetpack Compose · Room (SQLite) · Hilt · Ktor + NSD (sincronización por WLAN) · arquitectura multimódulo.

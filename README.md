# Inventario para pymes (Android)

Aplicación Android de inventario **100 % offline**, optimizada para tablets, para pequeños y medianos negocios: pulperías, tiendas de barrio, ferreterías y distribuidoras.

Primera entrega: núcleo con productos por código, motor de cálculo, entradas y salidas, validación de datos y sincronización entre tablets por Wi‑Fi local.

Objetivo general: que el dueño sepa qué entra, qué sale, qué productos generan ganancia, cuáles se quedan almacenados y cómo evoluciona el negocio.

## Estado

Fase 1 (núcleo): la app funciona en una tablet. Permite configurar el negocio, crear categorías y productos con código interno, registrar entradas, salidas, conteos y correcciones, consultar el historial y ver el resumen del inventario. Siguiente: sincronización entre tablets por Wi‑Fi (Fase 2).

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
| `:core:validation` | Reglas de validación, códigos `PPP-LNNNN-C`, GS1/EAN-13 y cadena de hashes | No |
| `:core:engine` | Motor de cálculo: stock, costo promedio, valor, márgenes, ajustes, alertas, conversiones | No |
| `:core:domain` | Casos de uso e interfaces de repositorio | No |
| `:core:database` | Room: entidades, DAO, migraciones, *triggers* de integridad y esquema exportado en `core/database/schemas` | Sí |
| `:core:data` | Implementación de repositorios y módulos Hilt | Sí |
| `:core:ui` | Tema, componentes, formatos y mensajes de error en español | Sí |
| `:feature:setup` | Configuración inicial del negocio | Sí |
| `:feature:catalog` | Productos, categorías, conteo físico y resumen | Sí |
| `:feature:movements` | Entradas, salidas, historial y correcciones | Sí |
| `:app` | Aplicación (`com.inventaux.inventory`) | Sí |

## Documentación

- [Arquitectura](docs/ARQUITECTURA.md): decisiones técnicas y modelo de datos.
- [Hoja de ruta](ROADMAP.md): fases e hitos.
- [Backlog](BACKLOG.md): épicas e historias priorizadas.
- [Historial de cambios y avances](CHANGELOG.md).

## Stack

Kotlin · Jetpack Compose · Room (SQLite) · Hilt · Ktor + NSD (sincronización por WLAN) · arquitectura multimódulo.

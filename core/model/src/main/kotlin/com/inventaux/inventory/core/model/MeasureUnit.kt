package com.inventaux.inventory.core.model

/** Unidad de medida de un producto (docs/ARQUITECTURA.md, tabla product.unit). */
enum class MeasureUnit(
    /** Si la cantidad capturada admite decimales (KG, LT, MT). */
    val allowsDecimals: Boolean,
) {
    UND(false),
    KG(true),
    G(false),
    LT(true),
    ML(false),
    MT(true),
    CJA(false),
}

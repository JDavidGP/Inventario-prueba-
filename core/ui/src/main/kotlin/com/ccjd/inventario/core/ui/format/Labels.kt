package com.ccjd.inventario.core.ui.format

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.engine.LotStatus
import com.ccjd.inventario.core.model.MeasureUnit
import com.ccjd.inventario.core.model.MovementReason
import com.ccjd.inventario.core.model.MovementType
import com.ccjd.inventario.core.model.StockLocation
import com.ccjd.inventario.core.ui.R
import com.ccjd.inventario.core.validation.Field
import com.ccjd.inventario.core.validation.ValidationError

@StringRes
fun MovementType.labelRes(): Int = when (this) {
    MovementType.IN -> R.string.movement_type_in
    MovementType.OUT -> R.string.movement_type_out
    MovementType.ADJ -> R.string.movement_type_adj
    MovementType.TRANSFER -> R.string.movement_type_transfer
}

@StringRes
fun StockLocation.labelRes(): Int = when (this) {
    StockLocation.STORAGE -> R.string.location_storage
    StockLocation.DISPLAY -> R.string.location_display
}

@StringRes
fun LotStatus.labelRes(): Int = when (this) {
    LotStatus.SOLD_OUT -> R.string.lot_sold_out
    LotStatus.SELLING -> R.string.lot_selling
    LotStatus.SLOW -> R.string.lot_slow
    LotStatus.IN_STORAGE -> R.string.lot_in_storage
    LotStatus.STUCK_IN_STORAGE -> R.string.lot_stuck
}

@StringRes
fun MovementReason.labelRes(): Int = when (this) {
    MovementReason.PURCHASE -> R.string.reason_purchase
    MovementReason.RETURN -> R.string.reason_return
    MovementReason.SALE -> R.string.reason_sale
    MovementReason.LOSS -> R.string.reason_loss
    MovementReason.COUNT -> R.string.reason_count
    MovementReason.RELOCATE -> R.string.reason_relocate
    MovementReason.CORRECTION -> R.string.reason_correction
}

@StringRes
fun MeasureUnit.labelRes(): Int = when (this) {
    MeasureUnit.UND -> R.string.unit_und
    MeasureUnit.KG -> R.string.unit_kg
    MeasureUnit.G -> R.string.unit_g
    MeasureUnit.LT -> R.string.unit_lt
    MeasureUnit.ML -> R.string.unit_ml
    MeasureUnit.MT -> R.string.unit_mt
    MeasureUnit.CJA -> R.string.unit_cja
}

@StringRes
private fun Field.labelRes(): Int = when (this) {
    Field.BUSINESS_NAME -> R.string.field_business_name
    Field.CURRENCY -> R.string.field_currency
    Field.DEVICE_NAME -> R.string.field_device_name
    Field.DEVICE_LETTER -> R.string.field_device_letter
    Field.CATEGORY_PREFIX -> R.string.field_category_prefix
    Field.CATEGORY_NAME -> R.string.field_category
    Field.PRODUCT_CODE -> R.string.field_product_code
    Field.BARCODE -> R.string.field_barcode
    Field.PRODUCT_NAME -> R.string.field_product_name
    Field.SALE_PRICE -> R.string.field_sale_price
    Field.MIN_STOCK -> R.string.field_min_stock
    Field.QUANTITY -> R.string.field_quantity
    Field.UNIT_COST -> R.string.field_unit_cost
    Field.UNIT_PRICE -> R.string.field_unit_price
    Field.NOTE -> R.string.field_note
    Field.REASON -> R.string.field_reason
    Field.MOVEMENT -> R.string.field_movement
    Field.LOCATION -> R.string.field_location
    Field.DELIVERY_DATE -> R.string.field_delivery_date
}

/** Mensaje en español para un error de validación. */
@Composable
fun ValidationError.message(): String {
    val field = stringResource(field.labelRes())
    return when (this) {
        is ValidationError.Required -> stringResource(R.string.error_required, field)
        is ValidationError.TooShort -> stringResource(R.string.error_too_short, field, min)
        is ValidationError.TooLong -> stringResource(R.string.error_too_long, field, max)
        is ValidationError.InvalidCharacters -> stringResource(R.string.error_invalid_characters, field)
        is ValidationError.InvalidFormat -> stringResource(R.string.error_invalid_format, field)
        is ValidationError.InvalidCheckDigit -> stringResource(R.string.error_check_digit, field)
        is ValidationError.MustBePositive -> stringResource(R.string.error_positive, field)
        is ValidationError.Negative -> stringResource(R.string.error_negative, field)
        is ValidationError.TooLarge -> stringResource(R.string.error_too_large, field, max)
        is ValidationError.TooManyDecimals -> stringResource(R.string.error_too_many_decimals, field, max)
        is ValidationError.DecimalsNotAllowed -> stringResource(R.string.error_decimals_not_allowed, field)
        is ValidationError.Duplicate -> stringResource(R.string.error_duplicate, field)
        is ValidationError.Inconsistent -> stringResource(R.string.error_inconsistent, field)
    }
}

/** Mensaje en español para un error de negocio. */
@Composable
fun DomainError.message(): String = when (this) {
    is DomainError.Invalid -> errors.map { it.message() }.joinToString("\n")
    DomainError.BusinessNotConfigured -> stringResource(R.string.error_business_not_configured)
    DomainError.AlreadyConfigured -> stringResource(R.string.error_already_configured)
    DomainError.NotFound -> stringResource(R.string.error_not_found)
    DomainError.ProductArchived -> stringResource(R.string.error_product_archived)
    is DomainError.InsufficientStock ->
        stringResource(R.string.error_insufficient_stock, Formatters.quantity(available), Formatters.quantity(requested))
    is DomainError.InsufficientStockAt -> stringResource(
        R.string.error_insufficient_stock_at,
        stringResource(location.labelRes()).lowercase(),
        Formatters.quantity(available),
        Formatters.quantity(requested),
    )
    DomainError.AlreadyCorrected -> stringResource(R.string.error_already_corrected)
    DomainError.CannotCorrectCorrection -> stringResource(R.string.error_cannot_correct_correction)
    DomainError.UnitLocked -> stringResource(R.string.error_unit_locked)
    DomainError.InternalBarcodeUnavailable -> stringResource(R.string.error_internal_barcode)
    DomainError.CodeSequenceExhausted -> stringResource(R.string.error_code_exhausted)
    is DomainError.LineFailed -> cause.message()
    DomainError.EmptySale -> stringResource(R.string.error_empty_sale)
}

/** Primer error de un campo, para mostrarlo debajo de él. */
@Composable
fun DomainError?.messageFor(field: Field): String? =
    (this as? DomainError.Invalid)?.errors?.firstOrNull { it.field == field }?.message()

/** Errores que no corresponden a ningún campo mostrado (se muestran en un aviso general). */
@Composable
fun DomainError?.generalMessage(shownFields: Set<Field>): String? = when (this) {
    null -> null
    is DomainError.Invalid -> errors.filter { it.field !in shownFields }.takeIf { it.isNotEmpty() }
        ?.map { it.message() }?.joinToString("\n")
    else -> message()
}

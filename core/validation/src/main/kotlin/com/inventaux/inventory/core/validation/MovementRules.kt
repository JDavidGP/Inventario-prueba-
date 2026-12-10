package com.inventaux.inventory.core.validation

import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType

/**
 * Reglas de consistencia de un movimiento completo. Se aplican a lo que se registra en la tablet
 * y a lo que llegue de otra tablet o de un respaldo (sección 7.3).
 */
object MovementRules {

    fun validate(movement: Movement): ValidationResult<Movement> {
        val errors = buildList {
            if (movement.type !in movement.reason.allowedTypes) add(ValidationError.Inconsistent(Field.REASON))
            val qty = movement.quantity
            val signOk = when (movement.type) {
                MovementType.IN -> qty.isPositive
                MovementType.OUT -> qty.isNegative
                MovementType.ADJ -> !qty.isZero
                MovementType.TRANSFER -> qty.isPositive
            }
            if (!signOk) add(ValidationError.Inconsistent(Field.QUANTITY))
            if (movement.reason == MovementReason.PURCHASE && movement.unitCost == null) {
                add(ValidationError.Required(Field.UNIT_COST))
            }
            if (movement.reason == MovementReason.SALE && movement.unitPrice == null) {
                add(ValidationError.Required(Field.UNIT_PRICE))
            }
            movement.unitCost?.let { if (it.cents < 0) add(ValidationError.Negative(Field.UNIT_COST)) }
            movement.unitPrice?.let { if (it.cents < 0) add(ValidationError.Negative(Field.UNIT_PRICE)) }
            // Traslado: el destino es obligatorio. Entrada nueva: solo llega al almacén o a exhibición.
            if (movement.type == MovementType.TRANSFER && movement.location == null) add(ValidationError.Required(Field.LOCATION))
            if (movement.deliveredOn != null && movement.type != MovementType.IN) add(ValidationError.Inconsistent(Field.DELIVERY_DATE))
            if (movement.deviceSeq < 1) add(ValidationError.InvalidFormat(Field.MOVEMENT))
            if ((movement.correctsId != null) != (movement.reason == MovementReason.CORRECTION)) {
                add(ValidationError.Inconsistent(Field.REASON))
            }
            movement.note?.let { note ->
                (FieldValidators.note(note) as? ValidationResult.Invalid)?.let { addAll(it.errors) }
            }
        }
        return if (errors.isEmpty()) valid(movement) else ValidationResult.Invalid(errors)
    }
}

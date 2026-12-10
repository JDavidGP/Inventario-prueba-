package com.inventaux.inventory.core.validation

import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.validation.MovementHashing.ChainProblem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf

class MovementRulesAndHashingTest : FunSpec({
    val device = DeviceId("dev-a")

    fun base(seq: Long, type: MovementType = MovementType.IN, reason: MovementReason = MovementReason.PURCHASE, qty: Long = 1_000) =
        Movement(
            id = MovementId("m$seq"), deviceId = device, deviceSeq = seq, productId = ProductId("p"),
            type = type, reason = reason, quantity = Quantity(qty),
            unitCost = if (reason == MovementReason.PURCHASE) Money(100) else null,
            unitPrice = if (reason == MovementReason.SALE) Money(150) else null,
            occurredAt = seq,
        )

    fun chain(count: Int): List<Movement> {
        var prev = MovementHashing.GENESIS
        return (1..count).map { seq -> MovementHashing.seal(base(seq.toLong()).copy(prevHash = prev)).also { prev = it.hash } }
    }

    context("reglas") {
        test("acepta movimientos consistentes") {
            MovementRules.validate(base(1)).shouldBeInstanceOf<ValidationResult.Valid<Movement>>()
            MovementRules.validate(base(2, MovementType.OUT, MovementReason.SALE, -500)).shouldBeInstanceOf<ValidationResult.Valid<Movement>>()
        }
        test("rechaza motivo incompatible, signo incorrecto y costo faltante") {
            val errors = MovementRules.validate(base(1, MovementType.OUT, MovementReason.PURCHASE, 1_000).copy(unitCost = null)).errorsOrEmpty
            errors shouldContain ValidationError.Inconsistent(Field.REASON)
            errors shouldContain ValidationError.Inconsistent(Field.QUANTITY)
            errors shouldContain ValidationError.Required(Field.UNIT_COST)
        }
        test("una corrección debe indicar qué movimiento corrige") {
            MovementRules.validate(base(3, MovementType.ADJ, MovementReason.CORRECTION, -1_000)).errorsOrEmpty shouldContain
                ValidationError.Inconsistent(Field.REASON)
            MovementRules.validate(base(3, MovementType.ADJ, MovementReason.CORRECTION, -1_000).copy(correctsId = MovementId("m1")))
                .shouldBeInstanceOf<ValidationResult.Valid<Movement>>()
        }
    }

    context("cadena de hashes") {
        test("una cadena íntegra no tiene problemas") {
            MovementHashing.verifyChain(chain(5).shuffled()).shouldBeEmpty()
        }
        test("cambiar cualquier campo cambia el hash") {
            val m = chain(1).single()
            MovementHashing.compute(m.copy(quantity = Quantity(2_000))) shouldNotBe m.hash
            MovementHashing.compute(m.copy(note = "x")) shouldNotBe m.hash
        }
        test("detecta un movimiento modificado") {
            val movements = chain(4).toMutableList()
            movements[1] = movements[1].copy(quantity = Quantity(99_000))
            MovementHashing.verifyChain(movements) shouldBe listOf(ChainProblem.Tampered(device, 2))
        }
        test("detecta un movimiento borrado") {
            val movements = chain(4).filterNot { it.deviceSeq == 2L }
            MovementHashing.verifyChain(movements) shouldBe listOf(ChainProblem.Gap(device, 3), ChainProblem.BrokenLink(device, 3))
        }
        test("las notas con separadores no permiten falsificar otro campo") {
            val a = base(1).copy(note = "1:a;", prevHash = MovementHashing.GENESIS)
            val b = base(1).copy(note = "1:a", prevHash = MovementHashing.GENESIS)
            MovementHashing.canonical(a) shouldNotBe MovementHashing.canonical(b)
        }
    }
})

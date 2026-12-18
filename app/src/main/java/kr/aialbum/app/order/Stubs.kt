package kr.aialbum.app.order

import kotlinx.coroutines.delay

/**
 * Stand-in for a Sweetbook (스위트북) style B2B print API.
 * Does not open a socket and does not accept image bytes.
 */
class SweetbookProducerStub : PhotobookProducer {
    override val providerId: String = "sweetbook-stub"

    override suspend fun createDraft(spec: PrintSpec): ProducerDraft {
        delay(180)
        return ProducerDraft(
            draftId = "SB-DRAFT-${spec.year}-${spec.pageCount}",
            note = "테스트 모드에서는 제작사로 전송하지 않아요",
        )
    }

    override suspend fun placeOrder(
        draftId: String,
        payment: PaymentApproval,
        order: PrintOrder,
    ): ProducerOrder {
        delay(220)
        return ProducerOrder(
            producerOrderId = "SB-TEST-${order.orderNo}",
            status = "TEST_ACCEPTED",
        )
    }
}

/** Stand-in for a Korean PG (Toss Payments, KG이니시스, NHN KCP, …). */
class MockPgGateway : PaymentGateway {
    override val providerId: String = "pg-stub"

    override suspend fun approve(request: PaymentRequest): PaymentResult {
        delay(700)
        if (request.simulateDecline || request.amountKrw <= 0) {
            return PaymentResult.Declined("테스트 거절 · 한도가 부족합니다")
        }
        return PaymentResult.Approved(
            tid = "PGTEST-${request.orderNo}",
            amountKrw = request.amountKrw,
            approvedAtEpochMs = System.currentTimeMillis(),
        )
    }
}

object AlbumGraph {
    fun producer(): PhotobookProducer = SweetbookProducerStub()
    fun payments(): PaymentGateway = MockPgGateway()
}

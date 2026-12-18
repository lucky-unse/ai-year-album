package kr.aialbum.app.order

import kr.aialbum.app.domain.AlbumTemplate
import kr.aialbum.app.domain.BindingType
import kr.aialbum.app.domain.BookFormat
import kr.aialbum.app.domain.CoverType
import kr.aialbum.app.domain.StickerTheme

/**
 * Print specification only. Image bytes are intentionally absent so a test build
 * cannot hand photos to a producer. A future Sweetbook client implements [PhotobookProducer]
 * and performs the upload in a build that is allowed to use the network.
 */
data class PrintSpec(
    val format: BookFormat,
    val cover: CoverType,
    val binding: BindingType,
    val template: AlbumTemplate,
    val year: Int,
    val pageCount: Int,
    val photoCount: Int,
    val enhance: Boolean,
    val sticker: StickerTheme,
)

data class PrintOrder(
    val orderNo: String,
    val spec: PrintSpec,
    val amountKrw: Int,
    val buyerName: String,
)

data class ProducerDraft(
    val draftId: String,
    val note: String,
)

data class PaymentApproval(
    val tid: String,
    val amountKrw: Int,
)

data class ProducerOrder(
    val producerOrderId: String,
    val status: String,
)

data class PaymentRequest(
    val orderNo: String,
    val amountKrw: Int,
    val orderName: String,
    val simulateDecline: Boolean,
)

sealed class PaymentResult {
    data class Approved(
        val tid: String,
        val amountKrw: Int,
        val approvedAtEpochMs: Long,
    ) : PaymentResult()

    data class Declined(val reason: String) : PaymentResult()
}

interface PhotobookProducer {
    val providerId: String

    suspend fun createDraft(spec: PrintSpec): ProducerDraft

    suspend fun placeOrder(
        draftId: String,
        payment: PaymentApproval,
        order: PrintOrder,
    ): ProducerOrder
}

interface PaymentGateway {
    val providerId: String

    suspend fun approve(request: PaymentRequest): PaymentResult
}

package com.tradefinance.states

import com.tradefinance.contracts.TradeDocumentContract
import net.corda.core.contracts.BelongsToContract
import net.corda.core.contracts.LinearState
import net.corda.core.contracts.UniqueIdentifier
import net.corda.core.identity.AbstractParty
import net.corda.core.identity.Party
import net.corda.core.serialization.CordaSerializable
import java.time.Instant

/**
 * Type of trade document.
 */
@CordaSerializable
enum class DocumentType {
    BILL_OF_LADING,
    COMMERCIAL_INVOICE,
    PACKING_LIST,
    CERTIFICATE_OF_ORIGIN,
    INSURANCE_CERTIFICATE,
    INSPECTION_REPORT,
    CUSTOMS_DECLARATION,
    OTHER
}

/**
 * On-ledger state representing a trade document linked to a Letter of Credit.
 */
@BelongsToContract(TradeDocumentContract::class)
data class TradeDocumentState(
    val owner: Party,
    val counterparty: Party,
    val documentType: DocumentType,
    val documentHash: String,
    val description: String,
    val lcReference: UniqueIdentifier,
    val verified: Boolean = false,
    val verifiedBy: Party? = null,
    val createdAt: Instant = Instant.now(),
    val regulatoryObserver: Party? = null,
    override val linearId: UniqueIdentifier = UniqueIdentifier()
) : LinearState {

    override val participants: List<AbstractParty>
        get() = listOfNotNull(owner, counterparty, regulatoryObserver)

    /**
     * Mark the document as verified by a party.
     */
    fun markVerified(verifier: Party): TradeDocumentState =
        copy(verified = true, verifiedBy = verifier)
}

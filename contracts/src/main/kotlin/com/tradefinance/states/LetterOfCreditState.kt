package com.tradefinance.states

import com.tradefinance.contracts.LetterOfCreditContract
import net.corda.core.contracts.BelongsToContract
import net.corda.core.contracts.LinearState
import net.corda.core.contracts.UniqueIdentifier
import net.corda.core.identity.AbstractParty
import net.corda.core.identity.Party
import net.corda.core.serialization.CordaSerializable
import java.time.Instant
import java.util.Currency

/**
 * Status lifecycle of a Letter of Credit.
 */
@CordaSerializable
enum class LCStatus {
    ISSUED,          // Created by issuing bank
    ADVISED,         // Forwarded to advising bank
    APPROVED,        // Approved by advising bank
    DOCUMENTS_PRESENTED, // Beneficiary submitted documents
    SETTLED,         // Payment completed
    REJECTED,        // Rejected by advising bank
    EXPIRED,         // Past expiry date
    AMENDED          // Terms amended
}

/**
 * On-ledger state representing a Letter of Credit.
 *
 * Participants: issuing bank, advising bank, beneficiary,
 * and optionally a regulatory observer.
 */
@BelongsToContract(LetterOfCreditContract::class)
data class LetterOfCreditState(
    val issuer: Party,
    val advisingBank: Party,
    val beneficiary: Party,
    val amount: Long,
    val currency: Currency = Currency.getInstance("USD"),
    val terms: String,
    val status: LCStatus = LCStatus.ISSUED,
    val issuedAt: Instant = Instant.now(),
    val expiryDate: Instant = Instant.now().plusSeconds(90 * 24 * 3600), // 90 days
    val documentHashes: List<String> = emptyList(),
    val regulatoryObserver: Party? = null,
    override val linearId: UniqueIdentifier = UniqueIdentifier()
) : LinearState {

    override val participants: List<AbstractParty>
        get() = listOfNotNull(issuer, advisingBank, beneficiary, regulatoryObserver)

    /**
     * Create a copy with updated status.
     */
    fun withStatus(newStatus: LCStatus): LetterOfCreditState = copy(status = newStatus)

    /**
     * Create a copy with amended terms and amount.
     */
    fun withAmendment(newTerms: String, newAmount: Long): LetterOfCreditState =
        copy(terms = newTerms, amount = newAmount, status = LCStatus.AMENDED)

    /**
     * Create a copy with document hashes attached.
     */
    fun withDocuments(hashes: List<String>): LetterOfCreditState =
        copy(documentHashes = hashes, status = LCStatus.DOCUMENTS_PRESENTED)
}

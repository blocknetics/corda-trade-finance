package com.tradefinance.flows

import co.paralleluniverse.fibers.Suspendable
import com.tradefinance.contracts.LetterOfCreditContract
import com.tradefinance.states.LCStatus
import com.tradefinance.states.LetterOfCreditState
import net.corda.core.contracts.Command
import net.corda.core.contracts.UniqueIdentifier
import net.corda.core.flows.*
import net.corda.core.identity.Party
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder
import net.corda.core.utilities.ProgressTracker
import java.time.Instant
import java.util.Currency

// ────────────────────────────────────────────────────────────
// Issue Letter of Credit
// ────────────────────────────────────────────────────────────

/**
 * Flow to issue a new Letter of Credit.
 *
 * Initiated by the issuing bank. The advising bank and beneficiary
 * are added as participants and must sign.
 */
@InitiatingFlow
@StartableByRPC
class IssueLCFlow(
    private val advisingBank: Party,
    private val beneficiary: Party,
    private val amount: Long,
    private val currency: Currency = Currency.getInstance("USD"),
    private val terms: String,
    private val expiryDays: Long = 90,
    private val regulatoryObserver: Party? = null
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker(
        GENERATING_TRANSACTION,
        VERIFYING_TRANSACTION,
        SIGNING_TRANSACTION,
        GATHERING_SIGNATURES,
        FINALISING_TRANSACTION
    )

    companion object {
        object GENERATING_TRANSACTION : ProgressTracker.Step("Generating transaction")
        object VERIFYING_TRANSACTION : ProgressTracker.Step("Verifying contract constraints")
        object SIGNING_TRANSACTION : ProgressTracker.Step("Signing transaction with our key")
        object GATHERING_SIGNATURES : ProgressTracker.Step("Gathering counterparty signatures") {
            override fun childProgressTracker() = CollectSignaturesFlow.tracker()
        }
        object FINALISING_TRANSACTION : ProgressTracker.Step("Finalising transaction") {
            override fun childProgressTracker() = FinalityFlow.tracker()
        }
    }

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()

        // 1. Build the LC state
        progressTracker.currentStep = GENERATING_TRANSACTION
        val lcState = LetterOfCreditState(
            issuer = ourIdentity,
            advisingBank = advisingBank,
            beneficiary = beneficiary,
            amount = amount,
            currency = currency,
            terms = terms,
            status = LCStatus.ISSUED,
            issuedAt = Instant.now(),
            expiryDate = Instant.now().plusSeconds(expiryDays * 24 * 3600),
            regulatoryObserver = regulatoryObserver
        )

        val command = Command(
            LetterOfCreditContract.Commands.Issue(),
            lcState.participants.map { it.owningKey }
        )

        val txBuilder = TransactionBuilder(notary)
            .addOutputState(lcState, LetterOfCreditContract.ID)
            .addCommand(command)

        // 2. Verify
        progressTracker.currentStep = VERIFYING_TRANSACTION
        txBuilder.verify(serviceHub)

        // 3. Sign
        progressTracker.currentStep = SIGNING_TRANSACTION
        val partlySignedTx = serviceHub.signInitialTransaction(txBuilder)

        // 4. Collect counterparty signatures
        progressTracker.currentStep = GATHERING_SIGNATURES
        val sessions = listOfNotNull(
            advisingBank,
            beneficiary,
            regulatoryObserver
        ).filter { it != ourIdentity }.map { initiateFlow(it) }

        val fullySignedTx = subFlow(CollectSignaturesFlow(partlySignedTx, sessions, GATHERING_SIGNATURES.childProgressTracker()))

        // 5. Finality
        progressTracker.currentStep = FINALISING_TRANSACTION
        return subFlow(FinalityFlow(fullySignedTx, sessions, FINALISING_TRANSACTION.childProgressTracker()))
    }
}

/**
 * Responder for IssueLCFlow — validates and signs.
 */
@InitiatedBy(IssueLCFlow::class)
class IssueLCResponder(val counterpartySession: FlowSession) : FlowLogic<SignedTransaction>() {
    @Suspendable
    override fun call(): SignedTransaction {
        val signTransactionFlow = object : SignTransactionFlow(counterpartySession) {
            override fun checkTransaction(stx: SignedTransaction) {
                val output = stx.tx.outputs.single().data as LetterOfCreditState
                require(output.amount > 0) { "LC amount must be positive" }
                require(output.terms.isNotBlank()) { "LC terms required" }
            }
        }
        val txId = subFlow(signTransactionFlow).id
        return subFlow(ReceiveFinalityFlow(counterpartySession, expectedTxId = txId))
    }
}

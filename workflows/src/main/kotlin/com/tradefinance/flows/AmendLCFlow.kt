package com.tradefinance.flows

import co.paralleluniverse.fibers.Suspendable
import com.tradefinance.contracts.LetterOfCreditContract
import com.tradefinance.states.LCStatus
import com.tradefinance.states.LetterOfCreditState
import net.corda.core.contracts.Command
import net.corda.core.contracts.UniqueIdentifier
import net.corda.core.flows.*
import net.corda.core.node.services.queryBy
import net.corda.core.node.services.vault.QueryCriteria
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder

// ────────────────────────────────────────────────────────────
// Amend LC
// ────────────────────────────────────────────────────────────

/**
 * Flow to amend the terms and/or amount of an existing LC.
 * Only the issuer can amend.
 */
@InitiatingFlow
@StartableByRPC
class AmendLCFlow(
    private val lcId: UniqueIdentifier,
    private val newTerms: String,
    private val newAmount: Long
) : FlowLogic<SignedTransaction>() {

    @Suspendable
    override fun call(): SignedTransaction {
        val criteria = QueryCriteria.LinearStateQueryCriteria(linearId = listOf(lcId))
        val stateAndRef = serviceHub.vaultService.queryBy<LetterOfCreditState>(criteria)
            .states.singleOrNull() ?: throw FlowException("LC not found: $lcId")

        val inputState = stateAndRef.state.data
        require(inputState.issuer == ourIdentity) { "Only the issuer can amend" }
        require(inputState.status == LCStatus.ISSUED || inputState.status == LCStatus.APPROVED) {
            "LC must be ISSUED or APPROVED to amend"
        }

        val outputState = inputState.withAmendment(newTerms, newAmount)
        val notary = stateAndRef.state.notary

        val command = Command(
            LetterOfCreditContract.Commands.Amend(),
            outputState.participants.map { it.owningKey }
        )

        val txBuilder = TransactionBuilder(notary)
            .addInputState(stateAndRef)
            .addOutputState(outputState, LetterOfCreditContract.ID)
            .addCommand(command)

        txBuilder.verify(serviceHub)
        val partlySignedTx = serviceHub.signInitialTransaction(txBuilder)

        val sessions = outputState.participants
            .filter { it != ourIdentity }
            .map { initiateFlow(it) }

        val fullySignedTx = subFlow(CollectSignaturesFlow(partlySignedTx, sessions))
        return subFlow(FinalityFlow(fullySignedTx, sessions))
    }
}

@InitiatedBy(AmendLCFlow::class)
class AmendLCResponder(val session: FlowSession) : FlowLogic<SignedTransaction>() {
    @Suspendable
    override fun call(): SignedTransaction {
        val signFlow = object : SignTransactionFlow(session) {
            override fun checkTransaction(stx: SignedTransaction) {
                val output = stx.tx.outputs.single().data as LetterOfCreditState
                require(output.status == LCStatus.AMENDED) { "Expected AMENDED status" }
                require(output.amount > 0) { "Amount must be positive" }
            }
        }
        val txId = subFlow(signFlow).id
        return subFlow(ReceiveFinalityFlow(session, expectedTxId = txId))
    }
}

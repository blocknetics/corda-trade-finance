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
// Settle LC
// ────────────────────────────────────────────────────────────

/**
 * Flow to settle a Letter of Credit after documents have been presented.
 * Typically initiated by the issuing bank after verifying documents.
 */
@InitiatingFlow
@StartableByRPC
class SettleLCFlow(
    private val lcId: UniqueIdentifier
) : FlowLogic<SignedTransaction>() {

    @Suspendable
    override fun call(): SignedTransaction {
        val criteria = QueryCriteria.LinearStateQueryCriteria(linearId = listOf(lcId))
        val stateAndRef = serviceHub.vaultService.queryBy<LetterOfCreditState>(criteria)
            .states.singleOrNull() ?: throw FlowException("LC not found: $lcId")

        val inputState = stateAndRef.state.data
        require(inputState.status == LCStatus.DOCUMENTS_PRESENTED) {
            "LC must have documents presented to settle"
        }

        val outputState = inputState.withStatus(LCStatus.SETTLED)
        val notary = stateAndRef.state.notary

        val command = Command(
            LetterOfCreditContract.Commands.Settle(),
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

@InitiatedBy(SettleLCFlow::class)
class SettleLCResponder(val session: FlowSession) : FlowLogic<SignedTransaction>() {
    @Suspendable
    override fun call(): SignedTransaction {
        val signFlow = object : SignTransactionFlow(session) {
            override fun checkTransaction(stx: SignedTransaction) {
                val output = stx.tx.outputs.single().data as LetterOfCreditState
                require(output.status == LCStatus.SETTLED) { "Expected SETTLED status" }
            }
        }
        val txId = subFlow(signFlow).id
        return subFlow(ReceiveFinalityFlow(session, expectedTxId = txId))
    }
}

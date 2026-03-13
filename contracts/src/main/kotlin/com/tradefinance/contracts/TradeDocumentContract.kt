package com.tradefinance.contracts

import com.tradefinance.states.TradeDocumentState
import net.corda.core.contracts.CommandData
import net.corda.core.contracts.Contract
import net.corda.core.contracts.requireSingleCommand
import net.corda.core.contracts.requireThat
import net.corda.core.transactions.LedgerTransaction

/**
 * Contract governing Trade Document state transitions.
 */
class TradeDocumentContract : Contract {

    companion object {
        const val ID = "com.tradefinance.contracts.TradeDocumentContract"
    }

    interface Commands : CommandData {
        /** Submit a new trade document */
        class Submit : Commands
        /** Verify a trade document */
        class Verify : Commands
    }

    override fun verify(tx: LedgerTransaction) {
        val command = tx.commands.requireSingleCommand<Commands>()

        when (command.value) {
            is Commands.Submit -> verifySubmit(tx)
            is Commands.Verify -> verifyVerify(tx)
            else -> throw IllegalArgumentException("Unrecognized command: ${command.value}")
        }
    }

    private fun verifySubmit(tx: LedgerTransaction) = requireThat {
        "No inputs should be consumed" using (tx.inputs.isEmpty())
        "One output should be created" using (tx.outputs.size == 1)

        val output = tx.outputsOfType<TradeDocumentState>().single()
        "Document hash must not be empty" using (output.documentHash.isNotBlank())
        "Description must not be empty" using (output.description.isNotBlank())
        "Document must not already be verified" using (!output.verified)
        "Owner and counterparty must differ" using (output.owner != output.counterparty)
    }

    private fun verifyVerify(tx: LedgerTransaction) = requireThat {
        "One input should be consumed" using (tx.inputs.size == 1)
        "One output should be created" using (tx.outputs.size == 1)

        val input = tx.inputsOfType<TradeDocumentState>().single()
        val output = tx.outputsOfType<TradeDocumentState>().single()
        "Input document must not be already verified" using (!input.verified)
        "Output document must be verified" using (output.verified)
        "Verifier must be set" using (output.verifiedBy != null)
        "Document hash must not change" using (input.documentHash == output.documentHash)
        "Linear ID must not change" using (input.linearId == output.linearId)
    }
}

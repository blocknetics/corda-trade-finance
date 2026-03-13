package com.tradefinance.contracts

import com.tradefinance.states.LCStatus
import com.tradefinance.states.LetterOfCreditState
import net.corda.core.contracts.CommandData
import net.corda.core.contracts.Contract
import net.corda.core.contracts.requireSingleCommand
import net.corda.core.contracts.requireThat
import net.corda.core.transactions.LedgerTransaction

/**
 * Contract governing Letter of Credit state transitions.
 *
 * Verifies that each transaction command produces valid state changes
 * according to the trade finance rules.
 */
class LetterOfCreditContract : Contract {

    companion object {
        const val ID = "com.tradefinance.contracts.LetterOfCreditContract"
    }

    /**
     * Commands that can be issued against a Letter of Credit.
     */
    interface Commands : CommandData {
        /** Issue a new Letter of Credit */
        class Issue : Commands
        /** Advising bank approves the LC */
        class Approve : Commands
        /** Advising bank rejects the LC */
        class Reject : Commands
        /** Amend the LC terms */
        class Amend : Commands
        /** Beneficiary presents trade documents */
        class PresentDocuments : Commands
        /** Final settlement */
        class Settle : Commands
    }

    override fun verify(tx: LedgerTransaction) {
        val command = tx.commands.requireSingleCommand<Commands>()

        when (command.value) {
            is Commands.Issue -> verifyIssue(tx)
            is Commands.Approve -> verifyApprove(tx)
            is Commands.Reject -> verifyReject(tx)
            is Commands.Amend -> verifyAmend(tx)
            is Commands.PresentDocuments -> verifyPresentDocuments(tx)
            is Commands.Settle -> verifySettle(tx)
            else -> throw IllegalArgumentException("Unrecognized command: ${command.value}")
        }
    }

    private fun verifyIssue(tx: LedgerTransaction) = requireThat {
        "No inputs should be consumed when issuing an LC" using (tx.inputs.isEmpty())
        "Only one output state should be created" using (tx.outputs.size == 1)

        val output = tx.outputsOfType<LetterOfCreditState>().single()
        "Amount must be positive" using (output.amount > 0)
        "Terms must not be empty" using (output.terms.isNotBlank())
        "Status must be ISSUED" using (output.status == LCStatus.ISSUED)
        "Issuer and beneficiary must be different" using (output.issuer != output.beneficiary)
        "Issuer and advising bank must be different" using (output.issuer != output.advisingBank)
    }

    private fun verifyApprove(tx: LedgerTransaction) = requireThat {
        "One input should be consumed" using (tx.inputs.size == 1)
        "One output should be created" using (tx.outputs.size == 1)

        val input = tx.inputsOfType<LetterOfCreditState>().single()
        val output = tx.outputsOfType<LetterOfCreditState>().single()
        "Input status must be ISSUED or ADVISED" using
                (input.status == LCStatus.ISSUED || input.status == LCStatus.ADVISED)
        "Output status must be APPROVED" using (output.status == LCStatus.APPROVED)
        "Linear ID must not change" using (input.linearId == output.linearId)
    }

    private fun verifyReject(tx: LedgerTransaction) = requireThat {
        "One input should be consumed" using (tx.inputs.size == 1)
        "One output should be created" using (tx.outputs.size == 1)

        val input = tx.inputsOfType<LetterOfCreditState>().single()
        val output = tx.outputsOfType<LetterOfCreditState>().single()
        "Input status must be ISSUED or ADVISED" using
                (input.status == LCStatus.ISSUED || input.status == LCStatus.ADVISED)
        "Output status must be REJECTED" using (output.status == LCStatus.REJECTED)
    }

    private fun verifyAmend(tx: LedgerTransaction) = requireThat {
        "One input should be consumed" using (tx.inputs.size == 1)
        "One output should be created" using (tx.outputs.size == 1)

        val input = tx.inputsOfType<LetterOfCreditState>().single()
        val output = tx.outputsOfType<LetterOfCreditState>().single()
        "Input must be ISSUED or APPROVED" using
                (input.status == LCStatus.ISSUED || input.status == LCStatus.APPROVED)
        "Output status must be AMENDED" using (output.status == LCStatus.AMENDED)
        "Amount must be positive" using (output.amount > 0)
    }

    private fun verifyPresentDocuments(tx: LedgerTransaction) = requireThat {
        "One input should be consumed" using (tx.inputs.size == 1)
        "One output should be created" using (tx.outputs.size == 1)

        val input = tx.inputsOfType<LetterOfCreditState>().single()
        val output = tx.outputsOfType<LetterOfCreditState>().single()
        "Input must be APPROVED" using (input.status == LCStatus.APPROVED)
        "Output status must be DOCUMENTS_PRESENTED" using
                (output.status == LCStatus.DOCUMENTS_PRESENTED)
        "At least one document hash required" using (output.documentHashes.isNotEmpty())
    }

    private fun verifySettle(tx: LedgerTransaction) = requireThat {
        "One input should be consumed" using (tx.inputs.size == 1)
        "One output should be created" using (tx.outputs.size == 1)

        val input = tx.inputsOfType<LetterOfCreditState>().single()
        val output = tx.outputsOfType<LetterOfCreditState>().single()
        "Input must be DOCUMENTS_PRESENTED" using
                (input.status == LCStatus.DOCUMENTS_PRESENTED)
        "Output status must be SETTLED" using (output.status == LCStatus.SETTLED)
    }
}

package com.tradefinance.contracts

import com.tradefinance.states.LCStatus
import com.tradefinance.states.LetterOfCreditState
import net.corda.core.identity.CordaX500Name
import net.corda.testing.core.TestIdentity
import net.corda.testing.node.MockServices
import net.corda.testing.node.ledger
import org.junit.jupiter.api.Test
import java.util.Currency

/**
 * Contract-level unit tests for LetterOfCreditContract.
 *
 * Uses Corda's mock ledger DSL where each test defines
 * transaction inputs, outputs, commands, and whether the
 * transaction should verify or fail.
 */
class LetterOfCreditContractTest {

    private val issuer = TestIdentity(CordaX500Name("Issuing Bank", "London", "GB"))
    private val advising = TestIdentity(CordaX500Name("Advising Bank", "New York", "US"))
    private val beneficiary = TestIdentity(CordaX500Name("Beneficiary Corp", "Singapore", "SG"))
    private val ledgerServices = MockServices(
        listOf("com.tradefinance.contracts"),
        issuer, advising, beneficiary
    )

    private fun baseLCState(status: LCStatus = LCStatus.ISSUED) = LetterOfCreditState(
        issuer = issuer.party,
        advisingBank = advising.party,
        beneficiary = beneficiary.party,
        amount = 100_000L,
        currency = Currency.getInstance("USD"),
        terms = "FOB Shanghai to New York, 30 days",
        status = status
    )

    // ────────────────────────────────────────────────────────────
    // Issue
    // ────────────────────────────────────────────────────────────

    @Test
    fun `valid LC issuance`() {
        ledgerServices.ledger {
            transaction {
                output(LetterOfCreditContract.ID, baseLCState())
                command(
                    listOf(issuer.publicKey, advising.publicKey, beneficiary.publicKey),
                    LetterOfCreditContract.Commands.Issue()
                )
                verifies()
            }
        }
    }

    @Test
    fun `reject issue with zero amount`() {
        ledgerServices.ledger {
            transaction {
                output(LetterOfCreditContract.ID, baseLCState().copy(amount = 0))
                command(
                    listOf(issuer.publicKey, advising.publicKey, beneficiary.publicKey),
                    LetterOfCreditContract.Commands.Issue()
                )
                failsWith("Amount must be positive")
            }
        }
    }

    @Test
    fun `reject issue with empty terms`() {
        ledgerServices.ledger {
            transaction {
                output(LetterOfCreditContract.ID, baseLCState().copy(terms = ""))
                command(
                    listOf(issuer.publicKey, advising.publicKey, beneficiary.publicKey),
                    LetterOfCreditContract.Commands.Issue()
                )
                failsWith("Terms must not be empty")
            }
        }
    }

    @Test
    fun `reject issue with same issuer and beneficiary`() {
        ledgerServices.ledger {
            transaction {
                output(LetterOfCreditContract.ID, baseLCState().copy(beneficiary = issuer.party))
                command(
                    listOf(issuer.publicKey, advising.publicKey),
                    LetterOfCreditContract.Commands.Issue()
                )
                failsWith("Issuer and beneficiary must be different")
            }
        }
    }

    // ────────────────────────────────────────────────────────────
    // Approve
    // ────────────────────────────────────────────────────────────

    @Test
    fun `valid LC approval`() {
        ledgerServices.ledger {
            transaction {
                input(LetterOfCreditContract.ID, baseLCState(LCStatus.ISSUED))
                output(LetterOfCreditContract.ID, baseLCState(LCStatus.APPROVED))
                command(
                    listOf(issuer.publicKey, advising.publicKey, beneficiary.publicKey),
                    LetterOfCreditContract.Commands.Approve()
                )
                verifies()
            }
        }
    }

    @Test
    fun `reject approval of already approved LC`() {
        ledgerServices.ledger {
            transaction {
                input(LetterOfCreditContract.ID, baseLCState(LCStatus.APPROVED))
                output(LetterOfCreditContract.ID, baseLCState(LCStatus.APPROVED))
                command(
                    listOf(issuer.publicKey, advising.publicKey, beneficiary.publicKey),
                    LetterOfCreditContract.Commands.Approve()
                )
                failsWith("Input status must be ISSUED or ADVISED")
            }
        }
    }

    // ────────────────────────────────────────────────────────────
    // Settle
    // ────────────────────────────────────────────────────────────

    @Test
    fun `valid LC settlement`() {
        val withDocs = baseLCState(LCStatus.DOCUMENTS_PRESENTED)
            .copy(documentHashes = listOf("hash1", "hash2"))
        ledgerServices.ledger {
            transaction {
                input(LetterOfCreditContract.ID, withDocs)
                output(LetterOfCreditContract.ID, withDocs.withStatus(LCStatus.SETTLED))
                command(
                    listOf(issuer.publicKey, advising.publicKey, beneficiary.publicKey),
                    LetterOfCreditContract.Commands.Settle()
                )
                verifies()
            }
        }
    }

    @Test
    fun `reject settlement without documents`() {
        ledgerServices.ledger {
            transaction {
                input(LetterOfCreditContract.ID, baseLCState(LCStatus.APPROVED))
                output(LetterOfCreditContract.ID, baseLCState(LCStatus.SETTLED))
                command(
                    listOf(issuer.publicKey, advising.publicKey, beneficiary.publicKey),
                    LetterOfCreditContract.Commands.Settle()
                )
                failsWith("Input must be DOCUMENTS_PRESENTED")
            }
        }
    }

    // ────────────────────────────────────────────────────────────
    // Present Documents
    // ────────────────────────────────────────────────────────────

    @Test
    fun `valid document presentation`() {
        ledgerServices.ledger {
            transaction {
                input(LetterOfCreditContract.ID, baseLCState(LCStatus.APPROVED))
                output(LetterOfCreditContract.ID, baseLCState(LCStatus.APPROVED)
                    .withDocuments(listOf("hash1", "hash2")))
                command(
                    listOf(issuer.publicKey, advising.publicKey, beneficiary.publicKey),
                    LetterOfCreditContract.Commands.PresentDocuments()
                )
                verifies()
            }
        }
    }

    @Test
    fun `reject empty document presentation`() {
        ledgerServices.ledger {
            transaction {
                input(LetterOfCreditContract.ID, baseLCState(LCStatus.APPROVED))
                output(LetterOfCreditContract.ID, baseLCState(LCStatus.DOCUMENTS_PRESENTED))
                command(
                    listOf(issuer.publicKey, advising.publicKey, beneficiary.publicKey),
                    LetterOfCreditContract.Commands.PresentDocuments()
                )
                failsWith("At least one document hash required")
            }
        }
    }
}

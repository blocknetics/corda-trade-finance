package com.tradefinance.contracts

import com.tradefinance.states.DocumentType
import com.tradefinance.states.TradeDocumentState
import net.corda.core.contracts.UniqueIdentifier
import net.corda.core.identity.CordaX500Name
import net.corda.testing.core.TestIdentity
import net.corda.testing.node.MockServices
import net.corda.testing.node.ledger
import org.junit.jupiter.api.Test

/**
 * Contract-level unit tests for TradeDocumentContract.
 */
class TradeDocumentContractTest {

    private val owner = TestIdentity(CordaX500Name("Bank A", "London", "GB"))
    private val counterparty = TestIdentity(CordaX500Name("Bank B", "New York", "US"))
    private val ledgerServices = MockServices(
        listOf("com.tradefinance.contracts"),
        owner, counterparty
    )

    private val lcRef = UniqueIdentifier()

    private fun baseDoc(verified: Boolean = false) = TradeDocumentState(
        owner = owner.party,
        counterparty = counterparty.party,
        documentType = DocumentType.BILL_OF_LADING,
        documentHash = "abc123hash",
        description = "Bill of Lading for shipment #001",
        lcReference = lcRef,
        verified = verified
    )

    @Test
    fun `valid document submission`() {
        ledgerServices.ledger {
            transaction {
                output(TradeDocumentContract.ID, baseDoc())
                command(
                    listOf(owner.publicKey, counterparty.publicKey),
                    TradeDocumentContract.Commands.Submit()
                )
                verifies()
            }
        }
    }

    @Test
    fun `reject submission with empty hash`() {
        ledgerServices.ledger {
            transaction {
                output(TradeDocumentContract.ID, baseDoc().copy(documentHash = ""))
                command(
                    listOf(owner.publicKey, counterparty.publicKey),
                    TradeDocumentContract.Commands.Submit()
                )
                failsWith("Document hash must not be empty")
            }
        }
    }

    @Test
    fun `reject submission with same owner and counterparty`() {
        ledgerServices.ledger {
            transaction {
                output(TradeDocumentContract.ID, baseDoc().copy(counterparty = owner.party))
                command(
                    listOf(owner.publicKey),
                    TradeDocumentContract.Commands.Submit()
                )
                failsWith("Owner and counterparty must differ")
            }
        }
    }

    @Test
    fun `valid document verification`() {
        val unverified = baseDoc()
        val verified = unverified.markVerified(counterparty.party)
        ledgerServices.ledger {
            transaction {
                input(TradeDocumentContract.ID, unverified)
                output(TradeDocumentContract.ID, verified)
                command(
                    listOf(owner.publicKey, counterparty.publicKey),
                    TradeDocumentContract.Commands.Verify()
                )
                verifies()
            }
        }
    }

    @Test
    fun `reject verifying already verified document`() {
        val alreadyVerified = baseDoc(verified = true).copy(verifiedBy = counterparty.party)
        ledgerServices.ledger {
            transaction {
                input(TradeDocumentContract.ID, alreadyVerified)
                output(TradeDocumentContract.ID, alreadyVerified)
                command(
                    listOf(owner.publicKey, counterparty.publicKey),
                    TradeDocumentContract.Commands.Verify()
                )
                failsWith("Input document must not be already verified")
            }
        }
    }

    @Test
    fun `reject verification with changed hash`() {
        val unverified = baseDoc()
        val tampered = unverified.markVerified(counterparty.party).copy(documentHash = "tampered")
        ledgerServices.ledger {
            transaction {
                input(TradeDocumentContract.ID, unverified)
                output(TradeDocumentContract.ID, tampered)
                command(
                    listOf(owner.publicKey, counterparty.publicKey),
                    TradeDocumentContract.Commands.Verify()
                )
                failsWith("Document hash must not change")
            }
        }
    }
}

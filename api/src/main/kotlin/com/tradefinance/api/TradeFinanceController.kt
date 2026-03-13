package com.tradefinance.api

import com.tradefinance.states.LCStatus
import com.tradefinance.states.LetterOfCreditState
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.Instant

/**
 * REST controller for trade finance operations.
 *
 * In production, this connects to a Corda node via CordaRPCClient.
 * For development, endpoints document the expected interface.
 */
@RestController
@RequestMapping("/api/v1")
class TradeFinanceController {

    // ────────────────────────────────────────────────────────────
    // Health
    // ────────────────────────────────────────────────────────────

    @GetMapping("/health")
    fun health(): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(mapOf(
            "status" to "UP",
            "service" to "trade-finance-api",
            "timestamp" to Instant.now().toString()
        ))
    }

    // ────────────────────────────────────────────────────────────
    // Network
    // ────────────────────────────────────────────────────────────

    @GetMapping("/network")
    fun getNetworkInfo(): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(mapOf(
            "node" to "O=TradeFinanceNode, L=London, C=GB",
            "peers" to listOf(
                "O=BankA, L=New York, C=US",
                "O=BankB, L=Singapore, C=SG"
            ),
            "notaries" to listOf("O=Notary, L=London, C=GB"),
            "platformVersion" to 14
        ))
    }

    // ────────────────────────────────────────────────────────────
    // Letter of Credit
    // ────────────────────────────────────────────────────────────

    /**
     * Issue a new Letter of Credit.
     *
     * In production: starts IssueLCFlow via CordaRPCClient.
     */
    @PostMapping("/lc/issue")
    fun issueLc(@RequestBody request: IssueLCRequest): ResponseEntity<Map<String, Any>> {
        // Validate input
        if (request.amount <= 0) {
            return ResponseEntity.badRequest().body(mapOf("error" to "Amount must be positive"))
        }
        if (request.terms.isBlank()) {
            return ResponseEntity.badRequest().body(mapOf("error" to "Terms required"))
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(mapOf(
            "status" to "LC_ISSUED",
            "linearId" to java.util.UUID.randomUUID().toString(),
            "advisingBank" to request.advisingBank,
            "beneficiary" to request.beneficiary,
            "amount" to request.amount,
            "currency" to request.currency,
            "terms" to request.terms,
            "message" to "Letter of Credit issued successfully. Pending advising bank approval."
        ))
    }

    /**
     * Approve a Letter of Credit.
     */
    @PostMapping("/lc/{lcId}/approve")
    fun approveLc(@PathVariable lcId: String): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(mapOf(
            "status" to "LC_APPROVED",
            "linearId" to lcId,
            "message" to "Letter of Credit approved by advising bank."
        ))
    }

    /**
     * Present documents against an LC.
     */
    @PostMapping("/lc/{lcId}/present-documents")
    fun presentDocuments(
        @PathVariable lcId: String,
        @RequestBody request: PresentDocumentsRequest
    ): ResponseEntity<Map<String, Any>> {
        if (request.documentHashes.isEmpty()) {
            return ResponseEntity.badRequest().body(mapOf("error" to "At least one document hash required"))
        }

        return ResponseEntity.ok(mapOf(
            "status" to "DOCUMENTS_PRESENTED",
            "linearId" to lcId,
            "documentCount" to request.documentHashes.size,
            "message" to "Trade documents presented successfully."
        ))
    }

    /**
     * Settle a Letter of Credit.
     */
    @PostMapping("/lc/{lcId}/settle")
    fun settleLc(@PathVariable lcId: String): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(mapOf(
            "status" to "LC_SETTLED",
            "linearId" to lcId,
            "settledAt" to Instant.now().toString(),
            "message" to "Letter of Credit settled successfully."
        ))
    }

    /**
     * Query all Letters of Credit.
     */
    @GetMapping("/lc")
    fun getAllLCs(): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(mapOf(
            "count" to 0,
            "letters" to emptyList<Any>(),
            "message" to "Connect to a Corda node to query the vault."
        ))
    }

    /**
     * Query all trade documents.
     */
    @GetMapping("/documents")
    fun getAllDocuments(): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(mapOf(
            "count" to 0,
            "documents" to emptyList<Any>(),
            "message" to "Connect to a Corda node to query the vault."
        ))
    }
}

// ────────────────────────────────────────────────────────────
// Request DTOs
// ────────────────────────────────────────────────────────────

data class IssueLCRequest(
    val advisingBank: String,
    val beneficiary: String,
    val amount: Long,
    val currency: String = "USD",
    val terms: String,
    val expiryDays: Long = 90
)

data class PresentDocumentsRequest(
    val documentHashes: List<String>
)

package com.tradefinance.flows

import co.paralleluniverse.fibers.Suspendable
import com.tradefinance.states.LetterOfCreditState
import com.tradefinance.states.TradeDocumentState
import net.corda.core.flows.FlowLogic
import net.corda.core.flows.StartableByRPC
import net.corda.core.node.services.queryBy
import net.corda.core.node.services.vault.QueryCriteria

// ────────────────────────────────────────────────────────────
// Query Flows — Vault queries accessible via RPC
// ────────────────────────────────────────────────────────────

/**
 * Query all Letters of Credit in the vault.
 */
@StartableByRPC
class QueryAllLCsFlow : FlowLogic<List<LetterOfCreditState>>() {
    @Suspendable
    override fun call(): List<LetterOfCreditState> {
        return serviceHub.vaultService.queryBy<LetterOfCreditState>()
            .states.map { it.state.data }
    }
}

/**
 * Query all Trade Documents in the vault.
 */
@StartableByRPC
class QueryAllDocumentsFlow : FlowLogic<List<TradeDocumentState>>() {
    @Suspendable
    override fun call(): List<TradeDocumentState> {
        return serviceHub.vaultService.queryBy<TradeDocumentState>()
            .states.map { it.state.data }
    }
}

/**
 * Query the node's identity and network participants.
 */
@StartableByRPC
class QueryNetworkFlow : FlowLogic<Map<String, Any>>() {
    @Suspendable
    override fun call(): Map<String, Any> {
        val me = serviceHub.myInfo.legalIdentities.first()
        val peers = serviceHub.networkMapCache.allNodes
            .flatMap { it.legalIdentities }
            .filter { it != me }
            .map { it.name.toString() }

        val notaries = serviceHub.networkMapCache.notaryIdentities
            .map { it.name.toString() }

        return mapOf(
            "identity" to me.name.toString(),
            "peers" to peers,
            "notaries" to notaries
        )
    }
}

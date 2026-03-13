package com.tradefinance.api

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Spring Boot application serving the Trade Finance REST API gateway.
 *
 * Connects to a Corda node via RPC and exposes endpoints for
 * Letter of Credit lifecycle operations and vault queries.
 */
@SpringBootApplication
class TradeFinanceApplication

fun main(args: Array<String>) {
    runApplication<TradeFinanceApplication>(*args)
}

# Corda Trade Finance Network

Enterprise-grade trade finance platform built on R3 Corda, enabling banks and corporates to issue, verify, and settle Letters of Credit and trade documents on a permissioned distributed ledger with privacy-preserving bilateral transactions.

## Architecture

```mermaid
graph TB
    subgraph network ["Corda Network"]
        IB["🏦 Issuing Bank<br/><i>Corda Node</i>"]
        AB["🏦 Advising Bank<br/><i>Corda Node</i>"]
        BN["🏢 Beneficiary<br/><i>Corda Node</i>"]
        NT["⚖️ Notary Cluster<br/><i>Raft / BFT</i>"]
        RG["📋 Regulator<br/><i>Observer Node</i>"]
    end

    IB <-->|Bilateral TX| AB
    AB <-->|Bilateral TX| BN
    IB <-->|Bilateral TX| BN
    IB --> NT
    AB --> NT
    BN --> NT
    IB -.->|Observer| RG
    AB -.->|Observer| RG
    BN -.->|Observer| RG

    subgraph api ["REST API Gateway"]
        SP["🌐 Spring Boot<br/>Port 8080"]
    end

    SP -->|CordaRPC| IB

    subgraph cordapp ["CorDapp Modules"]
        C1["📜 Contracts<br/>States + Verification"]
        C2["🔄 Workflows<br/>Flows + Responders"]
    end

    C1 --> IB
    C2 --> IB

    style network fill:#1e1b4b,stroke:#6366f1,color:#c7d2fe
    style api fill:#162c1e,stroke:#22c55e,color:#bbf7d0
    style cordapp fill:#4a1c5e,stroke:#a855f7,color:#e9d5ff
    style IB fill:#0f766e,stroke:#2dd4bf,color:#fff
    style AB fill:#1e40af,stroke:#3b82f6,color:#fff
    style BN fill:#92400e,stroke:#fbbf24,color:#fff
    style NT fill:#6b21a8,stroke:#c084fc,color:#fff
    style RG fill:#374151,stroke:#9ca3af,color:#fff
```

## Letter of Credit Lifecycle

```mermaid
stateDiagram-v2
    [*] --> ISSUED: IssueLCFlow
    ISSUED --> APPROVED: ApproveLCFlow
    ISSUED --> REJECTED: Advising bank rejects
    ISSUED --> AMENDED: AmendLCFlow
    AMENDED --> APPROVED: ApproveLCFlow
    APPROVED --> DOCUMENTS_PRESENTED: PresentDocumentsFlow
    DOCUMENTS_PRESENTED --> SETTLED: SettleLCFlow
    APPROVED --> EXPIRED: Past expiry date
    SETTLED --> [*]
    REJECTED --> [*]
    EXPIRED --> [*]
```

## Features

| Feature | Description |
|---------|-------------|
| Letter of Credit | Full lifecycle: Issue → Approve → Present Docs → Settle |
| Bilateral Privacy | Only transaction participants see the data |
| Multi-Party Workflows | Issuer, advising bank, beneficiary sign transactions |
| Notary Finality | RAFT/BFT notary cluster for consensus |
| Trade Documents | Bill of Lading, Commercial Invoice, Packing List, etc. |
| Regulatory Observer | Read-only regulator node receives transaction copies |
| REST API Gateway | Spring Boot API for integration |
| Vault Queries | Query LCs, documents, and network info via RPC |

## Technical Stack

| Component | Technology |
|-----------|------------|
| DLT Platform | R3 Corda 4.12 |
| Language | Kotlin 1.9 |
| Build | Gradle 8.5 |
| API Gateway | Spring Boot 3.2 |
| Consensus | Notary (Raft/BFT) |
| Privacy | Bilateral (need-to-know) |

## Project Structure

```
corda-trade-finance/
├── contracts/                          # States + Contract verification
│   └── src/main/kotlin/com/tradefinance/
│       ├── states/
│       │   ├── LetterOfCreditState.kt  # LC state (8 statuses)
│       │   └── TradeDocumentState.kt   # Trade doc state (8 types)
│       └── contracts/
│           ├── LetterOfCreditContract.kt  # 6 commands
│           └── TradeDocumentContract.kt   # 2 commands
├── workflows/                          # Corda Flows
│   └── src/main/kotlin/com/tradefinance/flows/
│       ├── IssueLCFlow.kt              # Issue + Responder
│       ├── ApproveLCFlow.kt            # Approve + Responder
│       ├── AmendLCFlow.kt              # Amend + Responder
│       ├── PresentDocumentsFlow.kt     # Present docs + Responder
│       ├── SettleLCFlow.kt             # Settle + Responder
│       └── QueryFlows.kt              # Vault queries (3 flows)
├── api/                                # Spring Boot REST Gateway
│   └── src/main/kotlin/com/tradefinance/api/
│       ├── Application.kt
│       └── TradeFinanceController.kt   # 7 REST endpoints
├── build.gradle                        # Root build config
├── settings.gradle
└── README.md
```

## Smart Contract Commands

### LetterOfCreditContract
| Command | Input State | Output State | Rules |
|---------|-------------|--------------|-------|
| Issue | ∅ | ISSUED | Amount > 0, terms not empty, parties differ |
| Approve | ISSUED/ADVISED | APPROVED | Linear ID preserved |
| Reject | ISSUED/ADVISED | REJECTED | — |
| Amend | ISSUED/APPROVED | AMENDED | Amount > 0 |
| PresentDocuments | APPROVED | DOCUMENTS_PRESENTED | ≥ 1 doc hash |
| Settle | DOCUMENTS_PRESENTED | SETTLED | — |

### TradeDocumentContract
| Command | Input State | Output State | Rules |
|---------|-------------|--------------|-------|
| Submit | ∅ | Unverified | Hash & description not empty, parties differ |
| Verify | Unverified | Verified | Verifier set, hash unchanged, ID preserved |

## REST API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/v1/health` | Health check |
| `GET` | `/api/v1/network` | Network info |
| `POST` | `/api/v1/lc/issue` | Issue a Letter of Credit |
| `POST` | `/api/v1/lc/{id}/approve` | Approve an LC |
| `POST` | `/api/v1/lc/{id}/present-documents` | Present trade documents |
| `POST` | `/api/v1/lc/{id}/settle` | Settle an LC |
| `GET` | `/api/v1/lc` | Query all LCs |

## Contract Tests

| Test Class | Tests | Coverage |
|------------|-------|---------|
| LetterOfCreditContractTest | 10 | Issue, Approve, Settle, PresentDocuments |
| TradeDocumentContractTest | 6 | Submit, Verify, tampering |
| **Total** | **16** | **All contract commands + error paths** |

## Setup

### Prerequisites
- JDK 17+
- Gradle 8.5+

### Build
```bash
./gradlew build
```

### Run API
```bash
./gradlew :api:bootRun
```

### Run Contract Tests
```bash
./gradlew :contracts:test
```

## Dependencies

- [R3 Corda](https://www.corda.net/) 4.12 — Enterprise DLT platform
- [Kotlin](https://kotlinlang.org/) 1.9 — JVM language
- [Spring Boot](https://spring.io/projects/spring-boot/) 3.2 — REST API framework
- [JUnit 5](https://junit.org/junit5/) — Testing framework

## License

MIT

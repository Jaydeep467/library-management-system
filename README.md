# 📚 Library Management System

> Production-grade microservices backend built with Java Spring Boot — event-driven architecture, Redis caching, JWT auth, and automated CI/CD.

![Java](https://img.shields.io/badge/Java_17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.2-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![Kafka](https://img.shields.io/badge/Apache_Kafka-231F20?style=flat-square&logo=apachekafka&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-DC382D?style=flat-square&logo=redis&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL_15-4169E1?style=flat-square&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat-square&logo=docker&logoColor=white)
![CI/CD](https://img.shields.io/badge/GitHub_Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white)

---

## Architecture

```
                        ┌─────────────────────┐
                        │     API Gateway      │
                        │   :8080  JWT Auth    │
                        └──────────┬──────────┘
                                   │
              ┌────────────────────┼────────────────────┐
              │                    │                    │
    ┌─────────▼────────┐  ┌───────▼────────┐  ┌───────▼────────┐
    │   Book Service   │  │  User Service  │  │  Txn Service   │
    │     :8081        │  │    :8082       │  │    :8083       │
    │  Redis Cache ⚡  │  │  JWT issuer    │  │  Fine calc     │
    └─────────┬────────┘  └───────┬────────┘  └───────┬────────┘
              │                   │                    │
              └───────────────────┼────────────────────┘
                                  │ Kafka Events
                        ┌─────────▼─────────┐
                        │ Notification Svc  │
                        │    :8084          │
                        │  Email / SMS      │
                        └───────────────────┘

   Infrastructure: PostgreSQL · Redis · Apache Kafka · Zookeeper
```

---

## Key Features

| Feature | Implementation |
|---|---|
| **Microservices** | 4 independent Spring Boot services + API Gateway |
| **Event-driven** | Kafka topics: `book-events`, `transaction-events` |
| **Redis caching** | Book catalog + availability (60% latency reduction) |
| **JWT Auth** | Role-based: `ADMIN`, `LIBRARIAN`, `MEMBER` |
| **Fine calculation** | Automated overdue detection via `@Scheduled` cron |
| **Test coverage** | 85%+ via JUnit 5 + JaCoCo |
| **API docs** | Swagger UI at `/swagger-ui.html` per service |
| **CI/CD** | GitHub Actions: test → coverage check → Docker build |

---

## Services

| Service | Port | Responsibility |
|---|---|---|
| `api-gateway` | 8080 | JWT validation, routing, rate limiting |
| `book-service` | 8081 | Book CRUD, Redis availability cache |
| `user-service` | 8082 | Auth, JWT issuance, role management |
| `transaction-service` | 8083 | Borrow/return, fine calculation |
| `notification-service` | 8084 | Kafka consumer, email/SMS alerts |

---

## Quickstart

```bash
# Clone
git clone https://github.com/Jaydeep467/library-management-system.git
cd library-management-system

# Start everything (PostgreSQL + Redis + Kafka + all services)
docker compose up -d

# Wait ~30s for services to initialize, then test
curl http://localhost:8080/actuator/health
```

---

## API Reference

### Auth
```
POST /api/v1/auth/register    Register new user
POST /api/v1/auth/login       Get JWT token
```

### Books (requires JWT)
```
GET    /api/v1/books                    List all books (paginated)
GET    /api/v1/books/{id}               Get book by ID
GET    /api/v1/books/isbn/{isbn}        Get by ISBN
GET    /api/v1/books/search?query=...   Full-text search
GET    /api/v1/books/{id}/availability  Check availability (cached)
POST   /api/v1/books                    Add book [ADMIN, LIBRARIAN]
PUT    /api/v1/books/{id}               Update book [ADMIN, LIBRARIAN]
DELETE /api/v1/books/{id}               Delete book [ADMIN]
```

### Transactions (requires JWT)
```
POST /api/v1/transactions/borrow        Borrow a book
POST /api/v1/transactions/{id}/return   Return a book
GET  /api/v1/transactions/user/{id}     User transaction history
GET  /api/v1/transactions/active        Active borrows
```

---

## Database Schema

```sql
-- books (book-service)
CREATE TABLE books (
    id               BIGSERIAL PRIMARY KEY,
    title            VARCHAR NOT NULL,
    author           VARCHAR NOT NULL,
    isbn             VARCHAR(13) UNIQUE NOT NULL,
    genre            VARCHAR NOT NULL,
    publisher        VARCHAR NOT NULL,
    publication_year INTEGER,
    total_copies     INTEGER NOT NULL,
    available_copies INTEGER NOT NULL,
    status           VARCHAR NOT NULL DEFAULT 'AVAILABLE',
    created_at       TIMESTAMP,
    updated_at       TIMESTAMP
);

-- transactions (transaction-service)
CREATE TABLE transactions (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT NOT NULL,
    book_id      BIGINT NOT NULL,
    status       VARCHAR NOT NULL,
    borrow_date  DATE NOT NULL,
    due_date     DATE NOT NULL,
    return_date  DATE,
    fine_amount  DECIMAL DEFAULT 0.0,
    created_at   TIMESTAMP
);
```

---

## Running Tests

```bash
# Unit tests with coverage
cd book-service && mvn test jacoco:report

# View coverage report
open target/site/jacoco/index.html
```

---

## Tech Stack

`Java 17` · `Spring Boot 3.2` · `Spring Security` · `Spring Data JPA` · `Apache Kafka` · `Redis` · `PostgreSQL` · `Docker` · `JUnit 5` · `JaCoCo` · `Swagger/OpenAPI` · `GitHub Actions`

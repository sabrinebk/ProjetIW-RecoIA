# RecoIA backend

Java 21 / Spring Boot 3.4 / Spring Cloud microservices and Python FastAPI AI service.

## Services
- discovery-server : Eureka (8761)
- config-server : centralized configuration (8888)
- api-gateway : single client entry point (8080)
- user-service : profiles, roles and interests (8081)
- catalog-service : books, authors/categories metadata, REST + GraphQL (8082)
- interaction-service : views, ratings, reviews, favorites and feedback (8083)
- recommendation-service : recommendation orchestration (8084)
- analytics-service : administrator metrics (8085)
- ai-service : FastAPI hybrid scoring and gRPC endpoint (8000 / 50051)

Each business service owns a separate MySQL database. The compose file uses one MySQL server with separate schemas for local development.

## Start
1. Copy `.env.example` to `.env` and change passwords.
2. Run `docker compose up --build`.
3. Check gateway health at `http://localhost:8080/actuator/health`.
4. Swagger UI is available on each service at `/swagger-ui.html`.

The Python AI service starts in deterministic TF-IDF/content mode without downloading a model. It can optionally use multilingual sentence-transformers by setting `USE_SENTENCE_TRANSFORMERS=true`.

## Public catalog providers
Catalog enrichment calls Google Books and Open Library APIs on demand. Responses are normalized and persisted; provider outages do not prevent local catalog browsing.

## Test data
Run `docker compose --profile seed up --build seed-data` to create at least 30 synthetic student accounts and representative interactions. Credentials are documented in the seed output; change them before deployment.

## API overview
- `/api/users`, `/api/auth/register`, `/api/auth/login`
- `/api/books`, `/graphql`
- `/api/interactions/**`
- `/api/recommendations/{studentId}`
- `/api/analytics/**`
- `/api/admin/**` (admin operations)

For production: use a secret manager, TLS, database migrations/backups, rate limiting and replace demo credentials.

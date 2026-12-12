# RecoIA backend

Java 21 / Spring Boot 3.4 / Spring Cloud microservices and Python FastAPI AI service. The Angular + Tailwind frontend is in the sibling `../frontend` directory and is included in Docker Compose.

## Services and ports

| Service | Port | Responsibility |
|---|---:|---|
| Frontend (Nginx) | 8088 | Angular application and reverse proxy |
| Discovery Server | 8761 | Eureka service registry |
| Config Server | 8888 | Spring Cloud Config native profile |
| API Gateway | 8080 | Single entry point, JWT verification and role checks |
| User Service | 8081 | Registration, BCrypt passwords, student profile and JWT issuance |
| Catalog Service | 8082 | Book CRUD, Google Books import/search, Open Library lookup and GraphQL |
| Interaction Service | 8083 | Views, ratings, comments, favorites and recommendation feedback |
| Recommendation Service | 8084 | Loads user/catalog/interaction snapshots and calls AI |
| Analytics Service | 8085 | Catalog and interaction metrics for administrators |
| AI Service | 8000 / 50051 | FastAPI hybrid ranking and gRPC health bridge |

Each business service has its own MySQL schema. The local Compose stack uses one MySQL server with separate databases.

## Start locally with Docker

1. Copy `.env.example` to `.env` and replace all passwords and the JWT secret.
2. From this directory run `docker compose up --build`.
3. Open the Angular app at `http://localhost:8088`. API Gateway: `http://localhost:8080`; Eureka dashboard: `http://localhost:8761`; AI health: `http://localhost:8000/health`.
4. GraphQL endpoint: `http://localhost:8080/graphql` (requires a valid bearer token).

To generate the required demo data, run `docker compose --profile seed up --build seed-data`. This creates 30 synthetic students, one administrator and sample book metadata. Demo credentials:
- Student: `student01@recoia.test` through `student30@recoia.test`, password `Student123!`
- Admin: `admin@recoia.test`, password `Admin123!`

Change demo credentials and the JWT secret before any deployment.

## Frontend development

From `../frontend` run `npm install` and `npm start`. The dev server listens on port 4200 and its proxy forwards `/api` and `/graphql` to port 8080. Angular only communicates with the Gateway, never directly with MySQL or the business service ports.

## Main routes

- Public: `POST /api/auth/register`, `POST /api/auth/login`
- Users: `GET /api/users/{id}`, `GET /api/users`, `PUT /api/users/{id}/interests`
- Books: `GET /api/books?q=&category=`, `GET /api/books/{id}`, admin `POST/PUT/DELETE /api/books`
- External catalogue: `GET /api/books/search/external?q=`, `POST /api/books/import/google-books?q=`, `POST /api/books/import/json`, `POST /api/books/import/csv` (multipart field `file`), `GET /api/books/search/open-library?q=`, `POST /api/books/enrich/open-library/{isbn}`
- GraphQL: `POST /graphql`
- Interactions: `POST /api/interactions`, `GET /api/interactions/students/{id}`, `GET /api/interactions/favorites/{studentId}`, `POST /api/interactions/feedback`
- Recommendations: `GET /api/recommendations/{studentId}?limit=12`, `POST /api/recommendations/reindex`
- Admin analytics: `GET /api/analytics/overview`, `GET /api/analytics/top-books`

All API routes except registration/login require a signed JWT. Catalog mutations and analytics routes require the ADMIN role.

## Recommendation approach

The AI service uses a transparent hybrid baseline:
- Content-based similarity from student interests, book title, description, authors and categories.
- Collaborative signal from positive ratings by students with overlapping positive ratings.
- Collaborative weight grows with the student's interaction history (up to 65%).
- Books already interacted with and explicitly rejected are filtered out.

The recommendation service supplies live catalogue, profile and interaction snapshots to the AI service. This implementation is intentionally dependency-light and deterministic; a multilingual embedding model can be added later without changing the API contract.

## Data sources

Google Books API and Open Library are called on demand. Metadata is persisted in MySQL; no downloaded CSV dataset is required. The demo seed is synthetic test data only.

## Verification

GitHub Actions compiles all Maven modules, checks Python syntax and builds the Angular frontend. Docker image startup and end-to-end workflows still need to be exercised in the target environment.

## Important remaining production work

Before public deployment, add rate limiting, stricter ownership checks (a student must only mutate their own interactions/profile), robust pagination and validation, database migrations, resilient retries/timeouts, secrets management and end-to-end integration tests. The Config Server is present as infrastructure but the services currently use their local application.yml defaults rather than importing remote configuration.

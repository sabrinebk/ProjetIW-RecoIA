# RecoIA — Intelligent Book Recommendation System

Full-stack application built with Spring Boot microservices, MySQL, Angular + Tailwind CSS and a Python AI recommendation service.

- Frontend: [frontend/](frontend/) — Angular student and administrator experiences.
- Backend: [backend/](backend/) — API Gateway, Eureka, Config Server, business microservices and AI.
- Architecture and database documentation: [docs/FRONTEND-BACKEND-DATABASE.md](docs/FRONTEND-BACKEND-DATABASE.md).

## Quick start

From `backend/`, configure `.env` then run `docker compose up --build`. The application UI is served at http://localhost:8088 and the API Gateway at http://localhost:8080.

For local Angular development, run `npm install && npm start` inside `frontend/`; the Angular dev proxy forwards `/api` to the gateway on port 8080.

Read the architecture document before presenting or deploying the project. End-to-end runtime verification is still required on the target machine.

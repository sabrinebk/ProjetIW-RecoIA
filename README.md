# RecoIA — Intelligent Book Recommendation System

Application full-stack de recommandation personnalisée de livres.

- Frontend : Angular 19 + Tailwind CSS dans [frontend/](frontend/).
- Backend : microservices Java 17 / Spring Boot dans [backend/](backend/).
- IA : Python + FastAPI + gRPC dans `backend/ai-service/`.
- Base de données : MySQL.
- Architecture : [documentation détaillée](docs/FRONTEND-BACKEND-DATABASE.md).

## Prérequis (sans Docker)
JDK 17, Maven 3.9+, MySQL de WampServer sur le port 3308, Python 3.11+, Node.js 20+ et npm.

## Démarrage
1. Exécuter `backend/database/local-init.sql` dans MySQL avec un compte administrateur.
2. Depuis `backend/`, lancer `./start-local.ps1` dans PowerShell.
3. Démarrer FastAPI dans `backend/ai-service/` (voir [backend/README.md](backend/README.md)).
4. Depuis `frontend/`, exécuter `npm install` puis `npm start`.
5. Ouvrir http://localhost:4200.

Aucun conteneur Docker ni serveur Nginx n'est nécessaire.

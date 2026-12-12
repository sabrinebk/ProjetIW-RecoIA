# RecoIA — Documentation détaillée Frontend, Backend et Base de données

## 1. Objectif fonctionnel

RecoIA est une application web de recommandation personnalisée de livres. Elle distingue deux rôles :
- **Étudiant** : crée son compte, renseigne son profil et ses centres d'intérêt, explore le catalogue, consulte les fiches livres, note et commente, ajoute des favoris, reçoit des recommandations et accepte ou rejette chaque suggestion.
- **Administrateur** : gère le catalogue, importe des fichiers CSV/JSON ou enrichit le catalogue via les API publiques, consulte les indicateurs et demande la réindexation du moteur IA.

Le frontend couvre les scénarios de la fiche et du document fonctionnel : profil étudiant, exploration/recherche, consultation, notes, commentaires, favoris, recommandations explicables, retour étudiant, CRUD catalogue, import et dashboard administrateur.

## 2. Architecture globale

```mermaid
flowchart LR
  U[Étudiant / Administrateur] --> A[Angular 19 + Tailwind CSS]
  A -->|REST + Bearer JWT| G[Spring Cloud API Gateway :8080]
  G --> US[User Service :8081]
  G --> CS[Catalog Service :8082]
  G --> IS[Interaction Service :8083]
  G --> RS[Recommendation Service :8084]
  G --> AS[Analytics Service :8085]
  RS --> AI[Python FastAPI + gRPC :8000 / 50051]
  RS --> CS
  RS --> US
  RS --> IS
  US --> UDB[(recoia_users)]
  CS --> CDB[(recoia_catalog)]
  IS --> IDB[(recoia_interactions)]
  RS --> RDB[(recoia_recommendations)]
  AS --> ADB[(recoia_analytics)]
  E[Eureka :8761] -. découverte .-> G
  CF[Config Server :8888] -. configuration .-> G
```

Angular appelle uniquement l'API Gateway. Il n'accède ni à MySQL ni aux ports internes des microservices. Chaque service métier possède son propre schéma de données.

## 3. Frontend Angular + Tailwind CSS

- Angular 19, composants standalone, Router, HttpClient et Forms.
- Tailwind CSS 3.4 avec mise en page responsive.
- `AuthService` gère la session utilisateur et le JWT dans `sessionStorage`.
- `authInterceptor` ajoute le bearer token aux requêtes API.
- `authGuard` protège les pages connectées et `adminGuard` protège l'espace administrateur.
- `ApiService` centralise les échanges avec l'API Gateway.

### Écrans et routes

| Route | Rôle | Fonction |
|---|---|---|
| `/` | Public | Présentation RecoIA et accès aux comptes |
| `/connexion` | Public | Connexion étudiant/administrateur |
| `/inscription` | Public | Inscription étudiant, intérêts, parcours, langue |
| `/catalogue` | Connecté | Recherche textuelle, filtre catégorie et cartes livres |
| `/livre/:id` | Connecté | Couverture, description, note, consultation, note utilisateur, commentaire et favori |
| `/recommandations` | Étudiant | Sélection IA, score, raison, accepter/rejeter |
| `/favoris` | Étudiant | Collection personnelle |
| `/profil` | Étudiant | Modification des centres d'intérêt, parcours et langue |
| `/admin` | Administrateur | Statistiques, top livres, CRUD, import CSV/Google Books et réindexation |

### Palette graphique

- Cocoa `#401A0D`
- Wine `#592222`
- Mist `#F2F2F2`
- Clay `#BF622C`
- Iris `#696DBF`

Les composants visuels incluent navigation, cartes de livres, champs, boutons, badges, tableaux, panneaux statistiques, formulaires et retours d'état. Les couvertures utilisent les URL des métadonnées et une image de remplacement si nécessaire.

## 4. Connexion Frontend ↔ Backend

En développement, Angular tourne sur `http://localhost:4200` et son proxy transfère `/api` et `/graphql` vers `http://localhost:8080`. En local, Angular sert l'application sur `http://localhost:4200` et son proxy transmet les requêtes à l'API Gateway sur le port 8080.

| Fonction UI | Méthode / URL Gateway | Service |
|---|---|---|
| Inscription | POST `/api/auth/register` | User |
| Connexion | POST `/api/auth/login` | User |
| Profil | GET `/api/users/{id}` | User |
| Préférences | PUT `/api/users/{id}/interests` | User |
| Catalogue | GET `/api/books?q=&category=` | Catalog |
| Détail | GET `/api/books/{id}` | Catalog |
| CRUD livre | POST/PUT/DELETE `/api/books` | Catalog |
| Interaction | POST `/api/interactions` | Interaction |
| Historique | GET `/api/interactions/students/{id}` | Interaction |
| Favoris | GET `/api/interactions/favorites/{studentId}` | Interaction |
| Retour IA | POST `/api/interactions/feedback` | Interaction |
| Recommandations | GET `/api/recommendations/{studentId}?limit=12` | Recommendation → AI |
| Dashboard | GET `/api/analytics/overview`, `/top-books` | Analytics |
| Import CSV | POST multipart `/api/books/import/csv` | Catalog |
| Import Google Books | POST `/api/books/import/google-books?q=` | Catalog |
| Réindexation | POST `/api/recommendations/reindex` | Recommendation → AI |

### Types d'interaction

- `VIEW` : consultation.
- `RATING` : note de 1 à 5.
- `FAVORITE` : ajout aux favoris.
- `COMMENT` : commentaire textuel.
- `RECOMMENDATION_FEEDBACK` : verdict accepté/refusé.

REST est le canal principal du frontend. GraphQL est exposé par Catalog Service pour interroger le catalogue. gRPC est utilisé par Recommendation Service pour le pont avec AI Service ; le classement détaillé transite actuellement via FastAPI REST.

## 5. Backend et responsabilités

| Service | Responsabilité | Schéma |
|---|---|---|
| API Gateway | Point d'entrée, validation JWT, routage, CORS et rôle | Aucun |
| Discovery Server | Registre Eureka | Aucun |
| Config Server | Configuration centralisée | Aucun |
| User Service | Inscription, connexion, BCrypt, JWT, profil, intérêts | `recoia_users` |
| Catalog Service | Livres, recherche, import, métadonnées, GraphQL | `recoia_catalog` |
| Interaction Service | Vues, notes, commentaires, favoris, feedback | `recoia_interactions` |
| Recommendation Service | Collecte du profil/historique/catalogue et orchestration IA | `recoia_recommendations` |
| Analytics Service | Agrégats du tableau de bord | `recoia_analytics` |
| AI Service | Score content-based + signal collaboratif, exclusion des rejets | Fichiers et calculs Python |

## 6. Base de données MySQL

Le serveur MySQL installé localement héberge les schémas distincts des services. Les relations inter-services sont des identifiants échangés via API, et non des jointures SQL entre schémas.

### Schémas et entités principales

**`recoia_users`**
- `users` : id, full_name, email unique, password_hash BCrypt, role, interests, study_program, preferred_language, created_at.

**`recoia_catalog`**
- `books` : id, title, isbn, authors, categories, description, published_year, thumbnail_url, language, average_rating, ratings_count, active, created_at.

**`recoia_interactions`**
- `interactions` : id, student_id, book_id, type, rating, comment, accepted, created_at.

**`recoia_recommendations`**
- Schéma de persistance réservé à l'historique des recommandations : étudiant, livre, score, raison, statut, date de génération.

**`recoia_analytics`**
- Schéma destiné aux événements et agrégats de consultation, recommandation, acceptation et rejet.

Les couvertures et liens d'aperçu sont conservés sous forme d'URL, pas de blobs binaires dans MySQL. Les tables de chaque service sont créées par JPA dans l'environnement actuel.

## 7. Sources de livres et multimédia

Catalog Service permet les recherches/imports Google Books et Open Library. Les couvertures sont affichées dans les cartes et les fiches. L'import CSV attend actuellement les colonnes :
`title,authors,categories,description,isbn,language`

Les données de seed sont synthétiques et servent aux tests ; le catalogue peut être enrichi à la demande par les API publiques.

## 8. Démarrage

### Exécution locale sans Docker

Prérequis : JDK 17, Maven 3.9+, MySQL 8 local, Python 3.11+, Node.js 20+ et npm.

1. Exécuter `backend/database/local-init.sql` dans MySQL avec un compte administrateur.
2. Depuis `backend/`, lancer `./start-local.ps1` dans PowerShell.
3. Dans `backend/ai-service/`, créer un environnement Python, installer `requirements.txt`, puis lancer `uvicorn app.main:app --host 127.0.0.1 --port 8000`.
4. Depuis `frontend/` :
```bash
npm install
npm start
```
Ouvrir `http://localhost:4200`. Le proxy Angular transmet les appels à la Gateway sur `http://localhost:8080`.

## 9. Validation et limites

Le code frontend et les URL d'API ont été alignés sur les contrôleurs présents. La compilation Angular, le démarrage Docker complet, les tests de parcours et la compatibilité de chaque réponse réelle doivent encore être exécutés sur la machine cible : le projet n'est donc pas encore certifié end-to-end.

Travaux backend à compléter avant production :
- renforcer l'autorisation de propriété pour empêcher un étudiant de modifier le profil ou les interactions d'un autre ;
- compléter la persistance/historique des recommandations et les événements analytics ;
- synchroniser les notes moyennes du catalogue après notation ;
- ajouter pagination, validations, migrations SQL, tests d'intégration et tests end-to-end ;
- centraliser réellement la configuration via Config Server et renforcer timeouts/retries ;
- remplacer le ping gRPC de santé par un contrat gRPC métier si le classement doit être transporté via gRPC.

Les guards Angular sont une aide de navigation, pas une frontière de sécurité : les contrôles backend restent indispensables.

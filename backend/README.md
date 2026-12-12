# RecoIA backend — exécution locale sans Docker

Backend Java 17 / Spring Boot 3.4 et service IA Python FastAPI. Le frontend Angular + Tailwind est dans `../frontend`.

## Prérequis
- JDK 17
- Maven 3.9+
- MySQL de WampServer, démarré sur le port 3308
- Python 3.11+
- Node.js 20+ et npm

## Services et ports

| Service | Port | Rôle |
|---|---:|---|
| Angular | 4200 | Interface web |
| Discovery Server | 8761 | Registre Eureka |
| Config Server | 8888 | Configuration |
| API Gateway | 8080 | Entrée unique, JWT et routage |
| User Service | 8081 | Comptes et profils |
| Catalog Service | 8082 | Catalogue et GraphQL |
| Interaction Service | 8083 | Notes, commentaires, favoris |
| Recommendation Service | 8084 | Orchestration IA |
| Analytics Service | 8085 | Statistiques |
| AI Service | 8000 / 50051 | FastAPI et gRPC |

## 1. Préparer MySQL
Démarre MySQL depuis Windows Services ou MySQL Workbench. Ouvre phpMyAdmin depuis WampServer, connecte-toi au serveur MySQL (port 3308) avec ton compte administrateur (souvent `root`, mot de passe vide si tu ne l'as pas changé), puis exécute `database/local-init.sql`. Les services utilisent `localhost:3308`, utilisateur `recoia`, mot de passe `recoia`.

## 2. Démarrer les services Java
Depuis le dossier `backend/`, exécute dans PowerShell :

```powershell
.\start-local.ps1
```

Une fenêtre PowerShell est ouverte par microservice. Eureka est lancé en premier. Attends que les services soient initialisés.

Pour lancer un service séparément, ouvre un terminal dans `backend/` et exécute par exemple :

```powershell
mvn -pl discovery-server spring-boot:run
```

Les modules disponibles : `discovery-server`, `config-server`, `user-service`, `catalog-service`, `interaction-service`, `recommendation-service`, `analytics-service`, `api-gateway`.

## 3. Service IA Python
Dans un terminal :

```powershell
cd backend/ai-service
py -3.11 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
uvicorn app.main:app --host 127.0.0.1 --port 8000
```

Si PowerShell bloque l'activation : `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass`, puis réactive l'environnement.

## 4. Frontend Angular
Dans un autre terminal :

```powershell
cd frontend
npm install
npm start
```

Ouvre `http://localhost:4200`. Le proxy Angular envoie `/api` et `/graphql` vers le Gateway sur le port 8080.

## 5. Données de démonstration
Après la préparation de MySQL :

```powershell
cd backend/seed-data
py -3.11 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
python seed.py
```

Comptes : `student01@recoia.test` à `student30@recoia.test` / `Student123!`; administrateur `admin@recoia.test` / `Admin123!`.

## Vérification et limites
La CI compile les modules Maven en Java 17, vérifie la syntaxe Python et construit Angular. Le démarrage réel et les parcours end-to-end doivent être vérifiés sur la machine cible ; ils ne sont pas déclarés validés ici.

Avant production, renforcer les contrôles de propriété des profils/interactions, compléter la persistance des recommandations et les événements analytics, synchroniser les notes moyennes, ajouter pagination/validation/migrations/tests d'intégration, et durcir les secrets, timeouts et retries.

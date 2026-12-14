# RecoIA backend — Goodbooks-10k + APIs

Backend Java 17 / Spring Boot 3.4, microservices, MySQL (WampServer, port 3308) et service IA Python FastAPI/gRPC. Frontend Angular + Tailwind dans `../frontend`.

## Sources de données

1. **Goodbooks-10k** : source initiale du catalogue (10 000 livres), métadonnées, tags, notes historiques et listes « to-read ».
2. **Google Books API** : recherche et import à la demande, métadonnées complémentaires et couvertures.
3. **Open Library API** : recherche et import à la demande, sujets, années et couvertures.

L'ancien UCSD Goodreads Book Graph et ses cinq fichiers ne font plus partie du processus RecoIA.

Les utilisateurs Goodbooks sont des identifiants synthétiques négatifs dans `recoia_interactions`, jamais des comptes dans `recoia_users`. Les types `DATASET_RATING` et `DATASET_TO_READ` distinguent les données historiques des actions réelles des étudiants (`RATING`, `COMMENT`, `FAVORITE`, etc.).

Open Library est utilisé pour les recherches ponctuelles, pas pour un import massif. Respecter ses limites d'utilisation, identifier les requêtes via `OPEN_LIBRARY_CONTACT` (adresse de contact fournie par le propriétaire du projet) et éviter les appels répétés. Google Books permet les recherches publiques ; `GOOGLE_BOOKS_API_KEY` peut être configurée pour identifier l'application et gérer les quotas.

## Services et ports

| Service | Port | Rôle |
|---|---:|---|
| Angular | 4200 | Interface web |
| Discovery Server | 8761 | Registre Eureka |
| Config Server | 8888 | Configuration |
| API Gateway | 8080 | Entrée unique, JWT et routage |
| User Service | 8081 | Comptes et profils |
| Catalog Service | 8082 | Catalogue, import API et GraphQL |
| Interaction Service | 8083 | Notes, commentaires, favoris et historique dataset |
| Recommendation Service | 8084 | Orchestration IA |
| Analytics Service | 8085 | Statistiques |
| AI Service | 8000 / 50051 | FastAPI et gRPC |

## 1. Préparer MySQL

Démarre MySQL WampServer sur le port 3308. Dans phpMyAdmin, exécute `database/local-init.sql`. Le script crée les cinq bases : `recoia_users`, `recoia_catalog`, `recoia_interactions`, `recoia_recommendations`, `recoia_analytics`, ainsi que l'utilisateur local `recoia`.

## 2. Créer les comptes et les tables initiales

Depuis PowerShell :

```powershell
cd backend/seed-data
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
python seed.py
```

Ce script crée les comptes de démonstration et les tables users/books/interactions. Il ne crée plus de faux livres ni de fausses notes de démonstration. Les comptes :
- Admin : `admin@recoia.test` / `Admin123!`
- Étudiants : `student01@recoia.test` à `student30@recoia.test` / `Student123!`

## 3. Télécharger et importer Goodbooks-10k

Toujours dans `backend/seed-data` :

```powershell
python download_goodbooks.py
python import_goodbooks.py
```

Le téléchargement récupère les cinq CSV publics : `books.csv`, `ratings.csv`, `book_tags.csv`, `tags.csv`, `to_read.csv`.

Par défaut, l'import ajoute jusqu'à 250 000 notes et 50 000 entrées « to-read » pour préserver les ressources d'un poste de développement. Pour importer toutes les interactions du dataset :

```powershell
python import_goodbooks.py --max-ratings 0 --max-to-read 0
```

Si une ancienne base contient des lignes importées par l'ancien importeur UCSD, sauvegarder les bases puis exécuter une seule fois `database/migrate-to-goodbooks.sql` avant l'import Goodbooks.

L'import est relançable : les livres sont identifiés par `gb:<work_id>` et seules les interactions de types `DATASET_RATING` et `DATASET_TO_READ` sont remplacées. Les interactions réelles RecoIA sont conservées.

Documentation détaillée : [GOODBOOKS_IMPORT.md](seed-data/GOODBOOKS_IMPORT.md).

## 4. Installer et compiler les microservices Java

Depuis `backend/` :

```powershell
mvn clean install -DskipTests
```

## 5. Installer le service IA

Depuis `backend/ai-service` :

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
```

## 6. Démarrer le backend

Depuis `backend/` :

```powershell
.\start-local.ps1
```

Le script démarre l'infrastructure technique, le service IA, puis les cinq services métier. Garde les fenêtres PowerShell ouvertes.

## 7. Installer et démarrer Angular

Depuis `frontend/` :

```powershell
npm.cmd install
npm.cmd run build
npm.cmd start
```

Ouvre `http://localhost:4200`.

## 8. Imports API à la demande

Le Catalog Service expose :
- `GET /api/books/search/external?q=...` : recherche Google Books.
- `POST /api/books/import/google-books?q=...` : import de 40 résultats au maximum.
- `GET /api/books/search/open-library?q=...` : recherche Open Library.
- `POST /api/books/import/open-library?q=...` : import de 20 résultats au maximum.

Les imports externes utilisent ISBN lorsqu'il existe, puis une correspondance titre/auteur pour éviter les doublons avec Goodbooks ; un identifiant de source stable est utilisé sinon, afin d'éviter les doublons lors des imports répétés. Les réponses importées sont persistées dans `recoia_catalog`. Ne pas automatiser des imports massifs depuis Open Library.

## 9. Contrôles SQL

```sql
SELECT COUNT(*) FROM recoia_catalog.books WHERE isbn LIKE 'gb:%';
SELECT type, COUNT(*) FROM recoia_interactions.interactions
 WHERE type IN ('DATASET_RATING','DATASET_TO_READ') GROUP BY type;
SELECT id,full_name,email,role FROM recoia_users.users;
```

## Limites de validation

La mise à jour du dépôt ne signifie pas que les services ont été exécutés sur le PC local. Après récupération, compiler Maven, construire Angular et exécuter les imports sur la machine cible. Tester ensuite connexion, catalogue, favoris, commentaires, notes et recommandations.

# Migration Goodbooks-10k — RecoIA

La source du dataset est désormais **Goodbooks-10k**. L'ancien importeur UCSD Book Graph n'est plus utilisé.

## Sources et limites

- Goodbooks-10k : 10 000 livres, métadonnées, tags, environ six millions de notes, et listes « to-read ».
- Les notes et listes historiques sont importées avec des IDs de lecteurs synthétiques négatifs et les types `DATASET_RATING` / `DATASET_TO_READ`. Aucun compte utilisateur RecoIA n'est créé.
- Les actions réelles (favoris, notes, commentaires) des étudiants RecoIA restent séparées.
- Open Library et Google Books servent à la recherche/enrichissement à la demande, pas à un téléchargement massif.
- Open Library demande une identification User-Agent, une fréquence limitée et la mise en cache des réponses. Respecter ses conditions d'utilisation.

## Télécharger les fichiers

Depuis PowerShell, dans `backend/seed-data` :

```powershell
py -3.12 -m pip install -r requirements.txt
py -3.12 download_goodbooks.py
```

Les cinq CSV sont placés dans `backend/seed-data/goodbooks/` :
`books.csv`, `ratings.csv`, `book_tags.csv`, `tags.csv`, `to_read.csv`.

## Importer dans MySQL

Après avoir exécuté `backend/database/local-init.sql` et `python seed.py` :

```powershell
py -3.12 import_goodbooks.py
```

Par défaut, l'import prend jusqu'à 1 000 000 de notes et 250 000 entrées « to-read » pour limiter la charge locale. Pour importer toutes les notes et toutes les entrées « to-read » :

```powershell
py -3.12 import_goodbooks.py --max-ratings 0 --max-to-read 0
```

L'import est relançable : il met à jour les livres identifiés par `gb:<work_id>` et remplace uniquement les interactions historiques Goodbooks (les interactions RecoIA ne sont pas supprimées).

## Correspondance

- `books.csv` : `recoia_catalog.books`. La clé de rapprochement des notes est `work_id`.
- `book_tags.csv` + `tags.csv` : catégories/tags du catalogue, limités aux 8 tags les plus fréquents.
- `ratings.csv` : `recoia_interactions.interactions` avec `DATASET_RATING`.
- `to_read.csv` : `recoia_interactions.interactions` avec `DATASET_TO_READ`.
- `recoia_users` : uniquement les vrais comptes de démonstration et les utilisateurs inscrits dans RecoIA.

## Vérification SQL

```sql
SELECT COUNT(*) FROM recoia_catalog.books WHERE isbn LIKE 'gb:%';
SELECT type, COUNT(*) FROM recoia_interactions.interactions
 WHERE type IN ('DATASET_RATING','DATASET_TO_READ') GROUP BY type;
```

Le dataset est publié sous licence CC BY-SA 4.0 : conserver l'attribution et respecter les obligations de partage à l'identique applicables aux adaptations.

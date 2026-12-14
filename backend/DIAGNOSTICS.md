# RecoIA — diagnostics locaux

Ce diagnostic aide à identifier les erreurs qui apparaissent **pendant l'utilisation** de l'application, même lorsque les microservices ont réussi à démarrer.

## 1. Démarrer les services avec la collecte des logs

Depuis PowerShell :

```powershell
cd C:\Users\bouka\Desktop\RecoIA\ProjetIW-RecoIA\backend
.\start-local.ps1
```

Les fenêtres PowerShell restent visibles. En parallèle, leurs sorties sont enregistrées dans `backend/logs/` :

- `user-service.log`
- `catalog-service.log`
- `interaction-service.log`
- `recommendation-service.log`
- `api-gateway.log`
- `ai-service.log`
- `ai-grpc.log`

Les journaux sont locaux et exclus de Git.

> Important : cette collecte commence avec les services lancés par la version mise à jour de `start-local.ps1`. Les processus déjà ouverts ne sont pas automatiquement instrumentés. Arrête les anciens processus et relance le script après avoir récupéré les changements.

## 2. Reproduire le problème

Ouvre RecoIA et reproduis l'action qui échoue : connexion, chargement du profil, favoris, interactions ou recommandations. Les erreurs émises par les microservices sont ajoutées aux fichiers correspondants.

Le service Recommendation écrit maintenant un message explicite lorsqu'un appel vers Catalog, Interaction, User ou AI échoue. Interaction journalise aussi les échecs de résolution du nom d'un lecteur dans les avis.

## 3. Générer un rapport compact

Ouvre un deuxième PowerShell :

```powershell
cd C:\Users\bouka\Desktop\RecoIA\ProjetIW-RecoIA\backend
.\diagnose.ps1
```

Le rapport `backend/logs/diagnostic-summary.txt` contient :
- les ports ouverts/fermés ;
- les états HTTP Actuator des microservices ;
- l'état de l'API HTTP de l'IA ;
- les dernières lignes correspondant aux erreurs fréquentes ;
- la taille et la date de mise à jour des fichiers de logs.

Le rapport est également ouvert dans le Bloc-notes.

## 4. Partager le résultat

Pour demander de l'aide, partage le fichier `diagnostic-summary.txt` et, si nécessaire, le fichier de log du service signalé en erreur. Masque les éventuels identifiants, jetons, mots de passe ou données personnelles avant de partager.

## Limites

- Un port ouvert confirme seulement qu'un processus écoute ; il ne prouve pas que les opérations métier fonctionnent.
- Actuator vérifie l'état de santé exposé par Spring Boot. Il ne teste pas tous les parcours frontend.
- Le rapport extrait des lignes d'erreur récentes ; il ne remplace pas les logs complets.
- Les fichiers de logs peuvent grossir pendant les longues sessions. Ils peuvent être archivés ou supprimés lorsque les services sont arrêtés.

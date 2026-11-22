# ResQLink – démarrage Docker

## Prérequis

- Docker Desktop ou Docker Engine
- Docker Compose v2

## Démarrage direct

Depuis la racine du projet :

```bash
docker compose up --build
```

Puis ouvrir :

- Application Angular : http://localhost:4200
- Service des demandes (`ResQLink`) : http://localhost:8080
- Service des offres/interventions (`offer-service`) : http://localhost:8081
- Service d'authentification, administration & modération (`auth-service`) : http://localhost:8082
- MySQL : `localhost:3307`

Compte MySQL créé par Compose :

- Utilisateur : `resqlink`
- Mot de passe : `resqlink`
- Base : `resqlink_requests`

Le compte root utilise le mot de passe `root`.

## Sécurité et variables d'environnement partagées

Les trois microservices partagent les variables suivantes dans `docker-compose.yml` :

- `JWT_SECRET` (défaut de développement : `ResQLinkSprint3SuperSecretJwtKeyForHs256Signing2026!`)
- `JWT_EXPIRATION_SECONDS` (défaut : `86400`)
- `INTERNAL_SERVICE_KEY` (défaut de développement : `resqlink-internal-dev-key`)

Le proxy Nginx (`docker/nginx.conf`) route automatiquement `/api/auth`, `/api/users`, `/api/admin` et `/api/reports` vers `http://auth-service:8082`.

## Comptes de démonstration (initialisés au démarrage de `auth-service`)

- Administrateur : `admin@resqlink.tn` / `Admin123!` (`ADMIN`)
- Bénéficiaire : `beneficiary@resqlink.tn` / `User123!` (`BENEFICIARY`)
- Bénévole : `volunteer@resqlink.tn` / `User123!` (`VOLUNTEER`)
- Coordinateur approuvé : `coordinator@resqlink.tn` / `User123!` (`COORDINATOR`, association *Croissant Rouge Local* `APPROVED`)
- Coordinateur en attente : `pending.coord@resqlink.tn` / `User123!` (`COORDINATOR`, association *Espoir Solidaire* `PENDING`)

## Arrêter

```bash
docker compose down
```

Pour supprimer aussi les données MySQL :

```bash
docker compose down -v
```

## Initialisation et migration

Le conteneur MySQL exécute `docker/mysql/init.sql` uniquement lors de sa première création. Ce script crée l'ensemble des tables des Sprints 1 à 3 (y compris `associations`, `users`, `password_reset_tokens` et `moderation_reports`).

Pour migrer une base MySQL existante sans recréer le volume, appliquer `sprint-3-us19-27-auth-admin-migration.sql`. Sinon, pour repartir d'une base neuve :

```bash
docker compose down -v
docker compose up --build
```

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
- Service des demandes : http://localhost:8080
- Service des offres/interventions : http://localhost:8081
- MySQL : `localhost:3307`

Compte MySQL créé par Compose :

- Utilisateur : `resqlink`
- Mot de passe : `resqlink`
- Base : `resqlink_requests`

Le compte root utilise le mot de passe `root`.

## Arrêter

```bash
docker compose down
```

Pour supprimer aussi les données MySQL :

```bash
docker compose down -v
```

## Initialisation

Le conteneur MySQL exécute `docker/mysql/init.sql` uniquement lors de sa première création. Ce script crée les tables avec les statuts US-10/11 et les colonnes US-12/13/14 nécessaires.

Après un changement du script MySQL sur une base déjà créée, recréer le volume :

```bash
docker compose down -v
docker compose up --build
```

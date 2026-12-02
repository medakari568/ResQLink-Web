# ResQLink

**ResQLink** est une plateforme d'entraide de proximité. Elle met en relation les personnes qui ont besoin d'aide (courses, vêtements, soutien scolaire…) avec des bénévoles et des associations vérifiées près de chez elles.

Projet d'intégration réalisé à l'ISET (Tunisie).

## Captures d'écran

### Accueil
![Page d'accueil](screenshots/accueil.png)

### Connexion
![Connexion](screenshots/connexion.png)

### Bénéficiaire : mes demandes
![Mes demandes](screenshots/beneficiaire-demandes.png)

### Bénéficiaire : nouvelle demande d'aide
![Nouvelle demande](screenshots/beneficiaire-nouvelle-demande.png)

### Bénévole : demandes en attente d'un bénévole
![Tableau des bénévoles](screenshots/benevole-demandes.png)

### Association : gestion des demandes
![Demandes de l'association](screenshots/association-dashboard.png)

### Association : statistiques d'impact
![Statistiques de l'association](screenshots/association-statistiques.png)

### Administration : comptes, associations et modération
![Centre d'administration](screenshots/admin-dashboard.png)

## Fonctionnalités

- **Bénéficiaires** : publier, modifier ou annuler une demande d'aide, consulter les offres des bénévoles et choisir à qui faire confiance.
- **Bénévoles** : parcourir les demandes (filtres par catégorie, lieu et date), proposer son aide, suivre l'historique des interventions et échanger par messagerie.
- **Associations (coordinateurs)** : créer et gérer les demandes de l'association, suivre les bénévoles et les statistiques d'impact.
- **Administrateurs** : gérer les comptes et les rôles, vérifier les associations, traiter les signalements de modération.
- Authentification JWT avec jetons de rafraîchissement, contrôle d'accès par rôle, notifications.

## Architecture

| Composant | Technologie | Port |
|---|---|---|
| `resqlink-frontend` | Angular 18, GSAP | 4200 |
| `ResQLink` (service des demandes) | Spring Boot, JPA | 8080 |
| `offer-service` (offres, interventions, messages, notifications) | Spring Boot, JPA | 8081 |
| `auth-service` (authentification, utilisateurs, admin, modération) | Spring Boot, Spring Security, JWT | 8082 |
| Base de données | MySQL 8 (`resqlink_requests`) | 3306 |
| `resqlink-mobile` | Android, Kotlin, Jetpack Compose | — |

## Branches

| Branche | Contenu |
|---|---|
| `main` | Sprint 1 : service des demandes, service des offres, frontend Angular |
| `feature/sprint-2` | Sprint 2 : suivi des interventions |
| `mohsen33-svg-sprint-2-help-workflows` | Sprint 2 et 3 : parcours d'aide (US12 à US18) |
| `feat/sprint-3-auth-admin-moderation` | **Version la plus complète** : authentification, administration, modération, refonte de l'interface, application mobile, Docker |
| `mobile` | Application Android |

Les captures ci-dessus proviennent de la branche `feat/sprint-3-auth-admin-moderation`.

## Lancer le projet

### Avec Docker (branche `feat/sprint-3-auth-admin-moderation`)

```bash
git checkout feat/sprint-3-auth-admin-moderation
docker compose up --build
```

Puis ouvrir http://localhost:4200.

### Sans Docker

Sur la branche `feat/sprint-3-auth-admin-moderation`. Prérequis : JDK 21, Node.js 18 ou plus, MySQL 8 sur le port 3306 (utilisateur `root` sans mot de passe, configuration par défaut des services).

```bash
# 1. Base de données
mysql -uroot -e "CREATE DATABASE IF NOT EXISTS resqlink_requests"

# 2. Les trois microservices, chacun dans un terminal
cd ResQLink && ./mvnw spring-boot:run
cd offer-service && ./mvnw spring-boot:run
cd auth-service && ./mvnw spring-boot:run

# 3. Le frontend
cd resqlink-frontend
npm install
npx ng serve --proxy-config proxy.conf.json
```

Sous Windows, `start-resqlink.bat` lance tout d'un coup.

### Comptes de démonstration

Sur la branche `feat/sprint-3-auth-admin-moderation`, ces comptes sont créés automatiquement au démarrage de `auth-service` :

| Rôle | E-mail | Mot de passe |
|---|---|---|
| Administrateur | `admin@resqlink.tn` | `Admin123!` |
| Bénéficiaire | `beneficiary@resqlink.tn` | `User123!` |
| Bénévole | `volunteer@resqlink.tn` | `User123!` |
| Coordinateur (association approuvée) | `coordinator@resqlink.tn` | `User123!` |
| Coordinateur (association en attente) | `pending.coord@resqlink.tn` | `User123!` |

> Ces identifiants et les secrets par défaut (`JWT_SECRET`, mots de passe MySQL) ne servent qu'au développement. Changez-les avant tout déploiement.

## Équipe

Projet réalisé par Mahdi Ghazouani et son équipe ([dépôt d'origine](https://github.com/MahdiGhazouani/ResQLink)).

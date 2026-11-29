# ResQLink Mobile — Android (Kotlin + Jetpack Compose)

Application Android native de **ResQLink**, connectée au backend Spring Boot du projet d’intégration
(auth-service, request-service, offer-service) via la passerelle Nginx.

## Lancer le projet

1. Démarrer le backend (dossier du projet d’intégration) :
   ```
   docker compose up --build
   ```
   La passerelle Nginx écoute sur `http://localhost:4200`.
2. Ouvrir le dossier `ResQLinkMobile` dans **Android Studio**, attendre la synchronisation Gradle.
3. Lancer sur l’émulateur. L’adresse par défaut est `http://10.0.2.2:4200/` (= le PC vu depuis l’émulateur).
   - Sur un **vrai téléphone** (même Wi-Fi que le PC) : écran de connexion → ⚙ → `http://<IP du PC>:4200/`.

### Sans Docker (MySQL local + Maven)

1. Créer la base : `mysql -uroot < ResQLink-integration/docker/mysql/init.sql` (MySQL sur 3306, root sans mot de passe = config par défaut des services).
2. Lancer les 3 services, chacun dans un terminal : `./mvnw spring-boot:run` dans `ResQLink`, `offer-service`, `auth-service`.
3. Lancer la passerelle qui remplace Nginx : `node ResQLink-integration/tools/dev-gateway.js` (port **4300**).
4. Dans l’app (⚙ sur l’écran de connexion) : `http://10.0.2.2:4300/` (émulateur) ou `http://<IP du PC>:4300/` (téléphone).

Comptes de démonstration (créés par auth-service) :

| Rôle | Email | Mot de passe |
|---|---|---|
| Admin | admin@resqlink.tn | Admin123! |
| Bénéficiaire | beneficiary@resqlink.tn | User123! |
| Bénévole | volunteer@resqlink.tn | User123! |
| Coordinateur (vérifié) | coordinator@resqlink.tn | User123! |
| Coordinateur (en attente) | pending.coord@resqlink.tn | User123! |

## Architecture (MVVM)

```
com.iset.resqlink
├── ResQLinkApp.kt              Application + AppContainer (injection simple)
├── data
│   ├── model/Models.kt         Data classes = JSON du backend
│   ├── remote/ResQLinkApi.kt   Interface Retrofit (tous les endpoints)
│   ├── remote/ApiClient.kt     OkHttp + intercepteur JWT + détection 401
│   ├── local/SessionStore.kt   Preferences DataStore
│   └── repository/             AuthRepository, RequestRepository, HelpRepository, AdminRepository
├── ui
│   ├── auth/                   AuthActivity (launcher) + Login / Register / Forgot password
│   ├── main/                   MainActivity (onglets par rôle) + ViewModels des onglets
│   ├── request/                RequestDetailActivity, RequestFormActivity + ViewModels
│   ├── conversation/           ConversationActivity (chat)
│   ├── components/             Composants réutilisables (cartes, badges, états)
│   └── theme/                  Couleurs et typographie
└── util/                       ApiResult/UiState, notifications, localisation, formatage
```

Chaque écran a un **ViewModel** qui expose un `StateFlow<UiState>` :
`Loading` → `Empty` / `Success(data)` / `Error(message)` (+ bouton « Try again »).

## Correspondance avec la grille d’évaluation

| Critère | Où dans le code |
|---|---|
| **A. Interfaces Compose** (3 pts) | Tout l’UI est en Jetpack Compose + Material 3, thème commun (`ui/theme`), composants réutilisables (`ui/components`) |
| **B. Navigation & paramètres** (2 pts) | 5 activités. **Intents explicites avec extras** : `AuthActivity → MainActivity` (nom, rôle), `→ RequestDetailActivity` (id de la demande), `→ RequestFormActivity` (id en mode édition, **résultat** renvoyé avec `RESULT_OK`), `→ ConversationActivity` (id d’intervention, titre). **Intents implicites** : partager une demande (`ACTION_SEND`), ouvrir le lieu dans Maps (`ACTION_VIEW geo:`), contacter le support (`ACTION_SENDTO mailto:`) |
| **C. Menus** (1 pt) | Menu « ⋮ » de la barre du haut (`DropdownMenu` : Refresh, Profile, Dark theme, Server address, Contact support, About, Log out), menu « ⋮ » du détail (Refresh, Report abuse), barre de navigation du bas selon le rôle |
| **D. Listes** (3 pts) | `LazyColumn` (demandes, missions, offres, notifications, messages, admin), `LazyRow` (filtres par catégorie, statistiques). Cartes personnalisées (`RequestCard`, badges de statut). Interactions : ouvrir, accepter une offre, modifier, annuler/supprimer, marquer comme lu, approuver/rejeter, suspendre… |
| **E. Retrofit** (4 pts) | `ResQLinkApi` : **GET** (listes, détail, filtres), **POST** (inscription, demande, offre, confirmation, message, signalement), **PUT** (modifier demande, profil), **PATCH** (annuler, accepter, statuts, admin), **DELETE** (supprimer une demande). Erreurs : `apiCall()` lit le `message` JSON du serveur (400/401/403/404/409/500) et les erreurs réseau |
| **F. DataStore** (1 pt) | `SessionStore` : token JWT + expiration, profil, adresse du serveur, thème sombre, dernier email, dernière catégorie choisie, notifications déjà vues. Tout est conservé après fermeture de l’app |
| **G. Qualité / MVVM** (3 pts) | Packages séparés, Repository + ViewModel + StateFlow, états chargement / vide / erreur, pull-to-refresh, GitHub |
| **H. Sécurité** (1 pt) | Login JWT (`Authorization: Bearer` ajouté par intercepteur), session gardée dans DataStore, retour au login sur 401, déconnexion. Gestion du refresh token prête côté app (`ApiClient.kt`), utilisée si le backend en fournit un |

### Bonus
- **Notifications locales** : toutes les 20 s, l’app lit `/api/notifications` et affiche une notification Android pour chaque nouvel événement (clic → ouvre la demande).
- **Fonctionnalité native (localisation)** : bouton « Use my current location » dans le formulaire (LocationManager + Geocoder → adresse).
- **Partage vers une autre app** (WhatsApp, SMS, Messenger…) avec `ACTION_SEND`.

## Services REST consommés

| Service | Endpoints utilisés |
|---|---|
| auth-service | `POST /api/auth/login`, `/register`, `/forgot-password`, `/reset-password` · `GET/PUT /api/users/me` · `POST /api/reports`, `GET /api/reports/my` · `GET /api/admin/users`, `PATCH /api/admin/users/{id}/status` · `GET /api/admin/associations`, `PATCH …/{id}/verify` · `GET /api/admin/reports`, `PATCH …/{id}/resolve` |
| request-service | `GET /api/requests`, `/filter`, `/{id}`, `/association/{id}` · `POST /api/requests` · `PUT /api/requests/{id}` · `PATCH /api/requests/{id}/cancel` · `DELETE /api/requests/{id}` |
| offer-service | `POST /api/offers` · `GET /api/offers/request/{id}` · `PATCH /api/offers/{id}/accept`, `/withdraw` · `GET /api/interventions/request/{id}`, `/volunteer`, `/rating-summary`, `/association/{id}/statistics` · `PATCH /api/interventions/{id}/status` · `POST /api/interventions/{id}/confirmation` · `GET /api/notifications`, `PATCH …/{id}/read`, `/read-all` · `GET/POST /api/messages/intervention/{id}` |

## Web et mobile ensemble (même base)

Le site Angular (`proxy.conf.json` → ports 8080/8081/8082) et l’app mobile (passerelle :4300 → mêmes ports) parlent aux **mêmes 3 services**, donc à la **même base `resqlink_requests`** :
une demande créée sur le web apparaît dans l’onglet *Explore* du mobile (rafraîchi automatiquement toutes les 15 s), et inversement.

Données existantes du web : les lignes des exports `resqlink_requests (1).sql` et `sprint-2-interventions.sql` ont été importées avec `INSERT IGNORE` (sans les `DROP TABLE` de l’export, qui effaceraient les tables actuelles).

## Backend utilisé

L’app mobile utilise **le backend du projet d’intégration tel quel** (même code, même base `resqlink_requests` que l’application web). Aucun fichier du backend ni du site web n’est modifié.

Adaptations faites côté mobile uniquement :
- **Mes demandes** : le backend cache `beneficiaryKey` dans le JSON et n’a pas d’endpoint « mes demandes ». Comme le site web (qui garde les ids dans le localStorage), l’app garde les ids des demandes créées dans DataStore, et ajoute les ids trouvés dans les notifications du bénéficiaire.
- **Mission du bénévole** : `GET /api/interventions/volunteer` (missions de l’utilisateur connecté).
- **Chat** : mes messages = ceux envoyés avec mon rôle (`senderRole`).
- **Refresh token** : le code est prêt dans `ApiClient.kt` (Authenticator OkHttp), mais le backend actuel ne renvoie qu’un access token (24 h) : à l’expiration, retour à l’écran de connexion.

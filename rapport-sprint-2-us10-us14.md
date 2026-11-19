# Rapport – ResQLink Sprint 2 (US-10 à US-14)

**Date :** 15 novembre 2026  
**Périmètre :** audit US-10 et US-11, corrections associées, implémentation US-12, US-13 et US-14.  
**Collection Postman :** `postman/ResQLink-Sprint2-US10-14.postman_collection.json`

## 1. Résumé de l’audit

### US-10 – Suivre le statut d’une demande

La page bénéficiaire affichait déjà la progression de l’intervention, mais le statut de la demande restait `ASSIGNED` après le démarrage ou la fin de l’intervention. Le service d’intervention met maintenant à jour le statut de la demande lors des transitions :

`ASSIGNED → IN_PROGRESS → COMPLETED`

Le bénéficiaire peut consulter la progression de l’intervention depuis la page de sa demande. La demande elle-même reflète aussi les étapes `IN_PROGRESS` et `COMPLETED`.

### US-11 – Mettre à jour le statut d’une intervention

La mise à jour des statuts existait, mais l’API ne vérifiait pas que le nom envoyé correspondait au bénévole affecté. L’API vérifie maintenant le nom du bénévole et n’accepte que les transitions prévues :

`PENDING → IN_PROGRESS → COMPLETED`

La date de début ou de fin est enregistrée au changement correspondant. Le frontend envoie le nom mémorisé sur cet appareil et affiche les erreurs de mise à jour.

## 2. Description des fonctionnalités implémentées

### US-12 – Confirmer l’aide et évaluer le bénévole

- Après la fin d’une intervention, le bénéficiaire peut confirmer que l’aide a été reçue et choisir une note de 1 à 5.
- Un commentaire facultatif (maximum 1 000 caractères) peut accompagner la note.
- La confirmation, la note, le commentaire et l’heure de confirmation sont enregistrés avec l’intervention.
- Une intervention ne peut être confirmée et notée qu’une seule fois. Une seconde tentative reçoit `409 Conflict`.
- La note apparaît dans la page bénéficiaire et dans la page de gestion de l’association. Un résumé (moyenne et nombre de notes) apparaît aussi dans l’espace bénévole.

### US-13 – Gestion des demandes d’une association

- Une association configure son nom dans la page `/association/requests`. Un identifiant UUID local est conservé dans le navigateur.
- Le formulaire existant permet de créer et modifier les demandes ouvertes de cette association.
- La page liste les demandes correspondant à l’identifiant d’association et permet de supprimer les demandes encore ouvertes.
- La suppression est logique : la demande est masquée des listes et ne peut plus être chargée par son identifiant.
- Le service compare l’identifiant d’association reçu avec celui enregistré sur la demande. Les modifications et suppressions sont limitées aux demandes ouvertes.

### US-14 – Affecter un bénévole et créer une intervention

- La page d’association affiche les offres liées à ses demandes ouvertes.
- Le coordinateur peut accepter une offre en fournissant l’identifiant de son association.
- Le service vérifie que la demande appartient à cette association et qu’elle est encore ouverte, puis affecte le bénévole, ferme les autres offres en attente et crée une intervention liée à la demande, à l’offre et à l’association.
- La page d’association affiche le bénévole affecté, l’état de l’intervention, ses dates de début/fin et, le cas échéant, la note laissée par le bénéficiaire.
- Des verrous en base protègent les mises à jour de statut et les confirmations contre les doubles opérations concurrentes.

## 3. Préparation de la base et de Postman

1. Utiliser une base MySQL `resqlink_requests` avec les services du projet.
2. Exécuter **une seule fois** le script `sprint-2-us10-14-migration.sql` sur cette base avant le démarrage des services. Il étend l’énumération des statuts et ajoute les colonnes d’association, suppression logique et confirmation/notation sans supprimer les enregistrements existants.
3. Démarrer le service des demandes sur `http://localhost:8080`, le service des offres/interventions sur `http://localhost:8081`, puis le frontend Angular selon la configuration du projet.
4. Importer la collection Postman indiquée en haut du rapport.
5. Si nécessaire, modifier les variables de collection `requestBaseUrl`, `offerBaseUrl`, `associationId`, `wrongAssociationId` et `volunteerName`. `associationId` et `wrongAssociationId` doivent être deux UUID distincts; la collection contient des valeurs locales d’exemple.
6. Exécuter les requêtes **dans l’ordre** de la collection. Les scripts Postman enregistrent les identifiants retournés (`requestId`, `offerId`, `interventionId` et `associationRequestId`) pour les requêtes suivantes.

Les contrôles Postman vérifient les codes HTTP et les principaux champs JSON. Les erreurs attendues (403, 404, 409) font partie des scénarios de test, elles ne signifient pas que la requête du scénario a échoué.

## 4. Scénarios de test Postman

La collection importe des requêtes prêtes à exécuter. Les séquences ci-dessous expliquent ce qu’elles vérifient et donnent les résultats attendus.

### US-10 – Suivi de la demande

1. `POST /api/requests` crée une demande bénéficiaire sans champs d’association. Attendu : `201 Created`, `status: OPEN`.
2. `POST /api/offers?requestId={requestId}&volunteerName={volunteerName}` crée une offre. Attendu : `201 Created`, offre `PENDING`.
3. `PATCH /api/offers/{offerId}/accept` accepte l’offre. Attendu : `200 OK`, offre `ACCEPTED`, demande `ASSIGNED`.
4. `GET /api/interventions/request/{requestId}` récupère l’intervention liée. Attendu : une intervention `PENDING`.
5. Après le démarrage et la fin (tests US-11), `GET /api/requests/{requestId}` doit renvoyer respectivement `IN_PROGRESS`, puis `COMPLETED`.
6. `GET /api/interventions/request/{requestId}` doit également montrer le statut correspondant et les dates de début/fin.

### US-11 – Mise à jour par le bénévole affecté

En reprenant l’intervention créée par le scénario US-10 :

1. `PATCH /api/interventions/{interventionId}/status?status=IN_PROGRESS&volunteerName=WrongName` doit renvoyer `403 Forbidden`; l’intervention reste `PENDING`.
2. Envoyer la même route avec le nom réellement affecté. Attendu : `200 OK`, statut `IN_PROGRESS`, `startedAt` renseigné.
3. Envoyer de nouveau `status=IN_PROGRESS`. Attendu : `400 Bad Request`, car la transition n’est pas valide.
4. Envoyer `status=COMPLETED` avec le nom affecté. Attendu : `200 OK`, statut `COMPLETED`, `completedAt` renseigné. La demande doit elle aussi devenir `COMPLETED`.

### US-12 – Confirmation, note et résumé

1. Avec une intervention `COMPLETED`, envoyer :

   `POST /api/interventions/{interventionId}/confirmation`

   ```json
   {
     "rating": 5,
     "comment": "Aide reçue, merci."
   }
   ```

   Attendu : `200 OK`, `beneficiaryConfirmed: true`, `rating: 5`, commentaire sauvegardé et `confirmedAt` renseigné.
2. Répéter la même requête. Attendu : `409 Conflict`; la note existante n’est pas remplacée.
3. Tester `rating: 6` ou `rating: 0`. Attendu : `400 Bad Request`.
4. `GET /api/interventions/rating-summary?volunteerName={volunteerName}` doit renvoyer la moyenne et le nombre des notes confirmées, par exemple `{"average":5.0,"count":1}`.
5. Vérifier également l’affichage de la confirmation et de la note dans l’interface bénéficiaire; le résumé est visible dans l’espace bénévole.

### US-13 – Créer, consulter, modifier et supprimer une demande d’association

1. Créer une demande avec `POST /api/requests`, en ajoutant à un corps valide :

   ```json
   {
     "associationId": "{{associationId}}",
     "associationName": "Association Test"
   }
   ```

   Attendu : `201 Created`, les deux champs sont enregistrés avec la demande.
2. `GET /api/requests/association/{associationId}` doit inclure la demande créée.
3. `PUT /api/requests/{associationRequestId}` avec le même `associationId` et `associationName` doit modifier la demande ouverte. Attendu : `200 OK`.
4. Tenter `DELETE /api/requests/{associationRequestId}?associationId={wrongAssociationId}`. Attendu : `403 Forbidden`.
5. Supprimer avec le bon identifiant : `DELETE /api/requests/{associationRequestId}?associationId={associationId}`. Attendu : `204 No Content`.
6. Vérifier `GET /api/requests/{associationRequestId}` : attendu `404 Not Found`; la demande supprimée ne figure plus dans la liste de l’association.
7. Les demandes non ouvertes ne peuvent pas être modifiées ou supprimées par ce flux; le service répond `409 Conflict`.

### US-14 – Affecter un bénévole et suivre l’intervention

1. Créer une demande d’association avec `POST /api/requests`, puis une offre bénévole avec `POST /api/offers?requestId={associationRequestId}&volunteerName={volunteerName}`.
2. `GET /api/offers/request/{associationRequestId}` doit afficher l’offre en attente.
3. Tenter `PATCH /api/offers/{offerId}/accept?associationId={wrongAssociationId}`. Attendu : `403 Forbidden`; l’offre reste en attente.
4. Accepter avec le bon UUID : `PATCH /api/offers/{offerId}/accept?associationId={associationId}`. Attendu : `200 OK`, offre `ACCEPTED`, demande `ASSIGNED`.
5. `GET /api/interventions/request/{associationRequestId}` doit retourner l’intervention nouvellement créée, liée au bon `requestId`, `offerId`, `volunteerName` et `associationId`, initialement `PENDING`.
6. Répéter l’acceptation. Attendu : `409 Conflict`; aucun second bénévole ou doublon d’intervention ne doit être créé.
7. Vérifier `/association/requests` dans l’interface : l’intervention et son statut doivent y apparaître. Les changements effectués par le bénévole doivent ensuite être visibles sur cette page.

## 5. Principaux endpoints concernés

| Usage | Endpoint |
|---|---|
| Créer une demande | `POST /api/requests` |
| Lire une demande | `GET /api/requests/{id}` |
| Demandes ouvertes | `GET /api/requests/available` |
| Lister les demandes d’une association | `GET /api/requests/association/{associationId}` |
| Modifier une demande | `PUT /api/requests/{id}` |
| Supprimer logiquement une demande d’association | `DELETE /api/requests/{id}?associationId={uuid}` |
| Créer une offre bénévole | `POST /api/offers?requestId={uuid}&volunteerName={name}` |
| Lister les offres d’une demande | `GET /api/offers/request/{requestId}` |
| Accepter une offre (association facultative pour le flux bénéficiaire) | `PATCH /api/offers/{offerId}/accept?associationId={uuid}` |
| Lister les interventions d’une demande | `GET /api/interventions/request/{requestId}` |
| Mettre à jour le statut d’intervention | `PATCH /api/interventions/{interventionId}/status?status={IN_PROGRESS\|COMPLETED}&volunteerName={name}` |
| Confirmer l’aide et noter | `POST /api/interventions/{interventionId}/confirmation` |
| Résumé des notes d’un bénévole | `GET /api/interventions/rating-summary?volunteerName={name}` |

## 6. Fichiers concernés

- **Service des demandes :** contrôleur, DTO de création, entité, enum, repository et service sous `ResQLink/src/main/java/com/iset/request/`.
- **Service des offres/interventions :** contrôleurs, entité, repository, services et DTO de confirmation, résumé des notes et réponse d’affectation sous `offer-service/src/main/java/com/iset/offer/`; configuration de l’URL du service des demandes dans `offer-service/src/main/resources/application.properties`.
- **Frontend :** navigation/routes, modèles et API clients; formulaire et suivi bénéficiaire; espace « Mes offres » et nouvelles pages d’association sous `resqlink-frontend/src/app/`.
- **Base de données :** `sprint-2-us10-14-migration.sql`.
- **Tests Postman :** `postman/ResQLink-Sprint2-US10-14.postman_collection.json`.

## 7. Limites et validation

- Le build Angular a réussi et `git diff --check` n’a relevé aucune erreur d’espacement.
- Les scénarios Postman ci-dessus sont fournis pour exécution; ils n’ont pas été exécutés contre des services et une base MySQL actifs dans cet environnement. Le backend n’a pas pu être compilé ici : Maven n’est pas installé et Java 17 est disponible alors que les projets demandent Java 21.
- Conformément à la restriction du projet, aucune authentification n’a été ajoutée. Les UUID d’association et les noms de bénévoles proviennent du navigateur et ne constituent pas une identité sécurisée; un client peut les modifier.

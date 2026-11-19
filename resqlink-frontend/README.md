# ResQLink – Frontend (Angular 18)

## Docker

Depuis la racine du projet, lancer l’ensemble avec :

```bash
docker compose up --build
```

L’application sera disponible sur http://localhost:4200.

## Run
1. Start `ResQLink` (request-service) on **8080** and `offer-service` on **8081**.
2. In this folder:
   ```bash
   npm install
   npm start        # = ng serve, uses proxy.conf.json
   ```
3. Open http://localhost:4200

`proxy.conf.json` forwards `/api/requests` to :8080 and `/api/offers` to :8081,
so no CORS change is needed in the backends.

## Backend contract used
- Requests: POST/PUT `/api/requests`, PATCH `/api/requests/{id}/cancel`, GET `/api/requests`,
  `/api/requests/{id}`, `/api/requests/available`, `/api/requests/filter`
- Offers: POST `/api/offers?requestId=&volunteerName=`, GET `/api/offers/request/{id}`,
  PATCH `/api/offers/{id}/accept`

## Notes
- The backend has no accounts (Sprint 3), so the browser remembers "my requests" and
  "my offers" in localStorage (`SessionService`).
- Routes: `/` · `/beneficiary/{requests,new,requests/:id,requests/:id/edit}` ·
  `/volunteer/{requests,requests/:id,offers}`

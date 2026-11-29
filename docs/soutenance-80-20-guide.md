# ResQLink — 80/20 Soutenance Defense & Code Q&A Guide

> [!NOTE]
> **Grounding Transparency:** No teacher audio or video recordings were present in the workspace (`ai videos` contains only `.keep`). Every file path, class name, method name, endpoint, database entity, JWT claim, port, and UI behavior in this guide is verified directly against the **ResQLink** repository codebase (`C:\Users\Adem\Desktop\ResQLink`).

---

## 1. 2-Minute Pitch & Big-Picture Architecture

### Spoken 2-Minute Defense Pitch (Memorize the Flow)

> *"ResQLink is a community mutual-aid and emergency-relief coordination platform connecting **Beneficiaries** who need practical help (groceries, clothing, tutoring, general aid), **Volunteers** who step forward with offers, **Association Coordinators** who manage verified organizational requests and KPIs, and **Platform Admins** who verify associations and moderate abuse.*
>
> *We built it as a **decoupled microservices architecture** with 3 Spring Boot backend services (`auth-service` on `:8082`, `ResQLink` request-service on `:8080`, `offer-service` on `:8081`), an **Angular 18 standalone-component SPA** on `:4200` using Signals and GSAP scrollytelling, and **MySQL 9.1** (`3307:3306` in Docker), unified behind an **Nginx reverse proxy** (or `proxy.conf.json` in local dev) so the browser interacts with a single `/api/**` origin.*
>
> *Authentication is completely **stateless via HS256 JWTs** issued by `auth-service` and verified independently by every service using a shared secret, while trusted service-to-service mutations use a constant-time verified `X-Internal-Service-Key` header alongside pessimistic DB row locking (`PESSIMISTIC_WRITE`) to keep request assignment and intervention transitions race-free."*

### System Topology (Ports, Proxy & Services)

```mermaid
flowchart LR
    Browser["Angular 18 SPA<br/>localhost:4200"] --> Proxy["Nginx (docker/nginx.conf)<br/>or ng serve proxy.conf.json"]

    Proxy -->|"/api/auth/**, /api/users/**<br/>/api/admin/**, /api/reports/**"| Auth["auth-service (:8082)<br/>Users, Associations, JWT, Moderation"]
    Proxy -->|"/api/requests/**"| Req["ResQLink request-service (:8080)<br/>AssistanceRequest Lifecycle"]
    Proxy -->|"/api/offers/**, /api/interventions/**<br/>/api/notifications/**, /api/messages/**"| Offer["offer-service (:8081)<br/>Offers, Interventions, Chat, Stats"]

    Offer -->|"RestTemplate + X-Internal-Service-Key<br/>GET assignment, PATCH assign/status, GET assoc"| Req
    Auth -->|"RestTemplate + Bearer Admin JWT + X-Internal-Service-Key<br/>PATCH /moderate-remove"| Req

    Auth --> MySQL[("MySQL 9.1<br/>Host :3307 -> Container :3306<br/>Schema: resqlink_requests")]
    Req --> MySQL
    Offer --> MySQL
```

```text
Browser (:4200)
   └── Nginx (:80 -> host :4200) / proxy.conf.json
          ├── /api/auth, /api/users, /api/admin, /api/reports  ──▶ auth-service    (:8082)
          ├── /api/requests                                    ──▶ request-service (:8080)
          └── /api/offers, /api/interventions,
              /api/notifications, /api/messages                ──▶ offer-service   (:8081)
                                                                       │
                 All 3 services ──▶ MySQL 9.1 (:3307 -> :3306, db: resqlink_requests)
                 Logical entity ownership per service (UUID references, zero cross-service JPA FKs)
```

---

## 2. The 20% Core Code Map (Jump to Any File in 3 Seconds)

If a jury member says *"Show me the code for X"*, use this map:

### Infrastructure & Docs
| Responsibility | Exact File Path | Key Highlights |
|---|---|---|
| Docker orchestration & env vars | `docker-compose.yml` | 5 containers (`mysql`, `request-service`, `offer-service`, `auth-service`, `frontend`), ports `3307`, `8080`, `8081`, `8082`, `4200`, shared `JWT_SECRET` & `INTERNAL_SERVICE_KEY` |
| Production API gateway routing | `docker/nginx.conf` | Routes `/api/auth`, `/api/users`, `/api/admin`, `/api/reports` → `auth-service:8082`; `/api/requests` → `request-service:8080`; `/api/offers`, `/api/interventions`, `/api/notifications`, `/api/messages` → `offer-service:8081`; SPA fallback `try_files $uri $uri/ /index.html` |
| Local dev proxy routing | `resqlink-frontend/proxy.conf.json` | Mirrors Nginx rules against `http://127.0.0.1:8080..8082` |
| Sprint 3 UML & RBAC spec | `docs/sprint-3/sprint-3-architecture-and-uml.md` | Class diagram, sequence diagrams, JWT claims contract, RBAC matrix, business rules `BR-S3-01..12` |

### `auth-service` (`:8082`)
| Responsibility | Exact File Path | Key Classes / Methods |
|---|---|---|
| Security filter chain & BCrypt | `auth-service/src/main/java/com/iset/auth/security/SecurityConfig.java` | `passwordEncoder()` (`BCryptPasswordEncoder`), stateless `SessionCreationPolicy.STATELESS`, `/api/admin/**` → `hasRole("ADMIN")`, custom 401/403 JSON handlers |
| HS256 JWT signing & verification | `auth-service/src/main/java/com/iset/auth/security/JwtService.java` | `generateToken(User)`, `parseToken(String)` using `HmacSHA256` (`javax.crypto.Mac`) + `MessageDigest.isEqual` constant-time check |
| Auth request filter | `auth-service/src/main/java/com/iset/auth/security/JwtAuthFilter.java` | `doFilterInternal(...)` — validates Bearer JWT, checks `"ACTIVE".equals(user.status())`, grants `ROLE_<role>` |
| Auth endpoints | `auth-service/src/main/java/com/iset/auth/controller/AuthController.java` | `register`, `login`, `refresh`, `logout`, `forgotPassword`, `resetPassword` |
| Auth business logic | `auth-service/src/main/java/com/iset/auth/service/AuthService.java` | Blocks `ADMIN` self-registration (`403`), hashes password, creates `PENDING` `Association` for coordinators, gates `SUSPENDED`/`DELETED` login (`403`), manages `RefreshToken` rotation & single-use `PasswordResetToken` |
| Admin governance & cross-service moderation | `auth-service/src/main/java/com/iset/auth/controller/AdminController.java` & `.../service/AdminService.java` | `verifyAssociation`, `updateUserRole`, `updateUserStatus`, `softDeleteUser`, `resolveReport` → `moderateRemoveRequest(...)` calls `PATCH /api/requests/{id}/moderate-remove` via `RestTemplate` |
| User & Report entities | `auth-service/src/main/java/com/iset/auth/entity/User.java`, `ModerationReport.java` | `@JsonIgnore` on `passwordHash`, `@PrePersist` email normalization, report audit fields |
| Demo data seeding | `auth-service/src/main/java/com/iset/auth/config/DataSeeder.java` | Seeds 5 demo users + 2 associations (`APPROVED` & `PENDING`) on startup via `CommandLineRunner` |

### `ResQLink` / `request-service` (`:8080`)
| Responsibility | Exact File Path | Key Classes / Methods |
|---|---|---|
| Security & internal service auth | `ResQLink/src/main/java/com/iset/request/security/SecurityConfig.java` & `JwtAuthFilter.java` | `JwtAuthFilter` parses `Bearer` JWT **and** `X-Internal-Service-Key` (`MessageDigest.isEqual` → `ROLE_INTERNAL_SERVICE`). Secures `/assignment/**`, `/*/assign`, `/*/status` to `INTERNAL_SERVICE` or `ADMIN`, and `/*/moderate-remove` to `ADMIN` |
| Request REST API | `ResQLink/src/main/java/com/iset/request/controller/AssistanceRequestController.java` | `/api/requests` (`POST`, `GET`, `PUT`, `DELETE`, `/mine`, `/available`, `/filter`, `/association/{id}`, `/assignment/{id}`, `/{id}/cancel`, `/{id}/assign`, `/{id}/status`, `/{id}/moderate-remove`) |
| Request lifecycle & ownership | `ResQLink/src/main/java/com/iset/request/service/AssistanceRequestService.java` | `bindCallerIdentityForCreate` (checks `caller.associationVerified()`), `requireCallerOwnsRequest`, `assignRequest`, `updateProgressStatus`, `moderateRemoveRequest` |
| Entity & pessimistic lock repo | `ResQLink/src/main/java/com/iset/request/entity/AssistanceRequest.java` & `.../repository/AssistanceRequestRepository.java` | `@JsonIgnore` on `beneficiaryKey`, `deleted` soft-delete flag, `findByIdForUpdate` with `@Lock(LockModeType.PESSIMISTIC_WRITE)` |

### `offer-service` (`:8081`)
| Responsibility | Exact File Path | Key Classes / Methods |
|---|---|---|
| RestTemplate internal key injection | `offer-service/src/main/java/com/iset/offer/RestTemplateConfig.java` | Interceptor adds `X-Internal-Service-Key` automatically to all outgoing `RestTemplate` calls |
| Security config | `offer-service/src/main/java/com/iset/offer/security/SecurityConfig.java` & `JwtAuthFilter.java` | Role-gates `POST /api/offers` (`VOLUNTEER`), `PATCH /accept` (`BENEFICIARY`/`COORDINATOR`), `PATCH /status` (`VOLUNTEER`), `POST /confirmation` (`BENEFICIARY`), `GET /statistics` (`COORDINATOR`) |
| Offer creation & atomic acceptance | `offer-service/src/main/java/com/iset/offer/controller/VolunteerOfferController.java` & `.../service/VolunteerOfferService.java` | `createOffer`, `acceptOffer` (updates request-service `/assign`, accepts chosen offer, rejects competing `PENDING` offers, creates `Intervention`, emits notifications), `withdrawOffer` |
| Intervention lifecycle & ratings | `offer-service/src/main/java/com/iset/offer/controller/InterventionController.java` & `.../service/InterventionService.java` | `updateStatus` (`PENDING -> IN_PROGRESS -> COMPLETED`, synced to `request-service`), `confirmHelp` (rating `1..5`, single-confirmation guard), `getRatingSummary` |
| Chat, Notifications & Assoc KPIs | `ConversationController.java` / `ConversationService.java`, `UserNotificationController.java`, `AssociationStatisticsController.java` / `AssociationStatisticsService.java` | Participant verification on chat, owner-scoped notifications, cross-service association request count + local intervention KPIs |

### `resqlink-frontend` (`:4200`, Angular 18)
| Responsibility | Exact File Path | Key Symbols |
|---|---|---|
| App config & functional router | `resqlink-frontend/src/app/app.config.ts` & `app.routes.ts` | `provideRouter(..., withComponentInputBinding(), withViewTransitions(...))`, `provideHttpClient(withInterceptors([authInterceptor]))`, lazy `loadComponent` routes |
| Route guards & HTTP interceptor | `resqlink-frontend/src/app/core/auth.guards.ts` & `auth.interceptor.ts` | `authGuard`, `roleGuard(...allowedRoles)` (`CanActivateFn`), `authInterceptor` (`HttpInterceptorFn` attaches `Authorization: Bearer` to `/api/**`, redirects to `/login` on `401`) |
| Auth & session state (Signals) | `resqlink-frontend/src/app/core/auth.service.ts` & `session.service.ts` | Signals `_token`, `_user`, `computed()` `isAuthenticated`, `role`, `isAssociationVerified`; `SessionService.syncFromAuth(user)` bridges Sprint 1/2 participant keys |
| GSAP motion engine | `resqlink-frontend/src/app/core/motion.service.ts` | `MotionService.createSession(scope, setup)` — `gsap.registerPlugin(ScrollTrigger, MotionPathPlugin)`, `gsap.matchMedia()`, `gsap.context(..., scope)`, optional `Lenis`, clean `destroy()` |
| Core pages | `home.component.ts`, `my-requests.component.ts`, `my-offers.component.ts`, `request-detail.component.ts`, `conversation.component.ts`, `admin-dashboard.component.ts` | Scrollytelling hero & SVG trail (`home`), `/api/requests/mine` sync (`my-requests`), `forkJoin` offer reconstruction (`my-offers`), 4s chat polling (`conversation`), 3-tab governance (`admin-dashboard`) |
| Notification polling | `resqlink-frontend/src/app/core/notification.service.ts` | `NotificationService.start()` triggered in `AppComponent` constructor (`timer(0, 30_000)` + `NavigationEnd`) |

---

## 3. End-to-End Flow Traces (Under the Hood)

### Trace 1: Login + JWT Propagation Across All 3 Microservices

1. **User submits login** on `/login` → `AuthService.login(payload)` sends `POST /api/auth/login` (`auth-service/src/main/java/com/iset/auth/controller/AuthController.java`).
2. **`AuthService.login(...)`** (`AuthService.java:119-140`):
   - Normalizes email (`trim().toLowerCase(Locale.ROOT)`), loads `User` from MySQL `users` table (`LEFT` / `EAGER` `Association`).
   - Verifies password via `passwordEncoder.matches(raw, user.getPasswordHash())` (`BCryptPasswordEncoder`) → `401 Unauthorized` on mismatch.
   - Checks `AccountStatus` → returns `403 Forbidden` if `SUSPENDED` or `DELETED`.
3. **Token generation** (`JwtService.generateToken(user)` in `auth-service/.../JwtService.java:61-93`):
   - Builds header `{"alg":"HS256","typ":"JWT"}` and claims:
     `sub` (`user.id`), `email`, `fullName`, `role`, `status`, `associationId`, `associationName`, `associationVerified` (`association != null && verificationStatus == APPROVED`), `iat`, `exp` (`+86400s`).
   - Signs `base64url(header) + "." + base64url(payload)` with `HmacSHA256` using `resqlink.jwt.secret`.
   - `AuthService.buildAuthResponse` also persists a 7-day `RefreshToken` (`604800L` seconds) and returns `AuthResponse`.
4. **Frontend storage & propagation**:
   - `AuthService.setSession(res)` (`auth.service.ts:109-115`) updates Signals `_token` & `_user`, persists `resqlink.jwt` and `resqlink.user` to `localStorage`, and calls `SessionService.syncFromAuth(res.user)` so `beneficiaryKey`, `volunteerKey`, `volunteerName`, `associationId`, `associationName` match the authenticated user's UUID and profile.
   - On every `/api/**` request, `authInterceptor` (`auth.interceptor.ts:10-39`) clones the request with `Authorization: Bearer <token>`. On HTTP `401` (excluding `/login` & `/register`), it clears the session (`auth.logout(false)`) and redirects to `/login`.
5. **Stateless verification on `:8080` and `:8081`**:
   - Each service has its own `JwtService` + `JwtAuthFilter` configured with the exact same `JWT_SECRET`.
   - `JwtAuthFilter.doFilterInternal` parses and verifies the HS256 signature (`MessageDigest.isEqual`), checks `exp` (`now >= expNumber` throws), checks `"ACTIVE".equals(parsed.status())`, and populates `SecurityContextHolder` with `AuthenticatedUser` principal + `SimpleGrantedAuthority("ROLE_" + role)`. Zero runtime calls to `auth-service`!
   - When `offer-service` or `auth-service` calls `request-service` internally, `RestTemplateConfig` (`offer-service`) or `AdminService.moderateRemoveRequest` (`auth-service`) attaches `X-Internal-Service-Key`, which `ResQLink`'s `JwtAuthFilter` verifies in constant time (`MessageDigest.isEqual`) to grant `ROLE_INTERNAL_SERVICE`.

---

### Trace 2: Beneficiary / Coordinator Accepts an Offer → Atomic State Changes

1. **Trigger:** Owner Beneficiary or Verified Coordinator clicks Accept → `PATCH /api/offers/{offerId}/accept` handled by `VolunteerOfferController.acceptOffer(...)` (`offer-service`).
2. **Pre-checks in `VolunteerOfferService.acceptOffer(...)`** (`VolunteerOfferService.java:81-142`):
   - Loads `VolunteerOffer` (`404` if missing) and verifies `status == OfferStatus.PENDING` (`409 Conflict` otherwise).
   - Calls `loadRequest(requestId)` → `GET http://request-service:8080/api/requests/assignment/{requestId}` via `RestTemplate` (auto-injecting `X-Internal-Service-Key`).
   - Calls `verifyAcceptPermission(request, associationId, caller)`:
     - `BENEFICIARY`: `caller.userId().equals(request.getBeneficiaryKey())` (`403` otherwise).
     - `COORDINATOR`: `caller.associationVerified()` must be `true` AND `caller.associationId().equals(request.getAssociationId())` (`403` otherwise).
     - `ADMIN`: allowed.
3. **Remote state lock & transition on `request-service`**:
   - Calls `PATCH http://request-service:8080/api/requests/{requestId}/assign` (permitted because `X-Internal-Service-Key` grants `ROLE_INTERNAL_SERVICE`).
   - `AssistanceRequestService.assignRequest(id)` (`AssistanceRequestService.java:185-190`) loads the row using `requestRepository.findByIdForUpdate(id)` (`@Lock(LockModeType.PESSIMISTIC_WRITE)` — SQL `SELECT ... FOR UPDATE`), verifies `!deleted` and `status == RequestStatus.OPEN` (`409` if already assigned/cancelled), and sets `status = RequestStatus.ASSIGNED`.
4. **Local `@Transactional` updates in `offer-service`**:
   - Iterates all offers for `requestId` (`offerRepository.findByRequestId(requestId)`):
     - Selected offer → `OfferStatus.ACCEPTED` + `notificationService.notify(..., "OFFER_ACCEPTED", ...)`.
     - Every other `PENDING` offer → `OfferStatus.REJECTED` + `notificationService.notify(..., "OFFER_NOT_SELECTED", ...)`.
     - Already `WITHDRAWN` offers remain `WITHDRAWN`.
   - Calls `interventionService.createIntervention(selectedOffer, request.getAssociationId(), request.getBeneficiaryKey())`:
     - Idempotent via `interventionRepository.findByOfferId(offer.getId())` (prevents duplicate interventions for the same offer).
     - Creates `Intervention` with `status = InterventionStatus.PENDING`, `requestId`, `offerId`, `associationId`, `beneficiaryKey`, `volunteerKey`, `volunteerName`.
   - Saves all modified offers via `offerRepository.saveAll(offers)`.

---

### Trace 3: Scrollytelling UI + GSAP Lifecycle (`HomeComponent` & `MotionService`)

1. **Initialization:** `HomeComponent.ngAfterViewInit()` (`home.component.ts:76-209`) passes `this.host.nativeElement` (component DOM scope) to `MotionService.createSession(root, setup, { smoothScroll: false })`.
2. **Plugin Registration & SSR Safety** (`motion.service.ts:17-52`):
   - `isPlatformBrowser(this.platformId)` guards against non-browser execution.
   - `ensureRegistered()` registers `ScrollTrigger` and `MotionPathPlugin` once.
   - Optional `Lenis` smooth-scrolling only starts if `options.smoothScroll && !this.prefersReducedMotion()` and syncs via `lenis.on('scroll', ScrollTrigger.update)` + `gsap.ticker.add(rafTick)`.
3. **Accessibility (`prefers-reduced-motion`) & Scoping** (`motion.service.ts:73-76`, `home.component.ts:82`):
   - Wraps animations in `gsap.matchMedia()` (`mm.add('(prefers-reduced-motion: no-preference)', ...)`), so users requesting reduced motion get static, fully visible content with zero jarring animations.
   - Wraps all tweens inside `gsap.context(() => { ... }, scope)`, scoping CSS selector queries (`.js-hero-stagger`, `.js-step-item`, `.js-cta-curtain`) strictly to the component's host element.
4. **Scrollytelling Choreography** (`home.component.ts:84-205`):
   - Hero stagger entrance + floating loops (`repeat: -1, yoyo: true`).
   - Scroll-scrubbed stats sheet (`scrub: 0.6`) and curtain-reveal CTA (`clipPath: 'inset(...)'` scrubbed on scroll).
   - Stepped story SVG trail (`window.innerWidth > 960`): computes `trailMask.getTotalLength()`, scrubs `strokeDashoffset: 0` in lockstep with `MotionPathPlugin` moving `.js-trail-plane` along `.js-trail-path` (`autoRotate: true`).
   - Refreshes `ScrollTrigger` after `document.fonts.ready`, image `load` events, and a `250ms` settle timer.
5. **Cleanup on Route Navigation** (`home.component.ts:211-214`, `motion.service.ts:86-97`):
   - `ngOnDestroy()` calls `this.session?.destroy()`, which executes `mm.revert()`, `ctx.revert()` (kills all tweens, timelines, inline styles, and `ScrollTrigger` instances created in scope), `gsap.ticker.remove(rafTick)`, and `lenis?.destroy()`. Zero memory leaks across Angular route transitions.

---

## 4. Top 25 Teacher / Jury Code Questions & Code-Backed Answers

### Theme A: Microservices & Inter-Service Communication

**Q1. How do the microservices communicate with each other? Do you use message brokers or synchronous HTTP?**
> **Answer:** They communicate synchronously over REST using Spring's `RestTemplate` (configured with `JdkClientHttpRequestFactory`). Specifically:
> - `offer-service` (`VolunteerOfferService`, `InterventionService`, `AssociationStatisticsService`) calls `request-service` (`/api/requests/assignment/{id}`, `/{id}/assign`, `/{id}/status`, `/association/{associationId}`).
> - `auth-service` (`AdminService.moderateRemoveRequest`) calls `request-service` (`PATCH /api/requests/{id}/moderate-remove`).
> Service URLs are injected via `@Value("${resqlink.request-service.url:...}")` (`http://request-service:8080` inside Docker, `http://localhost:8080` locally).

**Q2. Why did you introduce `X-Internal-Service-Key` alongside JWT?**
> **Answer:** Some inter-service calls happen on behalf of a user role that wouldn't normally own the target endpoint—or need service-level trust. For example, when a `VOLUNTEER` updates an `Intervention` status in `offer-service`, `InterventionService.updateRequestStatus` calls `PATCH /api/requests/{id}/status` on `request-service`, which restricts that endpoint to `hasAnyRole("INTERNAL_SERVICE", "ADMIN")`. `offer-service`'s `RestTemplateConfig` (`offer-service/.../RestTemplateConfig.java`) intercepts every outgoing call and attaches `X-Internal-Service-Key`. `ResQLink`'s `JwtAuthFilter` checks that header in constant time (`MessageDigest.isEqual`) and grants `ROLE_INTERNAL_SERVICE`.

**Q3. In `docker-compose.yml`, all 3 services connect to one MySQL database (`resqlink_requests`). Doesn't that violate the microservices database-per-service pattern?**
> **Answer:** In Docker/dev, they share one MySQL 9.1 server (`resqlink_requests`) for lightweight academic deployment, **but the data model is strictly partitioned by service ownership**:
> - `auth-service` owns `users`, `associations`, `password_reset_tokens`, `refresh_tokens`, `moderation_reports`.
> - `ResQLink` owns `assistance_requests`.
> - `offer-service` owns `volunteer_offers`, `interventions`, `user_notifications`, `conversation_messages`.
> There are **zero cross-service JPA joins or foreign keys**—only plain UUID columns (`requestId`, `associationId`, `beneficiaryKey`, `volunteerKey`). Every cross-service read/write goes over HTTP REST, so splitting into 3 separate MySQL schemas/containers only requires changing `SPRING_DATASOURCE_URL` per service.

**Q4. What happens if `request-service` is down when `offer-service` accepts an offer or `auth-service` removes a flagged request?**
> **Answer:**
> - In `AdminService.moderateRemoveRequest` (`auth-service`), `HttpClientErrorException.NotFound` is mapped to `404 Not Found`, and any `RestClientException` is caught and returned as `502 Bad Gateway` (`"Failed to remove target request via request-service"`). Because `resolveReport` is `@Transactional`, the report in `auth-service` is rolled back and stays `OPEN` instead of falsely marking `ACTION_TAKEN`.
> - Similarly, in `AssociationStatisticsService.getStatistics`, a `RestClientException` maps to `502 Bad Gateway`.
> - In `VolunteerOfferService.acceptOffer`, `restTemplate.patchForObject(.../assign)` runs **before** saving the `ACCEPTED`/`REJECTED` offers and `Intervention`, so if `request-service` fails or returns `409`, `offer-service` rolls back its local DB transaction cleanly.

**Q5. Why use Nginx in Docker and `proxy.conf.json` in development instead of calling `:8080`, `:8081`, `:8082` directly from Angular?**
> **Answer:** Routing all API prefixes (`/api/auth`, `/api/requests`, `/api/offers`, etc.) through one reverse proxy (`docker/nginx.conf` in Docker, `proxy.conf.json` in `ng serve`) eliminates CORS complexity in production, decouples the frontend from backend container hostnames/ports, and lets Angular services use clean relative URLs like `/api/requests/mine` and `authInterceptor` check `req.url.startsWith('/api/')`.

---

### Theme B: Security, JWT, RBAC & Moderation

**Q6. Why does every microservice have its own `JwtService` and `JwtAuthFilter` instead of calling `auth-service` on every request?**
> **Answer:** That's **stateless JWT verification**. `auth-service` signs tokens with HS256 (`HmacSHA256`) using `JWT_SECRET`. `ResQLink` and `offer-service` share that symmetric secret via environment variables and validate signature, `alg == "HS256"`, `exp`, and `status == "ACTIVE"` locally in memory (`JwtService.parseToken`), avoiding a network round-trip bottleneck and single point of failure on every API call.

**Q7. How did you implement JWT signing and verification, and how do you prevent timing attacks?**
> **Answer:** In `JwtService` (`auth-service/.../JwtService.java`), we implemented HS256 directly using `javax.crypto.Mac` (`HmacSHA256`) and `Base64.getUrlEncoder().withoutPadding()`. Crucially, signature comparison uses `MessageDigest.isEqual(expectedSignature, actualSignature)` instead of `Arrays.equals` or `String.equals`, which performs a constant-time comparison to prevent timing side-channel attacks. Same for `X-Internal-Service-Key` in `ResQLink`'s `JwtAuthFilter`.

**Q8. Why aren't Angular `authGuard` and `roleGuard` enough for security?**
> **Answer:** Client-side route guards (`auth.guards.ts`) only improve UX by redirecting unauthenticated or unauthorized users before loading lazy components. Anyone can bypass the UI using `curl` or Postman. True security is enforced in each Spring Boot `SecurityConfig` (`hasRole("ADMIN")`, `hasAnyRole(...)`, `authenticated()`) **and** at the service layer via ownership checks (`caller.userId().equals(request.getBeneficiaryKey())`, `caller.associationId().equals(...)`).

**Q9. How do you enforce that a newly registered Coordinator cannot publish requests before Admin approval?**
> **Answer:**
> 1. In `AuthService.register`, a `COORDINATOR` creates an `Association` with `VerificationStatus.PENDING` (`400` if `associationName` is missing).
> 2. `JwtService.generateToken` computes claim `associationVerified = (association != null && association.getVerificationStatus() == VerificationStatus.APPROVED)` (`false` while pending).
> 3. In `ResQLink`'s `AssistanceRequestService.bindCallerIdentityForCreate` (and `requireCallerOwnsRequest`, plus `VolunteerOfferService.verifyAcceptPermission`), if `caller.isCoordinator() && !caller.associationVerified()`, the backend throws `403 Forbidden`.
> 4. Once an Admin approves the association (`PATCH /api/admin/associations/{id}/verify`), the coordinator re-logins (or refreshes) to obtain a fresh JWT with `associationVerified: true`.

**Q10. How are passwords stored and recovered?**
> **Answer:**
> - Storage: `AuthService` hashes all passwords with `BCryptPasswordEncoder` (`SecurityConfig.passwordEncoder()`) and never stores plaintext. `User.java` marks `passwordHash` with `@JsonIgnore`, and DTOs (`UserProfileDto`, `PublicUserDto`) omit it.
> - Recovery (`US-21`): `POST /api/auth/forgot-password` creates a `PasswordResetToken` with a random UUID, `used = false`, and a 30-minute expiry (`LocalDateTime.now().plusMinutes(30)`). `POST /api/auth/reset-password` checks `!used`, `!expiresAt.isBefore(now)`, and `user.accountStatus == ACTIVE`, updates the BCrypt hash, and marks `used = true` so the token cannot be replayed.

**Q11. How does cross-service abuse moderation (`moderate-remove`) work end-to-end?**
> **Answer:**
> 1. Any active user submits `POST /api/reports` (`ReportService.createReport`). It blocks self-reporting (`400`) and duplicate `OPEN` reports by the same reporter on the same `(targetType, targetId)` (`409`).
> 2. An Admin resolves it via `PATCH /api/admin/reports/{id}/resolve` (`AdminController.resolveReport`), passing their `Authorization` header.
> 3. If `action == REQUEST_REMOVED`, `AdminService.moderateRemoveRequest` sends `PATCH /api/requests/{targetId}/moderate-remove` to `request-service` with both the Admin's `Bearer` JWT and `X-Internal-Service-Key`.
> 4. `AssistanceRequestService.moderateRemoveRequest` sets `deleted = true` (and `status = CANCELLED` if `OPEN`), so `GET /api/requests/{id}` returns `404 Not Found`.

---

### Theme C: Business Logic, Concurrency & Edge Cases

**Q12. How do you prevent race conditions if two volunteers/actions mutate the same request or intervention simultaneously?**
> **Answer:** Both `AssistanceRequestRepository` (`ResQLink`) and `InterventionRepository` (`offer-service`) define `@Lock(LockModeType.PESSIMISTIC_WRITE)` queries (`findByIdForUpdate(@Param("id") UUID id)`). `AssistanceRequestService` uses `findByIdForUpdate` for `updateRequest`, `cancelRequest`, `deleteRequest`, `moderateRemoveRequest`, `assignRequest`, and `updateProgressStatus`, and `InterventionService` uses it for `updateStatus` and `confirmHelp`. That executes a database `SELECT ... FOR UPDATE` inside the `@Transactional` boundary, serializing concurrent state transitions.

**Q13. What are the exact valid state transitions for `AssistanceRequest`, `VolunteerOffer`, and `Intervention`?**
> **Answer:**
> - **`AssistanceRequest` (`RequestStatus`):** Starts `OPEN`. Can be edited/cancelled/deleted only while `OPEN` (`409 Conflict` otherwise). `OPEN -> ASSIGNED` (via `/assign`), `ASSIGNED -> IN_PROGRESS -> COMPLETED` (via `/status`, idempotent if already at target status, `409` on invalid transition).
> - **`VolunteerOffer` (`OfferStatus`):** Starts `PENDING`. Only `PENDING` offers can be `ACCEPTED` or `WITHDRAWN` (`409` otherwise). Accepting one sets it to `ACCEPTED` and all other `PENDING` offers on that request to `REJECTED`, leaving `WITHDRAWN` offers untouched.
> - **`Intervention` (`InterventionStatus`):** Starts `PENDING`. `PENDING -> IN_PROGRESS` (records `startedAt`) → `COMPLETED` (records `completedAt`). Attempting to modify a `COMPLETED` intervention or skip states throws `400 Bad Request`.

**Q14. How do you prevent a volunteer from confirming their own help or rating an incomplete intervention?**
> **Answer:** `SecurityConfig` restricts `POST /api/interventions/{id}/confirmation` to `BENEFICIARY` or `ADMIN`. Inside `InterventionService.confirmHelp`:
> 1. Checks ownership (`caller.userId().equals(intervention.getBeneficiaryKey())` or `caller.associationId().equals(intervention.getAssociationId())`).
> 2. Requires `status == InterventionStatus.COMPLETED` (`409 Conflict` if not).
> 3. Prevents duplicate confirmation (`isBeneficiaryConfirmed()` → `409 Conflict`).
> 4. Validates `1 <= rating <= 5` (`400 Bad Request` otherwise).

**Q15. How do you prevent an Admin from locking themselves out of the platform?**
> **Answer:** `AdminService` (`auth-service`) explicitly compares `targetUserId.equals(adminId)` in `updateUserStatus`, `softDeleteUser`, `updateUserRole`, and `applyModerationAction(USER_SUSPENDED)`: an Admin cannot suspend, soft-delete, or demote their own account (`400 Bad Request`), and `AdminDashboardComponent` also disables those controls in the UI when `isSelf(u)` is true.

**Q16. Why does `AssistanceRequest.java` put `@JsonIgnore` on `beneficiaryKey`, and why does `User.java` put `@JsonIgnore` on `passwordHash`?**
> **Answer:** Privacy and security by default. `GET /api/requests/available` and `GET /api/requests/{id}` are public endpoints—hiding `beneficiaryKey` prevents leaking user UUIDs in public JSON payloads while `GET /api/requests/assignment/{id}` (which returns `RequestAssignmentDto` including `beneficiaryKey`) is locked down to `ROLE_INTERNAL_SERVICE` and `ROLE_ADMIN`. Similarly, `@JsonIgnore` on `User.passwordHash` guarantees BCrypt hashes are never serialized even if an entity is ever inspected directly.

---

### Theme D: Angular 18 Frontend, Signals & GSAP UX

**Q17. Why did you use Angular Signals (`signal`, `computed`) alongside RxJS instead of pure RxJS `BehaviorSubject` everywhere?**
> **Answer:** RxJS is ideal for async HTTP streams, timers (`timer(0, 4000)` in `ConversationComponent`, `timer(0, 30_000)` in `NotificationService`), and `forkJoin` parallel calls. Angular Signals (`AuthService._token`, `AuthService._user`, `isAuthenticated`, `MyRequestsComponent.open`/`assigned`/`cancelled`, `VolunteerRequestDetailComponent.myOffer`) give synchronous, glitch-free reactive state with automatic fine-grained template updates and zero manual `AsyncPipe` or subscription leaks for local/derived state.

**Q18. How does `authInterceptor` handle unauthenticated/expired sessions without infinite redirect loops?**
> **Answer:** `authInterceptor` (`auth.interceptor.ts`) only attaches `Authorization: Bearer` when `req.url.startsWith('/api/')`. In `catchError`, it ignores `401` on `/api/auth/login` and `/api/auth/register` (so wrong-password errors display on the form). On any other `401`, it calls `auth.logout(false)` and uses a module-level `handlingUnauthorized` guard flag (reset after `1000ms`) to show one toast and navigate to `/login` once even if multiple parallel `forkJoin` requests fail with `401` simultaneously.

**Q19. How does `MyRequestsComponent` know which requests belong to the user across devices vs Sprint 1/2 `localStorage`?**
> **Answer:** `MyRequestsComponent.load()` (`my-requests.component.ts:88-113`) checks `this.auth.user()`. When signed in, it calls `this.requests.getMine()` (`GET /api/requests/mine` in `ResQLink`, which reads `caller.associationId()` for Coordinators or `caller.userId()` for Beneficiaries) and merges those results by ID with any legacy `session.requestIds()` saved in `localStorage`. So authenticated users see all their requests from any browser/device.

**Q20. How do you prevent GSAP and `ScrollTrigger` memory leaks when navigating between Angular routes?**
> **Answer:** Every animated component (`HomeComponent`, `MyOffersComponent`, `MyRequestsComponent`, `AdminDashboardComponent`, `ConversationComponent`) wraps its animations inside `MotionService.createSession(this.host.nativeElement, ...)` in `ngAfterViewInit` and calls `this.session?.destroy()` in `ngOnDestroy`. `createSession` uses `gsap.context(..., scope)` and `gsap.matchMedia()`, so `destroy()` calls `mm.revert()`, `ctx.revert()`, removes the Lenis `gsap.ticker` callback, and destroys `Lenis`, cleanly tearing down all DOM listeners and ScrollTriggers.

**Q21. Why does `SessionService` still exist if you now have `AuthService`?**
> **Answer:** `SessionService` (`session.service.ts`) originally stored anonymous device keys in `localStorage` during Sprint 1 & 2. In Sprint 3, `AuthService.setSession` calls `session.syncFromAuth(user)` to overwrite `beneficiaryKey`, `volunteerKey`, `volunteerName`, `associationId`, and `associationName` with the authenticated `UserProfile`, and `clearAuthSync()` clears them on logout—keeping all Sprint 1/2 components working seamlessly with real authenticated identities.

---

### Theme E: Honest Known Limitations & How to Defend Them Smartly

*(Juries love candidates who know their own system's trade-offs and exact next steps!)*

**Q22. Notice `MyOffersComponent` loads `requests.getAll()` and fans out `GET /api/offers/request/{id}` via `forkJoin`. Why isn't there a `GET /api/offers/volunteer` endpoint?**
> **Answer (Honest & Senior):** Look at `VolunteerOfferRepository.java`—we actually already declared `List<VolunteerOffer> findByVolunteerKey(String volunteerKey)` on the repository! For the Sprint 3 UI deadline, `MyOffersComponent` reconstructed the volunteer's offer list by combining `requests.getAll()`, `interventions.getByVolunteerKey()`, and `offerApi.getByRequest(id)` in `forkJoin` (which works reliably across devices without breaking existing API contracts). **Next improvement:** expose `GET /api/offers/volunteer` backed by `findByVolunteerKey(caller.userId().toString())` to turn $O(N)$ HTTP calls into a single query.

**Q23. Chat (`ConversationComponent`) polls every 4 seconds (`timer(0, 4000)`) and notifications poll every 30 seconds (`POLL_MS = 30_000`). Why not WebSockets?**
> **Answer:** Polling with RxJS `timer` + `takeUntil(this.destroy$)` and `switchMap` gave us zero-config compatibility with standard HTTP Nginx proxying (`docker/nginx.conf`), stateless JWT headers via `authInterceptor`, and immediate reliability for Sprint 2/3. For higher concurrency in production, we would upgrade `/api/messages` and `/api/notifications` to **Spring WebSocket (STOMP) or Server-Sent Events (SSE)** with Nginx `Upgrade` headers.

**Q24. `auth-service` implements `POST /api/auth/refresh` with `RefreshToken` rotation, yet the Angular `authInterceptor` redirects to `/login` on `401`. Why?**
> **Answer:** We built the backend refresh-token infrastructure (`RefreshToken` entity, 7-day TTL, one-time rotation & `POST /api/auth/logout` revocation in `AuthService.java`) to be production-ready and Postman-verified, while keeping access tokens at `86400s` (24 hours) for the demo. Wiring `authInterceptor` to queue failed requests and silently call `/api/auth/refresh` on `401` is the natural next frontend step.

**Q25. All 3 services use `spring.jpa.hibernate.ddl-auto=update`. Is that safe for production?**
> **Answer:** `ddl-auto=update` is great for rapid academic sprints and Docker Compose startup without manual schema drift, but in production it cannot safely drop columns or enforce complex data migrations. For production, we would switch to `ddl-auto=validate` and manage versioned schemas with **Flyway** or **Liquibase** (building on our existing SQL migration scripts at the repo root). Also, `VolunteerOfferService.createOffer` currently relies on UI guards (`myOffer` / `nameTaken` in `request-detail.component.ts`) rather than a DB-level duplicate-active-offer check—adding a backend check `existsByRequestIdAndVolunteerKeyAndStatus(..., PENDING)` is a 3-line hardening improvement.

---

## 5. 5-Minute Live Demo Script (Zero-Breakage Click Order)

### Pre-Flight Seeded Accounts (`DataSeeder.java`)
| Role | Email | Password | State |
|---|---|---|---|
| **Admin** | `admin@resqlink.tn` | `Admin123!` | `ACTIVE` |
| **Beneficiary** | `beneficiary@resqlink.tn` | `User123!` | `ACTIVE` (Amina Ben Salah) |
| **Volunteer** | `volunteer@resqlink.tn` | `User123!` | `ACTIVE` (Youssef Trabelsi) |
| **Coordinator (Approved)** | `coordinator@resqlink.tn` | `User123!` | `ACTIVE` · `Croissant Rouge Local` (`APPROVED`) |
| **Coordinator (Pending)** | `pending.coord@resqlink.tn` | `User123!` | `ACTIVE` · `Espoir Solidaire` (`PENDING`) |

### Step-by-Step 5-Minute Flow

1. **0:00 – 0:45 | Landing & Scrollytelling (`/`)**
   - Open `http://localhost:4200`. Scroll slowly past the hero, stats sheet, 3-step SVG paper-plane trail, and CTA curtain to show GSAP `ScrollTrigger` + `MotionPathPlugin` + `latest` live open request fetched from `request-service`.
   - Click **Browse Requests** (`/volunteer/requests`) — demonstrate public discovery & filters (`category`, `location`, `preferredDate`).

2. **0:45 – 1:45 | Beneficiary Creates Request (`/login` → `/beneficiary/new`)**
   - Sign in as `beneficiary@resqlink.tn` / `User123!`.
   - Create a new request (e.g., *"Groceries for elderly neighbor"*, `GROCERIES`, `Sfax`, tomorrow's date) → redirects to `/beneficiary/requests` (`MyRequestsComponent` synced via `GET /api/requests/mine`).

3. **1:45 – 2:45 | Volunteer Submits Offer (`/volunteer/requests` → `/volunteer/requests/:id`)**
   - Log out → Sign in as `volunteer@resqlink.tn` / `User123!`.
   - Open the newly created request → click **Offer to help** (`POST /api/offers`).
   - Briefly show `/volunteer/offers` (`PENDING` status).

4. **2:45 – 4:00 | Beneficiary Accepts Offer, Chat & Completion (`/beneficiary/requests/:id` → `/conversations/:id`)**
   - Log out → Sign in as `beneficiary@resqlink.tn` / `User123!`.
   - Point out the **Notification Bell** (`NEW_OFFER`) in the navbar!
   - Open the request → click **Accept Offer** (`PATCH /api/offers/{id}/accept` → atomically assigns request, rejects other pending offers, creates `Intervention`).
   - Open **Conversation** (`/conversations/:id`) → send a quick coordination message.
   - *(Optional fast-forward if time allows)*: Switch to Volunteer → `/volunteer/offers` → **Start** (`IN_PROGRESS`) → **Complete** (`COMPLETED`), then Beneficiary confirms & rates 5 stars!

5. **4:00 – 5:00 | Pending Coordinator Gate & Admin Governance (`/admin`)**
   - *(Quick RBAC highlight)*: Mention or show `pending.coord@resqlink.tn` (`Espoir Solidaire` is `PENDING`, so `associationVerified = false` blocks creating association requests with `403`).
   - Sign in as `admin@resqlink.tn` / `Admin123!` → lands on `/admin` (`AdminDashboardComponent`).
   - Show the 3 Bento KPI cards & 3 tabs:
     - **Users**: search/filter, suspend/reactivate, role dropdown (note self-protection `(You)` disabled).
     - **Associations**: approve `Espoir Solidaire` (`PENDING -> APPROVED`).
     - **Moderation queue**: show report resolution actions (`Remove Request` → triggers `auth-service` → `ResQLink /moderate-remove`, `Suspend Reported User`, `Dismiss`).

### Emergency Demo Safety Tips
- **If an account was modified during rehearsal:** Check `docker-compose.yml` is up (`docker compose ps`) or restart `auth-service` (`DataSeeder` seeds missing accounts, though existing modified statuses persist in the `resqlink_mysql_data` volume).
- **If a Coordinator was just approved by Admin:** Always **Log out and Log back in** as that Coordinator so the new JWT includes `associationVerified: true`.
- **Keep two browser profiles (Normal + Incognito)** open during the demo—one logged in as **Beneficiary**, one as **Volunteer/Admin**—to save 30 seconds of login/logout switching!

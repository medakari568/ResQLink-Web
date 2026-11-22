# ResQLink — Sprint 3 Architecture, UML & RBAC Specification (`US-19` to `US-27`)

**Branch:** `feat/sprint-3-auth-admin-moderation`  
**Scope:** Authentication, JWT RBAC, User Profile Management, Association Verification, Admin Governance & Abuse Moderation (`US-19`–`US-27`)  
**Related Artifacts:**
- Formal PlantUML Class Diagram: [`docs/sprint-3/sprint-3-class-diagram.puml`](./sprint-3-class-diagram.puml)
- Postman QA Suite: [`postman/ResQLink-Sprint3-US19-27.postman_collection.json`](../../postman/ResQLink-Sprint3-US19-27.postman_collection.json)

---

## 1. Microservices Architecture & Topology

Sprint 3 introduces `auth-service` (`:8082`) as the central identity, RBAC, association verification, and moderation authority, while securing cross-service workflows on `ResQLink` (`request-service :8080`) and `offer-service` (`:8081`) behind stateless signed JWT tokens.

| Service / App | Port | Owned Persistent Entities | Core Responsibilities |
|---|---|---|---|
| `auth-service` | `:8082` | `User`, `Association`, `PasswordResetToken`, `ModerationReport` | Registration, BCrypt credential verification, JWT issuance, password recovery, user profiles, admin user/association governance, abuse reporting & moderation resolution |
| `ResQLink` (`request-service`) | `:8080` | `AssistanceRequest` | Beneficiary & verified association request lifecycle, public discovery, JWT RBAC enforcement, `ROLE_ADMIN` moderation soft-delete hook (`moderate-remove`) |
| `offer-service` | `:8081` | `VolunteerOffer`, `Intervention`, `UserNotification`, `ConversationMessage` | Volunteer offers, offer acceptance & assignment, intervention tracking, confirmation & ratings, notifications, in-app messaging, association statistics |
| `resqlink-frontend` | `:4200` | — (Angular SPA + Nginx / `proxy.conf.json`) | Role-aware UI routes, JWT interceptor, route guards, Login/Register/Forgot-Reset views, Profile page, Admin dashboards, Abuse Report modal |

### Gateway / Reverse-Proxy Routing (`Nginx` & `proxy.conf.json`)

| URL Prefix | Upstream Target | Port |
|---|---|---|
| `/api/auth/**`, `/api/users/**`, `/api/reports/**`, `/api/admin/**` | `auth-service` | `:8082` |
| `/api/requests/**` | `ResQLink` (`request-service`) | `:8080` |
| `/api/offers/**`, `/api/interventions/**`, `/api/notifications/**`, `/api/messages/**` | `offer-service` | `:8081` |

### Stateless JWT Claims Contract

Every successful `POST /api/auth/login`, `POST /api/auth/register`, and `PUT /api/users/me` returns an `AuthResponse` (`{ token, tokenType, expiresInSeconds, user: UserProfileDto }`) containing an HS256-signed JWT token (`Authorization: Bearer <token>`). Downstream services (`ResQLink :8080`, `offer-service :8081`) verify the shared signing secret statelessly without querying `auth-service` on every call.

| Claim | Type | Meaning |
|---|---|---|
| `sub` | `UUID` (String) | Authenticated `User.id` |
| `email` | `String` | Account email |
| `fullName` | `String` | Display name for UI & audit metadata (`reporterName`, `volunteerName`) |
| `role` | `UserRole` | `BENEFICIARY`, `VOLUNTEER`, `COORDINATOR`, or `ADMIN` (mapped to `ROLE_<role>`) |
| `status` | `AccountStatus` | `ACTIVE`, `SUSPENDED`, or `DELETED` |
| `associationId` | `UUID` (nullable) | Linked `Association.id` when `role == COORDINATOR`; `null` otherwise |
| `associationName` | `String` (nullable) | Linked `Association.name` when `role == COORDINATOR`; `null` otherwise |
| `associationVerified` | `boolean` | `true` iff `role == COORDINATOR` and `Association.verificationStatus == APPROVED` |
| `iat` / `exp` | `NumericDate` | Issued-at and expiration timestamps (`86400s` default) |

### Seeded Demo Accounts

| Email | Password | Role | Account Status | Association Verification |
|---|---|---|---|---|
| `admin@resqlink.tn` | `Admin123!` | `ADMIN` | `ACTIVE` | N/A |
| `beneficiary@resqlink.tn` | `User123!` | `BENEFICIARY` | `ACTIVE` | N/A |
| `volunteer@resqlink.tn` | `User123!` | `VOLUNTEER` | `ACTIVE` | N/A |
| `coordinator@resqlink.tn` | `User123!` | `COORDINATOR` | `ACTIVE` | `APPROVED` (`associationVerified = true`) |
| `pending.coord@resqlink.tn` | `User123!` | `COORDINATOR` | `ACTIVE` | `PENDING` (`associationVerified = false`) |

---

## 2. Sprint 3 User Stories Traceability Matrix (`US-19`–`US-27`)

| US ID | User Story Summary | Primary Actor(s) | Endpoints Involved | Key Rules & Status Codes | Postman Coverage |
|---|---|---|---|---|---|
| `US-19` | Account registration (Beneficiary, Volunteer, or Coordinator with Association details) | Guest | `POST /api/auth/register` | Rejects `ADMIN` self-registration (`403`); rejects duplicate email (`409`); Coordinator creates `Association` with `PENDING` status (`201`) | Requests `01`–`05` |
| `US-20` | Secure login & stateless JWT session issuance | Registered User | `POST /api/auth/login` | Validates BCrypt password (`401` on mismatch); blocks `SUSPENDED` or `DELETED` accounts (`403`); returns `AuthResponse` with JWT (`associationVerified` claim) & `UserProfileDto` (`200`) | Requests `06`–`12` |
| `US-21` | Forgot password & single-use token password reset | Registered User | `POST /api/auth/forgot-password`, `POST /api/auth/reset-password` | Generates expiring single-use `PasswordResetToken` (`200`); invalid/expired/reused token rejected (`400`); new password replaces BCrypt hash (`200`) | Requests `13`–`17` |
| `US-22` | Authenticated profile viewing, self-update & public user card | Authenticated User | `GET /api/users/me`, `PUT /api/users/me`, `GET /api/users/{id}/public` | `/api/users/**` requires valid JWT (`401` if missing); `PUT` updates profile/password and returns refreshed `AuthResponse`; `/public` hides sensitive fields | Requests `18`–`20` |
| `US-23` | Admin user governance (filter, search, role assignment, suspend/activate, soft delete) | `ADMIN` | `GET /api/admin/users`, `PATCH /api/admin/users/{id}/role`, `PATCH /api/admin/users/{id}/status`, `DELETE /api/admin/users/{id}` | Restricted to `ADMIN` (`403` for other roles); `SUSPENDED` and `DELETED` users are blocked from login (`403`); `ACTIVE` restores login | Requests `30`–`37`, `47`–`48` |
| `US-24` | Association verification workflow by Admin | `ADMIN`, `COORDINATOR` | `GET /api/admin/associations`, `PATCH /api/admin/associations/{id}/verify` | Lists associations by `VerificationStatus`; Admin sets `APPROVED` or `REJECTED` with note, recording `verifiedByUserId` & `verifiedAt`; Coordinator re-logins to refresh JWT `associationVerified` claim | Requests `21`, `24`–`27` |
| `US-25` | Cross-service JWT authentication & RBAC enforcement | All Roles | Protected endpoints on `:8082`, `:8080`, `:8081` | Missing/invalid JWT returns `401`; wrong role or `PENDING` coordinator on `POST /api/requests` returns `403`; `ROLE_ADMIN` required on `/api/admin/**` and `/moderate-remove` | Requests `06`, `21`–`23`, `27`–`30`, `42`, `44` |
| `US-26` | Submit & track abuse reports against requests or users | Authenticated User | `POST /api/reports`, `GET /api/reports/my` | Prevents self-reporting (`400`); prevents duplicate `OPEN` report by same reporter for same target (`409`); records `reporterId`, `reporterName`, `targetType`, `targetId`, `reason` (`201`) | Requests `38`–`41` |
| `US-27` | Admin moderation queue & cross-service resolution (`moderate-remove`) | `ADMIN` | `GET /api/admin/reports`, `PATCH /api/admin/reports/{id}/resolve`, `PATCH /api/requests/{id}/moderate-remove` | Admin resolves report (`UNDER_REVIEW`, `ACTION_TAKEN`, `DISMISSED`); `REQUEST_REMOVED` triggers `ResQLink /moderate-remove` (`ROLE_ADMIN`) to soft-delete the request (`GET` subsequently returns `404`) | Requests `42`–`46` |

---

## 3. Domain Class Diagram (Mermaid)

Mirrors [`sprint-3-class-diagram.puml`](./sprint-3-class-diagram.puml) with pure persistent domain entities and enumerations only (no controllers, services, or repositories) and explicit cardinalities.

```mermaid
classDiagram
    direction TB

    class User {
        <<entity auth-service>>
        -UUID id
        -String fullName
        -String email
        -String passwordHash
        -String phone
        -String location
        -String bio
        -UserRole role
        -AccountStatus accountStatus
        -LocalDateTime createdAt
        -LocalDateTime updatedAt
        +isActive() boolean
        +canLogin() boolean
        +isAdmin() boolean
        +isCoordinator() boolean
        +updateProfile(String fullName, String phone, String location, String bio) void
        +changePassword(String passwordHash) void
        +assignRole(UserRole role) void
        +suspend() void
        +activate() void
        +softDelete() void
    }

    class Association {
        <<entity auth-service>>
        -UUID id
        -String name
        -String registrationNumber
        -String description
        -VerificationStatus verificationStatus
        -String verificationNote
        -UUID verifiedByUserId
        -LocalDateTime verifiedAt
        -LocalDateTime createdAt
        +isApproved() boolean
        +isPending() boolean
        +approve(UUID adminId, String note) void
        +reject(UUID adminId, String note) void
    }

    class PasswordResetToken {
        <<entity auth-service>>
        -UUID id
        -String token
        -LocalDateTime expiresAt
        -boolean used
        -LocalDateTime createdAt
        +isExpired(LocalDateTime now) boolean
        +isUsable(LocalDateTime now) boolean
        +markUsed() void
    }

    class ModerationReport {
        <<entity auth-service>>
        -UUID id
        -UUID reporterId
        -String reporterName
        -ReportTargetType targetType
        -UUID targetId
        -ReportReason reason
        -String details
        -ReportStatus status
        -ModerationAction actionTaken
        -String adminNote
        -UUID resolvedByAdminId
        -LocalDateTime createdAt
        -LocalDateTime resolvedAt
        +isOpen() boolean
        +markUnderReview() void
        +resolve(UUID adminId, ReportStatus resolution, ModerationAction action, String note) void
        +dismiss(UUID adminId, String note) void
    }

    class UserRole {
        <<enumeration>>
        BENEFICIARY
        VOLUNTEER
        COORDINATOR
        ADMIN
    }

    class AccountStatus {
        <<enumeration>>
        ACTIVE
        SUSPENDED
        DELETED
    }

    class VerificationStatus {
        <<enumeration>>
        PENDING
        APPROVED
        REJECTED
    }

    class ReportTargetType {
        <<enumeration>>
        REQUEST
        USER
    }

    class ReportReason {
        <<enumeration>>
        SPAM
        FRAUD
        HARASSMENT
        INAPPROPRIATE_CONTENT
        FAKE_ACCOUNT
        OTHER
    }

    class ReportStatus {
        <<enumeration>>
        OPEN
        UNDER_REVIEW
        ACTION_TAKEN
        DISMISSED
    }

    class ModerationAction {
        <<enumeration>>
        NONE
        REQUEST_REMOVED
        USER_SUSPENDED
        WARNING_ISSUED
    }

    class AssistanceRequest {
        <<external ResQLink>>
        -UUID id
        -String title
        -String description
        -String location
        -LocalDate preferredDate
        -LocalDateTime createdAt
        -RequestStatus status
        -RequestCategory category
        -UUID associationId
        -String associationName
        -String beneficiaryKey
        -boolean deleted
        +isOpen() boolean
        +assign() void
        +cancel() void
        +updateProgress(RequestStatus status) void
        +moderateRemove() void
    }

    class VolunteerOffer {
        <<external offer-service>>
        -UUID id
        -String volunteerName
        -String volunteerKey
        -LocalDateTime offeredAt
        -UUID requestId
        -OfferStatus status
        +isPending() boolean
        +accept() void
        +reject() void
        +withdraw() void
    }

    class Intervention {
        <<external offer-service>>
        -UUID id
        -UUID requestId
        -UUID offerId
        -String volunteerName
        -InterventionStatus status
        -LocalDateTime createdAt
        -LocalDateTime startedAt
        -LocalDateTime completedAt
        -UUID associationId
        -String beneficiaryKey
        -String volunteerKey
        -boolean beneficiaryConfirmed
        -Integer rating
        -String ratingComment
        -LocalDateTime confirmedAt
        +start() void
        +complete() void
        +confirmAndRate(Integer rating, String comment) void
    }

    class RequestStatus {
        <<enumeration>>
        OPEN
        CANCELLED
        ASSIGNED
        IN_PROGRESS
        COMPLETED
    }

    class RequestCategory {
        <<enumeration>>
        GROCERIES
        CLOTHING
        TUTORING
        OTHER
    }

    class OfferStatus {
        <<enumeration>>
        PENDING
        ACCEPTED
        REJECTED
        WITHDRAWN
    }

    class InterventionStatus {
        <<enumeration>>
        PENDING
        IN_PROGRESS
        COMPLETED
    }

    User "0..*" --> "0..1" Association : coordinator belongs to
    User "0..1" --> "0..*" Association : admin verifies
    User "1" *-- "0..*" PasswordResetToken : owns
    User "1" --> "0..*" ModerationReport : submits as reporter
    User "0..1" --> "0..*" ModerationReport : admin resolves
    ModerationReport "0..*" ..> "0..1" User : targetId for USER
    User "1" ..> "0..*" AssistanceRequest : beneficiaryKey UUID ref
    Association "0..1" ..> "0..*" AssistanceRequest : associationId UUID ref
    User "1" ..> "0..*" VolunteerOffer : volunteerKey UUID ref
    ModerationReport "0..*" ..> "0..1" AssistanceRequest : targetId for REQUEST
    AssistanceRequest "1" ..> "0..*" VolunteerOffer : requestId UUID ref
    AssistanceRequest "1" ..> "0..1" Intervention : requestId UUID ref
    VolunteerOffer "1" ..> "0..1" Intervention : offerId UUID ref
```

---

## 4. Sprint 3 Sequence Diagrams

### 4a. Login & JWT Issuance (`US-20`)

```mermaid
sequenceDiagram
    autonumber
    actor U as "Registered User"
    participant FE as "Angular Frontend (:4200)"
    participant Auth as "auth-service (:8082)"
    participant DB as "MySQL auth_db"

    U->>FE: Submit email & password
    FE->>Auth: POST /api/auth/login { email, password }
    Auth->>DB: SELECT user LEFT JOIN association WHERE email = ?
    DB-->>Auth: User record (or empty)

    alt User not found OR BCrypt password mismatch
        Auth-->>FE: 401 Unauthorized (Invalid credentials)
        FE-->>U: Display authentication error
    else accountStatus is SUSPENDED or DELETED
        Auth-->>FE: 403 Forbidden (Account is suspended or deleted)
        FE-->>U: Display account restricted notice
    else accountStatus is ACTIVE and password matches
        Note over Auth: Compute associationVerified = (role == COORDINATOR and association.verificationStatus == APPROVED)
        Auth->>Auth: Sign JWT (sub, email, fullName, role, associationId, associationName, associationVerified)
        Auth-->>FE: 200 OK AuthResponse (token + user claims)
        FE->>FE: Store JWT & session state, attach Bearer header via HTTP interceptor
        FE-->>U: Redirect to role workspace
    end
```

### 4b. Verified Coordinator / Beneficiary Authenticated Request Creation with JWT RBAC Check (`US-24` / `US-25`)

```mermaid
sequenceDiagram
    autonumber
    actor C as "Beneficiary or Coordinator"
    participant FE as "Angular Frontend (:4200)"
    participant Req as "ResQLink request-service (:8080)"
    participant ReqDB as "MySQL resqlink_requests"

    C->>FE: Submit new assistance request form
    FE->>Req: POST /api/requests (Authorization: Bearer JWT, CreateAssistanceRequestDto)
    Req->>Req: JwtAuthFilter validates signature and expiration

    alt Missing, malformed, or expired JWT
        Req-->>FE: 401 Unauthorized
        FE-->>C: Redirect to /login
    else Role is not BENEFICIARY or COORDINATOR
        Req-->>FE: 403 Forbidden (Insufficient role permissions)
        FE-->>C: Show access denied alert
    else Role is COORDINATOR and associationVerified == false
        Req-->>FE: 403 Forbidden (Association verification is PENDING or REJECTED)
        FE-->>C: Prompt coordinator to await Admin approval
    else Authorized BENEFICIARY or Verified COORDINATOR
        Note over Req: Bind beneficiaryKey = jwt.sub for BENEFICIARY, or associationId + associationName from jwt for COORDINATOR
        Req->>ReqDB: INSERT INTO assistance_requests (status = OPEN, deleted = false)
        ReqDB-->>Req: Persisted AssistanceRequest
        Req-->>FE: 201 Created (AssistanceRequest)
        FE-->>C: Display newly published open request
    end
```

### 4c. Abuse Report & Admin Resolution Calling `ResQLink /moderate-remove` (`US-26` / `US-27`)

```mermaid
sequenceDiagram
    autonumber
    actor Rep as "Reporter (User)"
    actor Adm as "Admin"
    participant Auth as "auth-service (:8082)"
    participant AuthDB as "MySQL auth_db"
    participant Req as "ResQLink request-service (:8080)"
    participant ReqDB as "MySQL resqlink_requests"

    Rep->>Auth: POST /api/reports (Bearer reporterJWT, { targetType: REQUEST, targetId, reason, details })
    Auth->>Auth: Validate JWT & check self-report (400) and duplicate OPEN report (409)
    Auth->>AuthDB: INSERT INTO moderation_reports (status = OPEN, actionTaken = NONE)
    AuthDB-->>Auth: Saved ModerationReport
    Auth-->>Rep: 201 Created (ModerationReportDto)

    Adm->>Auth: GET /api/admin/reports?status=OPEN (Bearer adminJWT)
    Auth->>Auth: Require ROLE_ADMIN (403 otherwise)
    Auth->>AuthDB: SELECT reports WHERE status = OPEN
    AuthDB-->>Auth: Open reports list
    Auth-->>Adm: 200 OK List of ModerationReportDto

    Adm->>Auth: PATCH /api/admin/reports/{id}/resolve (Bearer adminJWT, { resolution: ACTION_TAKEN, action: REQUEST_REMOVED, adminNote })
    Auth->>Auth: Verify ROLE_ADMIN

    alt action == REQUEST_REMOVED and targetType == REQUEST
        Auth->>Req: PATCH /api/requests/{targetId}/moderate-remove (Authorization: Bearer adminJWT)
        Req->>Req: Verify JWT has ROLE_ADMIN (403 otherwise)
        Req->>ReqDB: UPDATE assistance_requests SET deleted = true WHERE id = targetId
        ReqDB-->>Req: Updated row
        Req-->>Auth: 200 OK (or 204 No Content)
    else action == USER_SUSPENDED and targetType == USER
        Auth->>AuthDB: UPDATE users SET account_status = SUSPENDED WHERE id = targetId
    end

    Auth->>AuthDB: UPDATE moderation_reports SET status = ACTION_TAKEN, action_taken, admin_note, resolved_by_admin_id, resolved_at
    AuthDB-->>Auth: Updated ModerationReport
    Auth-->>Adm: 200 OK (ModerationReportDto)
```

---

## 5. Complete REST API Reference

### 5.1 `auth-service` (`http://localhost:8082`)

#### Authentication & Recovery (`/api/auth/**`)

| Method | Path | Access | Request Body | Success Response | Error Status Codes |
|---|---|---|---|---|---|
| `POST` | `/api/auth/register` | Public | `{ fullName, email, password, role, phone?, location?, associationName?, registrationNumber?, associationDescription? }` | `201 AuthResponse` | `400` validation / missing association fields for Coordinator, `403` `role=ADMIN`, `409` duplicate email |
| `POST` | `/api/auth/login` | Public | `{ email, password }` | `200 AuthResponse` | `401` invalid credentials, `403` `SUSPENDED` or `DELETED` account |
| `POST` | `/api/auth/forgot-password` | Public | `{ email }` | `200 { message, resetToken, expiresAt }` | `404` / `400` unknown or invalid email |
| `POST` | `/api/auth/reset-password` | Public | `{ token, newPassword }` | `200 { message }` | `400` invalid, expired, or already-used token |

#### User Profile (`/api/users/**`)

| Method | Path | Access | Request Body / Params | Success Response | Error Status Codes |
|---|---|---|---|---|---|
| `GET` | `/api/users/me` | Authenticated | — | `200 UserProfileDto` | `401` unauthenticated |
| `PUT` | `/api/users/me` | Authenticated | `{ fullName, phone?, location?, bio?, currentPassword?, newPassword? }` | `200 AuthResponse` | `400` invalid currentPassword/validation, `401` unauthenticated |
| `GET` | `/api/users/{id}/public` | Authenticated | Path `id` (`UUID`) | `200 PublicUserDto` (`id`, `fullName`, `role`, `location`; omits `email`, `phone`, `bio`, `passwordHash`) | `401` unauthenticated, `404` user not found |

#### Moderation Reporting (`/api/reports/**`)

| Method | Path | Access | Request Body / Params | Success Response | Error Status Codes |
|---|---|---|---|---|---|
| `POST` | `/api/reports` | Authenticated | `{ targetType, targetId, reason, details }` | `201 ModerationReportDto` | `400` self-report (`targetType=USER` and `targetId == caller`), `401` unauthenticated, `409` duplicate `OPEN` report by same reporter on same target |
| `GET` | `/api/reports/my` | Authenticated | — | `200 List<ModerationReportDto>` | `401` unauthenticated |

#### Admin Governance (`/api/admin/**` — `ROLE_ADMIN` required)

| Method | Path | Access | Request Body / Query Params | Success Response | Error Status Codes |
|---|---|---|---|---|---|
| `GET` | `/api/admin/users` | `ADMIN` | `?role=&status=&search=` | `200 List<UserProfileDto>` | `401`, `403` non-admin |
| `PATCH` | `/api/admin/users/{id}/status` | `ADMIN` | `{ status }` (`ACTIVE` \| `SUSPENDED` \| `DELETED`) | `200 UserProfileDto` | `400`, `401`, `403`, `404` |
| `DELETE` | `/api/admin/users/{id}` | `ADMIN` | Path `id` (`UUID`) | `200` / `204` (soft-deletes user: `accountStatus=DELETED`) | `401`, `403`, `404` |
| `PATCH` | `/api/admin/users/{id}/role` | `ADMIN` | `{ role }` (`BENEFICIARY` \| `VOLUNTEER` \| `COORDINATOR` \| `ADMIN`) | `200 UserProfileDto` | `400`, `401`, `403`, `404` |
| `GET` | `/api/admin/associations` | `ADMIN` | `?status=` (`PENDING` \| `APPROVED` \| `REJECTED`) | `200 List<AssociationDto>` | `401`, `403` |
| `PATCH` | `/api/admin/associations/{id}/verify` | `ADMIN` | `{ decision, note? }` (`decision`: `APPROVED` \| `REJECTED`) | `200 AssociationDto` | `400`, `401`, `403`, `404` |
| `GET` | `/api/admin/reports` | `ADMIN` | `?status=` (`OPEN` \| `UNDER_REVIEW` \| `ACTION_TAKEN` \| `DISMISSED`) | `200 List<ModerationReportDto>` | `401`, `403` |
| `PATCH` | `/api/admin/reports/{id}/resolve` | `ADMIN` | `{ resolution, action, adminNote? }` | `200 ModerationReportDto` | `400`, `401`, `403`, `404` |

### 5.2 `ResQLink` Request Service (`http://localhost:8080`)

| Method | Path | Access | Summary |
|---|---|---|---|
| `GET` | `/api/requests/available` | Public | List open non-deleted requests (`status=OPEN`, `deleted=false`) |
| `GET` | `/api/requests/filter` | Public | Filter open requests (`?category=&location=&preferredDate=`) |
| `GET` | `/api/requests/{id}` | Public | Read non-deleted request by UUID (`404` if soft-deleted) |
| `GET` | `/api/requests` | Authenticated | List all non-deleted requests |
| `GET` | `/api/requests/association/{associationId}` | `COORDINATOR` (own) / `ADMIN` | List requests belonging to an association |
| `GET` | `/api/requests/assignment/{id}` | Authenticated / Inter-service | Assignment snapshot consumed by `offer-service` |
| `POST` | `/api/requests` | `BENEFICIARY` or verified `COORDINATOR` | Create assistance request (`403` if `COORDINATOR` has `associationVerified=false` or wrong role) |
| `PUT` | `/api/requests/{id}` | Owner `BENEFICIARY` / verified `COORDINATOR` | Update `OPEN` request (`403` non-owner, `409` non-open) |
| `DELETE` | `/api/requests/{id}?associationId=` | Verified `COORDINATOR` (owner) | Soft-delete `OPEN` association request (`204`) |
| `PATCH` | `/api/requests/{id}/cancel` | Owner `BENEFICIARY` / `COORDINATOR` / `ADMIN` | Cancel `OPEN` request (`status=CANCELLED`) |
| `PATCH` | `/api/requests/{id}/assign` | Inter-service (`offer-service`) / Auth | Transition `OPEN` -> `ASSIGNED` |
| `PATCH` | `/api/requests/{id}/status?status=` | Inter-service (`offer-service`) / Auth | Transition `ASSIGNED` -> `IN_PROGRESS` -> `COMPLETED` |
| `PATCH` | `/api/requests/{id}/moderate-remove` | `ADMIN` (`ROLE_ADMIN`) | Sprint 3 moderation hook: sets `deleted=true` on flagged request (`403` if not `ROLE_ADMIN`) |

### 5.3 `offer-service` (`http://localhost:8081`)

| Method | Path | Access | Summary |
|---|---|---|---|
| `POST` | `/api/offers` | `VOLUNTEER` | Submit offer (`requestId`, `volunteerName`, `volunteerKey`) |
| `GET` | `/api/offers/request/{requestId}` | Authenticated | View offers submitted for a request |
| `PATCH` | `/api/offers/{offerId}/accept` | Owner `BENEFICIARY` / verified `COORDINATOR` | Accept offer, reject competing pending offers, create `Intervention` |
| `PATCH` | `/api/offers/{offerId}/withdraw` | Owner `VOLUNTEER` | Withdraw `PENDING` offer |
| `GET` | `/api/interventions/{interventionId}` | Authenticated participant / `ADMIN` | Load single intervention |
| `GET` | `/api/interventions/request/{requestId}` | Authenticated | List interventions for a request |
| `GET` | `/api/interventions/volunteer` | `VOLUNTEER` / `ADMIN` | Volunteer intervention history |
| `PATCH` | `/api/interventions/{interventionId}/status` | Assigned `VOLUNTEER` | Transition `PENDING -> IN_PROGRESS -> COMPLETED` |
| `POST` | `/api/interventions/{interventionId}/confirmation` | Owner `BENEFICIARY` | Confirm completed help and rate volunteer (`1..5`) |
| `GET` | `/api/interventions/rating-summary` | Public / Authenticated | Average rating & count for a volunteer |
| `GET` / `PATCH` | `/api/notifications/**` | Authenticated owner | List / mark-read user notifications |
| `GET` / `POST` | `/api/messages/intervention/{interventionId}` | Intervention participants | Read / send coordination chat messages |
| `GET` | `/api/interventions/association/{associationId}/statistics` | Verified `COORDINATOR` / `ADMIN` | Association KPIs & completion statistics |

---

## 6. Full RBAC Permission Matrix

Legend: `ALLOW` = Permitted | `OWN` = Permitted only on owned/assigned resource | `401` = Unauthenticated | `403` = Forbidden

| Endpoint / Frontend Route | Public (Guest) | `BENEFICIARY` | `VOLUNTEER` | `COORDINATOR` (`PENDING`) | `COORDINATOR` (`APPROVED`) | `ADMIN` |
|---|---|---|---|---|---|---|
| `POST /api/auth/register` (`role != ADMIN`) | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| `POST /api/auth/register` (`role = ADMIN`) | `403` | `403` | `403` | `403` | `403` | `403` |
| `POST /api/auth/login`, `/forgot-password`, `/reset-password` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| `GET /api/users/{id}/public` | `401` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| `GET / PUT /api/users/me` | `401` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| `POST /api/reports`, `GET /api/reports/my` | `401` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| `GET /api/admin/users`, `PATCH /role`, `PATCH /status`, `DELETE` | `401` | `403` | `403` | `403` | `403` | `ALLOW` |
| `GET /api/admin/associations`, `PATCH /{id}/verify` | `401` | `403` | `403` | `403` | `403` | `ALLOW` |
| `GET /api/admin/reports`, `PATCH /{id}/resolve` | `401` | `403` | `403` | `403` | `403` | `ALLOW` |
| `GET /api/requests/available`, `/filter`, `/api/requests/{id}` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| `POST /api/requests` | `401` | `ALLOW` | `403` | `403` | `ALLOW` | `403` |
| `PUT / DELETE / PATCH cancel /api/requests/{id}` | `401` | `OWN` | `403` | `403` | `OWN` | `ALLOW` (cancel) |
| `PATCH /api/requests/{id}/moderate-remove` | `401` | `403` | `403` | `403` | `403` | `ALLOW` |
| `POST /api/offers`, `PATCH /api/offers/{id}/withdraw` | `401` | `403` | `ALLOW` | `403` | `403` | `403` |
| `PATCH /api/offers/{offerId}/accept` | `401` | `OWN` | `403` | `403` | `OWN` | `403` |
| `PATCH /api/interventions/{id}/status` | `401` | `403` | `OWN` | `403` | `403` | `403` |
| `POST /api/interventions/{id}/confirmation` | `401` | `OWN` | `403` | `403` | `403` | `403` |
| `GET /api/interventions/association/{id}/statistics` | `401` | `403` | `403` | `403` | `OWN` | `ALLOW` |
| Frontend `/login`, `/register`, `/forgot-password`, `/reset-password` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| Frontend `/profile` | Redirect `/login` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| Frontend `/beneficiary/new`, `/beneficiary/requests`, `/beneficiary/requests/:id/edit` | Redirect `/login` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| Frontend `/volunteer/requests`, `/volunteer/requests/:id`, `/beneficiary/requests/:id`, `/volunteers` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| Frontend `/volunteer/offers`, `/volunteer/history`, `/conversations/:id` | Redirect `/login` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` | `ALLOW` |
| Frontend `/association/**` | Redirect `/login` | Redirect | Redirect | Pending Banner (read-only) | `ALLOW` | `ALLOW` |
| Frontend `/admin/**` | Redirect `/login` | Redirect | Redirect | Redirect | Redirect | `ALLOW` |

---

## 7. Formal Sprint 3 Business Rules (ISET PFE Specification)

1. **BR-S3-01 — Self-Registration Role Restriction (`US-19`):** Public registration (`POST /api/auth/register`) only permits `BENEFICIARY`, `VOLUNTEER`, and `COORDINATOR`. Any attempt to supply `role = ADMIN` MUST be rejected with HTTP `403 Forbidden`. Duplicate email addresses MUST be rejected with HTTP `409 Conflict`.
2. **BR-S3-02 — Coordinator Association Provisioning (`US-19`, `US-24`):** Registering with `role = COORDINATOR` requires `associationName` and `registrationNumber` (`400 Bad Request` if missing) and automatically creates an `Association` entity initialized with `verificationStatus = PENDING`.
3. **BR-S3-03 — Password Security (`US-19`, `US-20`, `US-22`):** Plaintext passwords are never stored or serialized. All user passwords are hashed using BCrypt (`User.passwordHash`) prior to persistence, and `passwordHash` is strictly omitted from all API DTOs.
4. **BR-S3-04 — Active Account Gate at Authentication (`US-20`, `US-23`):** Only users with `accountStatus = ACTIVE` may obtain a JWT token. Any login attempt for a `SUSPENDED` or `DELETED` account MUST return HTTP `403 Forbidden`, even when credentials are valid. Invalid credentials return HTTP `401 Unauthorized`.
5. **BR-S3-05 — Time-Bound Single-Use Password Recovery (`US-21`):** `POST /api/auth/forgot-password` issues a `PasswordResetToken` with an explicit `expiresAt` timestamp and `used = false`. Upon `POST /api/auth/reset-password`, the token is validated (`!used && now.isBefore(expiresAt)`), the user's `passwordHash` is updated, and `used` is immediately set to `true` so token replay fails.
6. **BR-S3-06 — Profile Self-Service & Public Projection (`US-22`):** Authenticated users access and update only their own profile via `GET / PUT /api/users/me`, receiving a refreshed `AuthResponse` so updated display names propagate into subsequent JWT claims. `GET /api/users/{id}/public` exposes non-sensitive profile data only.
7. **BR-S3-07 — Association Verification Enforcement (`US-24`, `US-25`):** A `COORDINATOR` cannot create, edit, or delete association assistance requests on `ResQLink` until an `ADMIN` approves their association (`VerificationStatus.APPROVED`) and a fresh JWT containing `associationVerified = true` is obtained. Unverified coordinators receive HTTP `403 Forbidden` on `POST /api/requests`.
8. **BR-S3-08 — Strict Admin Segregation (`US-23`, `US-24`, `US-25`, `US-27`):** All `/api/admin/**` endpoints on `auth-service` (`:8082`) and `PATCH /api/requests/{id}/moderate-remove` on `ResQLink` (`:8080`) require `ROLE_ADMIN`. Any authenticated non-admin caller receives HTTP `403 Forbidden`; any unauthenticated caller receives HTTP `401 Unauthorized`.
9. **BR-S3-09 — Admin Role & Lifecycle Governance (`US-23`):** Only `ADMIN` users may promote/reassign user roles (`PATCH /api/admin/users/{id}/role`), toggle account suspension (`PATCH /api/admin/users/{id}/status`), or soft-delete accounts (`DELETE /api/admin/users/{id}`, setting `accountStatus = DELETED`).
10. **BR-S3-10 — Abuse Reporting Integrity (`US-26`):** Any active authenticated user may file a `ModerationReport` targeting a `REQUEST` or `USER`. Self-reporting (`targetType == USER && targetId == reporterId`) is forbidden (`400 Bad Request`). A reporter cannot open multiple concurrent `OPEN` reports for the same `(targetType, targetId)` pair (`409 Conflict`).
11. **BR-S3-11 — Cross-Service Moderation Resolution (`US-27`):** When an `ADMIN` resolves a report (`PATCH /api/admin/reports/{id}/resolve`) with `resolution = ACTION_TAKEN`:
    - If `action == REQUEST_REMOVED` and `targetType == REQUEST`, `auth-service` invokes `PATCH /api/requests/{targetId}/moderate-remove` on `ResQLink` (`:8080`) using Admin authorization, marking `AssistanceRequest.deleted = true` so subsequent `GET /api/requests/{targetId}` queries return `404 Not Found`.
    - If `action == USER_SUSPENDED` and `targetType == USER`, `auth-service` transitions the target `User.accountStatus` to `SUSPENDED`.
12. **BR-S3-12 — Moderation & Verification Auditability (`US-24`, `US-27`):** Every association verification decision persists `verifiedByUserId`, `verifiedAt`, and `verificationNote`; every resolved moderation report persists `resolvedByAdminId`, `resolvedAt`, `actionTaken`, and `adminNote`.

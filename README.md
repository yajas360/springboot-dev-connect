# DevConnect API (Lab 01)

**Group:** Group A (Starter: `github.com/ayushsharmasst/DevConnect-2`)

Spring Boot REST API for managing **Developers** and **Projects** with JPA/Hibernate persistence, DTO contracts at the API boundary, JPQL skill and relationship queries, and structured error responses.

---

## 1. Setup & Database Instructions

### Prerequisites
- Java 17+ (verified on Java 24)
- Maven Wrapper (`./mvnw` or `mvnw.cmd`)
- PostgreSQL 14+ (or use the built-in `local` H2 profile)

### Option A: PostgreSQL (Default Profile)
Create the local database and user (matching your local PostgreSQL setup):
```sql
CREATE DATABASE devconnecta;
CREATE USER devconnect_a WITH PASSWORD 'your_password';
GRANT ALL PRIVILEGES ON DATABASE devconnecta TO devconnect_a;
```
Pass database credentials via environment variables (no passwords are committed in `application.properties`):
```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/devconnecta"
$env:DB_USERNAME="devconnect_a"
$env:DB_PASSWORD="your_password"
.\mvnw.cmd spring-boot:run
```

### Option B: Local Persistent File H2 (`local` Profile)
If PostgreSQL is not installed locally, run with the `local` profile (uses H2 in PostgreSQL compatibility mode persisted to `./.data/devconnect`):
```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
```

### Seeded Skills
On startup against an empty `skills` table, `SkillSeeder` inserts 8 default skills so `skillIds` and `techStackIds` can be used right away:
1. `Java` (`Backend`)
2. `Spring Boot` (`Backend`)
3. `PostgreSQL` (`Database`)
4. `React` (`Frontend`)
5. `TypeScript` (`Frontend`)
6. `Docker` (`DevOps`)
7. `Python` (`Backend`)
8. `Kubernetes` (`DevOps`)

---

## 2. Endpoint List

### Health
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/health` | Plain-text health check |
| `GET` | `/api/v1/status` | Application status JSON |

### Developer Module (`/api/v1/developers`)
| Method | Path | Description | Status Codes |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/developers` | Create developer | `201`, `400`, `404`, `409` |
| `GET` | `/api/v1/developers` | List all developers | `200` |
| `GET` | `/api/v1/developers/{id}` | Retrieve developer by ID | `200`, `404` |
| `GET` | `/api/v1/developers/search?skill=...&name=...` | Search developers by skill (case-insensitive; optional `name` filter) | `200`, `400` |
| `PUT` | `/api/v1/developers/{id}` | Full update of developer | `200`, `400`, `404`, `409` |
| `PATCH` | `/api/v1/developers/{id}` | Partial update of developer | `200`, `400`, `404`, `409` |

### Project Module (`/api/v1/projects`)
| Method | Path | Description | Status Codes |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/projects` | Create project | `201`, `400`, `404`, `409` |
| `GET` | `/api/v1/projects` | List all projects | `200` |
| `GET` | `/api/v1/projects/{id}` | Retrieve project by ID | `200`, `404` |
| `GET` | `/api/v1/projects/search?skill=...` | Search projects by tech stack skill (case-insensitive) | `200`, `400` |
| `GET` | `/api/v1/projects/developers/{id}` | Retrieve distinct projects owned by or including a developer | `200`, `404` |
| `PUT` | `/api/v1/projects/{id}` | Full update of project | `200`, `400`, `404`, `409` |
| `PATCH` | `/api/v1/projects/{id}` | Partial update of project | `200`, `400`, `404`, `409` |

---

## 3. Request / Response DTO Descriptions

### PUT vs PATCH Behavior
- **PUT** (`UpdateDeveloperRequestDTO`, `UpdateProjectRequestDTO`): Replaces all mutable fields. Required fields must be supplied; optional nullable fields (`githubUrl`, `linkedInUrl`) set to `null` or omitted are cleared, and `null` or `[]` collection IDs clear existing associations. `id` and `createdAt` remain server-controlled.
- **PATCH** (`PatchDeveloperRequestDTO`, `PatchProjectRequestDTO`): Updates only supplied fields. Both omitted fields and explicit JSON `null` values leave existing field values unchanged (preventing accidental nulls on non-null columns). Supplying an empty array `[]` for `skillIds`, `techStackIds`, or `members` explicitly clears that collection.

### Developer DTOs
- **Create / Update Request (`CreateDeveloperRequestDTO` / `UpdateDeveloperRequestDTO`)**:
  - `name` (`String`, required, 2–100 chars)
  - `email` (`String`, required, valid email, unique)
  - `phoneNumber` (`String`, required, E.164 format e.g. `+919876543210`, unique)
  - `bio` (`String`, required, max 2000 chars)
  - `githubUrl` (`String`, optional valid URL)
  - `linkedInUrl` (`String`, optional valid URL)
  - `yearsOfExperience` (`Double`, required, `0`–`60`)
  - `skillIds` (`List<Long>`, optional list of `Skill` IDs resolved via `SkillRepository`)
- **Patch Request (`PatchDeveloperRequestDTO`)**: All fields above are optional; non-null strings must satisfy format/non-blank rules.
- **Response (`DeveloperResponseDTO`)**:
  - `id`, `name`, `email`, `bio`, `yearsOfExperience`, `githubUrl`, `linkedinUrl`, `skills` (`List<String>` sorted skill names), `activeProjectCount` (`int`), `createdAt`, `updatedAt`.

### Project DTOs
- **Create / Update Request (`CreateProjectRequestDTO` / `UpdateProjectRequestDTO`)**:
  - `projectTitle` (`String`, required, 2–150 chars, unique per owner)
  - `description` (`String`, required, max 2000 chars)
  - `ownerId` (`Long`, required `Developer` ID)
  - `githubUrl` (`String`, optional valid URL)
  - `techStackIds` (`List<Long>`, optional list of `Skill` IDs)
  - `members` (`List<ProjectMemberRequestDTO>`, optional list of `{ "developerId": Long, "role": "OWNER|ADMIN|MENTOR|CONTRIBUTOR" }`; on create, omitting `members` defaults to adding the owner as `OWNER`)
- **Patch Request (`PatchProjectRequestDTO`)**: All fields above are optional.
- **Response (`ProjectResponseDTO`)**:
  - `id`, `projectTitle`, `description`, `githubUrl`, `owner` (`DeveloperSummaryDTO`: `{ id, name, email }`), `techStack` (`List<String>` sorted skill names), `members` (`List<ProjectMemberResponseDTO>`: `{ developerId, developerName, role, joinedAt }`), `createdAt`.

---

## 4. Postman Collection & Verification Checks

- **Postman Collection:** [DevConnect.postman_collection.json](./DevConnect.postman_collection.json) contains requests for every Developer and Project endpoint, matching/nonmatching skill searches, unknown ID checks, conflict cases, PUT, and PATCH.
- **Automated Integration Tests:** Ran `.\mvnw.cmd test` — all 3 tests in `DevConnectApiIntegrationTest` and `DevConnectApplicationTests` passed (`Tests run: 3, Failures: 0, Errors: 0, Skipped: 0`) against H2 in PostgreSQL compatibility mode, verifying:
  - Developer & Project create, get by ID, list all, PUT, PATCH (untouched & explicit `null` fields unchanged)
  - Case-insensitive matching & nonmatching skill searches
  - `GET /api/v1/projects/developers/{id}` for both owners and members, plus `404` for unknown developer ID
  - Duplicate conflict (`409`), validation (`400`), and missing resource (`404`) handling
  - DTO serialization without recursive entity graphs or unintended fields (`phoneNumber` / entity collections)
- **Restart Persistence Check:** Packaged and started `DevConnect-0.0.1-SNAPSHOT.jar` with `--spring.profiles.active=local`, created and patched a Developer and Project via HTTP, stopped the process, restarted it, and confirmed the persisted records were returned on `GET /api/v1/developers`, `GET /api/v1/projects/developers/{id}`, and `GET /api/v1/developers/search?skill=java`.
- **Environment Note:** PostgreSQL was not installed on the local development machine, so runtime verification used H2 in `MODE=PostgreSQL` (`test` and `local` profiles). Configure `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` when running against PostgreSQL.

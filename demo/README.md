# Midnight Munchies: SOEN 343 Route A

## Repository survey (before deployment changes)

- Current branch: `main`; `origin/HEAD` also points at `main`. The implemented application is present.
- `frontend/`: React 19, Vite 8, npm with its own tracked `package-lock.json`;
  `index.html` loads `src/ui/dash/main.jsx`. The existing multistage Dockerfile
  builds `dist/` and serves it with nginx on port 80.
- `backend/`: Spring Boot 4.1.1, Java 21, Maven wrapper 3.10.0;
  entry point `com.midnightmunchies.application.BackendApplication`, HTTP port 8080.
  Its existing Dockerfile builds a jar and runs it as an unprivileged user.
- Two independently running services are required: frontend/nginx (public) and
  backend (private). No worker or database process is required in memory mode.
- `CatalogConfiguration` selects the existing memory repositories by default.
  `DemoCatalog` seeds two restaurants and four menu items using fixed IDs;
  `AuthService` seeds the four demo accounts. In-memory records are recreated on
  startup; no hosted schema or migrations are required for this mode.
- Only the ready-order dispatch queue and its order snapshots persist, via
  `DispatchQueueService` and `DLV_DISPATCH_QUEUE_FILE`. Other simulator state
  and sessions are intentionally lost when the backend restarts.
- Optional services: Supabase REST catalog when explicitly selected, and Google
  Maps when a browser key is supplied. The existing SVG map works without a key.
  Billing is simulated; there is no required payment, email, or other external key.
- Existing local setup: root `docker-compose.yml`, per-service Dockerfiles and
  `.dockerignore` files, `frontend/nginx.conf`, and README instructions for Maven
  and Vite. Initially, API calls default to `http://localhost:8080`, nginx serves
  only static content, and controllers allow the localhost development origin.
- Docker is unavailable on this machine. Image builds, container rehearsal and
  nginx runtime checks must be completed by GitHub Actions/the team.

## Deployment

`demo/compose.yaml` runs exactly two services. `frontend` is nginx on port 80,
serving the production Vite build and proxying `/api/` unchanged to
`backend:8080`. `backend` listens on all interfaces, trusts the platform's
forwarded headers, and runs with `CATALOG_MODE=memory`. The nginx Host header
retains local ports; edge forwarded protocol/host/port headers are preserved.
The backend's CORS allowlist is empty in the demo, allowing same-origin requests
and rejecting other browser origins. Local development retains its explicit
localhost default, and Vite now proxies `/api` so no API URL setting is needed.

The frontend waits for the backend's TCP healthcheck. nginx has its own HTTP
healthcheck. The JVM uses `-XX:MaxRAMPercentage=50`. The only volume,
`backend-data:/app/data`, preserves the existing dispatch queue behavior.
No database, worker, credentials, `.env`, or hosted service is needed.

The workflow is based on the official agent kit, with optional Google Maps
browser-key forwarding added for the frontend build:
`SERVICES: "backend frontend"`, `COMPOSE_FILE: demo/compose.yaml`. Each folder
is its own build context, and images are built for `linux/amd64`.

### Demo logins

These are public, disposable simulator accounts, not real credentials.

| Role | Username | Demo password |
|---|---|---|
| Customer | `customer@example.com` | `password` |
| Restaurant staff (Bobs Burgers) | `restaurant@example.com` | `password` |
| Courier | `courier@example.com` | `password` |
| Platform operator | `operator@example.com` | `password` |

For a repeatable demo, log in as operator and use **Reset simulator**, then
**Confirm reset**. In-memory accounts, menus, orders, reviews, billing and
sessions retain the application's existing lifetime/reset behavior. Only ready
order queue snapshots survive a backend restart. No new persistence is added.

### Secrets and optional services

Tracked-file scans found no real `.env` files or common credential patterns.
No real secret was found in the tracked source/deployment files; none requires
rotation based on this inspection. This is a working-tree scan, not a guarantee
about every historical commit or future addition.

There is an ignored local `frontend/.env` containing populated Supabase/Maps
settings. Its contents were not copied into deployment files. Both Dockerfiles
use explicit build input paths; the frontend no longer copies the entire
context, and both `.dockerignore` files exclude environment files. Neither
image receives the local `.env`, existing build output, or persisted user data.
The final local frontend build was rebuilt with explicitly empty Node environment
values and scanned for localhost API URLs and credential patterns.

- Supabase URL/key: absent; the existing memory catalog serves the implemented
  simulator use cases. The optional hosted catalog integration is not enabled.
- Google Maps browser key/map ID: empty by default; without a key Google's
  basemap is disabled and the existing SVG map remains available, including
  simulator markers. The workflow reads the optional GitHub Actions repository
  secret `VITE_GOOGLE_MAPS_API_KEY` and forwards it only to the frontend build.
  This browser key is public in the resulting bundle: restrict it by HTTP
  referrer and never supply a server secret as a build argument.
- No real payments or email credentials are needed; billing remains simulated.
- The workflow refers to GitHub's ephemeral `secrets.GITHUB_TOKEN`; it does not
  contain a token value and needs no team-provided publishing credential.

## Files created or modified

Paths below are relative to the repository root. Existing agent-kit files
(`AGENTS.md`, `CLAUDE.md`, `demo-platform/`) were read and left unchanged.

| File | Change and reason |
|---|---|
| `demo/compose.yaml` | Added images-only platform stack, public entry, healthchecks, dependency, memory-mode defaults and named queue volume. |
| `demo/rehearse.yaml` | Added local-only public port override; do not submit it. |
| `demo/README.md` | Added pre-change survey, deployment report, results and manual steps. |
| `.github/workflows/publish-demo-images.yml` | Based on official workflow; `SERVICES` is `backend frontend`, with optional Maps browser-key forwarding only to the frontend build. |
| `backend/Dockerfile` | Invoke Maven wrapper with `sh` in both build steps; retain Java 21 and non-root runtime. |
| `backend/.dockerignore` | Exclude `.env` and `.env.*` from the build context. |
| `.gitattributes` | Enforce LF for the actual `backend/mvnw` path on Windows checkouts. |
| `frontend/Dockerfile` | Empty API URL default; copy explicit build inputs so local env files cannot enter the image. |
| `frontend/nginx.conf` | Proxy `/api/` using Docker DNS, preserve Host/forwarded headers, retain SPA fallback. |
| `frontend/src/api.js` | Use same-origin requests by default instead of browser localhost. |
| `frontend/src/api.test.js` | Existing assertions now check relative API URLs directly. |
| `frontend/vite.config.js` | Proxy `/api` to the backend during normal laptop development. |
| `.env.example` | Document empty same-origin API default and optional explicit CORS allowlist. |
| `frontend/.env.example` | Document empty API default and Vite proxy behavior. |
| `docker-compose.yml` | Keep local builds/ports; align proxy URL, forwarding, CORS defaults, healthchecks and healthy dependency with the demo. |
| `README.md` | Update local API/container instructions and link this Route A report. |
| `backend/src/test/java/com/midnightmunchies/application/reg/DemoProxyIntegrationTests.java` | Add HTTPS forwarding/session/catalog, nondefault local port and hostile-origin regression checks. |

Each controller below changes only the `origins` annotation value to
`${APP_CORS_ALLOWED_ORIGINS:http://localhost:5173}`. This retains explicit local
development compatibility while allowing the demo's empty cross-origin allowlist.
Authentication, authorization, endpoints and business logic are unchanged.

| File under `backend/src/main/java/com/midnightmunchies/` | Reason |
|---|---|
| `application/dash/DashController.java` | Configurable CORS origin. |
| `application/dash/ResetController.java` | Configurable CORS origin. |
| `application/dlv/CourierController.java` | Configurable CORS origin. |
| `application/dlv/DeliveryAssignmentController.java` | Configurable CORS origin. |
| `application/dlv/DeliveryController.java` | Configurable CORS origin. |
| `application/dlv/DutyController.java` | Configurable CORS origin. |
| `application/dlv/PickupController.java` | Configurable CORS origin. |
| `application/ord/OrdController.java` | Configurable CORS origin. |
| `application/prc/BillingController.java` | Configurable CORS origin. |
| `application/prc/OrderHistoryController.java` | Configurable CORS origin. |
| `application/prc/RefundController.java` | Configurable CORS origin. |
| `application/reg/AuthController.java` | Configurable CORS origin. |
| `application/rvw/ReviewController.java` | Configurable CORS origin. |

Validation logs, temporary parser/tools, and isolated baseline copies are under
ignored `backend/target/`; generated frontend output is under ignored
`frontend/dist/`. They are not deployment inputs and should not be committed.

## Validation

Local tools: Java 21 and Node 24. Docker's frontend build uses Node 22; that Linux
build has now passed on GitHub Actions. No Docker software was installed locally.

| Check | Result |
|---|---|
| `npm ci --no-audit --no-fund` | Passed; lockfile unchanged. |
| `npm run lint` | Passed with four existing React effect warnings. |
| `npm run test` | 372 passed, 33 failed across 405 tests. An isolated unchanged-HEAD baseline reproduced the same failure headings and counts. Existing mocks omit `courierReviews`/other APIs or target the wrong API module; a review test also has an assertion failure. No unrelated fixtures were changed. |
| API request tests within frontend suite | All 31 passed with relative request URLs. |
| `npm run build` / Vite production build | Passed. Repeated via Vite's build API with explicitly empty Node environment values because this PowerShell removes empty environment variables, allowing Vite to read ignored local values otherwise. Final bundle scan passed. |
| `mvnw.cmd -B verify` | 845 tests: 843 passed, 2 errors, no assertion failures. Both errors are in the unchanged `ReviewControllerTests` fixture, which inserts `Review diner` repeatedly without clearing the repository. An isolated unchanged-HEAD run of that test class reproduced both errors (one passed, two errors). |
| New `DemoProxyIntegrationTests` | All three passed, including rejection of another demo origin. |
| `mvnw.cmd -B -DskipTests package` | Passed; executable Spring Boot jar produced, matching the Dockerfile packaging step. |
| Native packaged jar without credentials | Started successfully; real HTTP POST login and GET session/catalog succeeded for all four demo roles. Operator reset twice restored the seeded catalog. HTTPS forwarded-header POST succeeded; another origin received HTTP 403. This was a direct jar smoke test, not a container/nginx rehearsal. |
| YAML/static checks | Parsed compose files/workflow with duplicate-key rejection; checked platform key allowlist, image references, explicit values, healthchecks, dependency graph, volume declaration, `x-demo`, context inputs and nginx forwarding/SPA configuration. The initial workflow matched the official example byte-for-byte; optional Maps browser-key forwarding was subsequently added. Both workflow shell steps are checked with `bash -n` before publishing. |
| Secret/build input checks | No tracked real env files or common credential patterns; Docker input files are tracked or newly created/unignored files awaiting the team's manual commit. Final bundle has no localhost API URL or common credential-pattern match. |
| `git diff --check` | Passed. |
| GitHub Actions image builds/publication | Passed for both services with `docker buildx build --platform linux/amd64 --push`. [Successful run](https://github.com/andreww-phillips/Midnight_Munchies_HM/actions/runs/46463531511), source commit `096b4b2484819949bc2c31e268bd8bf6b903ee8f`. The compose file now pins these published images. |
| Maps repository secret | Verified that `VITE_GOOGLE_MAPS_API_KEY` exists by reading GitHub secret metadata only. Its value and Google Cloud referrer/API restrictions were not inspected; browser runtime remains unverified. |

Sandbox restrictions initially blocked Maven cache locks and npm build/test
subprocesses. Those checks were rerun with the required permissions. Their
initial sandbox errors are not reported as application build failures.

Local Docker image builds, `docker compose config`, nginx `-t`, container
DNS/healthcheck execution, volume permissions/persistence, published image pulls,
registry manifest architecture inspection, empty-volume rehearsal and the
official platform checker were not run. GitHub Actions did build and publish
both images for `linux/amd64` successfully. Static policy checks are not a
substitute for the platform checker.

## Remaining manual steps (team)

The team authorized the commit/push and automatic GitHub publication after the
initial local preparation. Deployment commit `096b4b2` is pushed to `main`, both
image builds/publications passed, and `demo/compose.yaml` now pins those image
tags. Local agent-kit input files remain untouched. Package visibility changes
and platform submissions remain manual team actions.

1. Review the two baseline test-suite problems documented above and verify that
   the Maps browser key is restricted to Maps JavaScript API and the demo domain.
2. Make each GHCR package public yourself, or provide a separate expiring
   read-only `read:packages` registry token on the platform. Do not use the
   workflow's ephemeral token for platform pulls.
3. On a Docker-equipped machine, rehearse with the published images and a fresh
   named volume. Use a disposable Compose project so existing local data is safe:

   ```bash
   docker compose -p midnight-demo-rehearsal -f demo/compose.yaml -f demo/rehearse.yaml config
   docker compose -p midnight-demo-rehearsal -f demo/compose.yaml -f demo/rehearse.yaml up -d --wait
   ```

   Open `http://localhost:8080/`. Confirm the page loads, log in with each role,
   exercise an order through acceptance, preparation, courier pickup/delivery,
   and check history/reviews/refunds and operator reset. This verifies GET and
   POST through nginx, sessions, and the existing implemented use cases.
   For another empty-volume run, stop and delete only this disposable project's
   data, then repeat `up`:

   ```bash
   docker compose -p midnight-demo-rehearsal -f demo/compose.yaml -f demo/rehearse.yaml down -v
   ```

4. Paste only `demo/compose.yaml` (with real published image tags) into the
   platform's **Check compose file** page. Resolve any reported errors, then
   submit/deploy yourself. Check a login/write request through the actual HTTPS
   demo address. Submit neither the root local compose file nor `rehearse.yaml`.

Equivalent local build commands, not run locally because Docker is unavailable
(both service images were instead built and published by GitHub Actions):

```bash
docker build --platform linux/amd64 -t check/backend backend
docker build --platform linux/amd64 -t check/frontend frontend
```

## Required final checklist

- `demo/compose.yaml` created: **done** (both images pinned to the successfully published `096b4b2` source SHA).
- `.github/workflows/publish-demo-images.yml` created with `SERVICES` set to the service folders: **done** (`SERVICES: "backend frontend"`).
- A `Dockerfile` in each service folder: **done** (`backend/`, `frontend/`; updated existing Dockerfiles).
- Each `docker build --platform linux/amd64` run: **not done** (Docker is not installed):
  - `docker build --platform linux/amd64 -t check/backend backend`: **not done**; not run because Docker is unavailable.
  - `docker build --platform linux/amd64 -t check/frontend frontend`: **not done**; not run because Docker is unavailable.
- No secrets committed: **done** (no real credentials found in deployment source or the key-free validation bundle; ignored local env excluded from image inputs; no rotation identified; an optional restricted Maps browser key is public in any image built with it).
- What you could not verify: **not done** for local Docker builds/config, nginx runtime, container DNS/healthchecks/volume permissions and persistence, registry pulls/manifest inspection, empty-volume rehearsal, Maps browser runtime/restrictions, and official platform validation/deployment. Cloud image builds/publication passed. Full test suites are not green due to the baseline failures documented above.

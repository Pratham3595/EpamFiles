# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

---

## Modules

| Module | Stack | Port |
|---|---|---|
| `api-handler/` | Spring Boot 3.0.3, Java 17, Maven | 8080 |
| `autotests-backend/` | Java 17, Selenium 4.21, Cucumber 7.15, TestNG 7.10, Allure 2.25 | — |
| `travel-agency-frontend/` | React + Vite | 5173 |

---

## Build & Run Commands

### api-handler (Spring Boot)

```bash
cd api-handler
mvn clean package -DskipTests     # build
mvn spring-boot:run               # run on port 8080
mvn test                          # run unit tests
```

Swagger UI: `http://localhost:8080/swagger-ui/index.html`  
API contract (source of truth): `api-handler/src/main/resources/static/openapi.json`

### autotests-backend (BDD Test Suite)

All commands run from `autotests-backend/`:

```bash
mvn clean test                                          # run all tests
mvn clean test -Dcucumber.filter.tags="@smoke"          # run by tag
mvn clean test -Dcucumber.filter.tags="@smoke and @ui"  # combine tags
mvn clean test -Denv=qa                                 # target env (dev|qa)
mvn clean test -Dbrowser=firefox -Dheadless=true        # browser overrides
mvn allure:serve                                        # open Allure report
make e2e                                                # install + test (via Makefile)
```

Tags: `@ui` (all UI), `@smoke` (critical path), `@regression` (all)  
Allure results: `target/allure-results/`  
Surefire reports: `target/surefire-reports/`

### travel-agency-frontend (React)

```bash
cd travel-agency-frontend
npm install
npm run dev     # dev server on port 5173
npm run build
npm run lint
```

---

## api-handler Architecture

- **Persistence:** `ConcurrentHashMap` only — no JPA, Hibernate, Spring Data, or H2
- **Imports:** Always `jakarta.*` — never `javax.*`
- **Repository seeding:** Repositories are seeded from the OpenAPI `examples` field in their constructors — data comes from the spec, not hardcoded values
- **Layer rules:**
  - `controller/` → HTTP mapping only; calls service interfaces, never repositories or mappers directly
  - `service/` → all business logic; calls repository + mapper
  - `repository/` → storage only
  - `mapper/` → DTO ↔ Entity conversion only, no external dependencies

Full detail: `api-handler/CLAUDE.md`

---

## autotests-backend Architecture

### Configuration

`ConfigManager` loads `src/test/resources/config/{env}.properties` (default: `dev`). Override any key via system property: `-Dbase.url=http://...`. Keys: `base.url`, `browser`, `headless`.

### WebDriver

`WebDriverFactory` manages a `ThreadLocal<WebDriver>`. Call `WebDriverFactory.createDriver()` in `@BeforeSuite`, `WebDriverFactory.quitDriver()` in `@AfterSuite`. Use `WebDriverFactory.getDriver()` in page objects and step definitions.

### BasePage

All Page Objects extend `BasePage`. It initialises `PageFactory`, holds a `WebDriverWait` (20s), and exposes `click()`, `type()`, `getText()`, `waitForUrl()`, `isElementVisible()`. Never call `driver.findElement()` directly in step definitions — always go through a Page Object method.

### ScenarioContext

Thread-safe key-value store (`ThreadLocal<Map>`) for sharing state between step definitions within a scenario. Use `ScenarioContext.set(key, value)` / `ScenarioContext.get(key)` / `ScenarioContext.clear()` in `@After` hooks.

### Test data

JSON files in `src/test/resources/testdata/` loaded via `TestDataLoader`.

### Generated artefact locations

| Artefact | Path |
|---|---|
| Feature files | `src/test/resources/features/ui/` |
| Page Objects | `src/main/java/com/travelagency/tests/ui/pages/` |
| Step Definitions | `src/test/java/com/travelagency/tests/stepdefinitions/` |
| API clients | `src/main/java/com/travelagency/tests/api/clients/` |
| API models | `src/main/java/com/travelagency/tests/api/models/` |

---

## Non-Negotiable Coding Standards (autotests-backend)

- **No `Thread.sleep()`** — use `WebDriverWait` + `ExpectedConditions`
- **No absolute XPath** — `id` → `css` → `data-testid` → relative `xpath`
- **No raw `driver.findElement()`** in step definitions — always via Page Object
- `@FindBy` + `PageFactory.initElements(driver, this)` in every Page Object constructor
- `@Step` on every Page Object public method (Allure)
- `@Epic`, `@Feature`, `@Story` on every Step Definition class (Allure)
- Every scenario tagged `@ui` plus either `@smoke` or `@regression`

---

## API Surface (`/api/v1`)

| Method | Path | Auth | Notes |
|---|---|---|---|
| POST | `/auth/sign-up` | None | Returns role: `CUSTOMER` / `TRAVEL_AGENT` / `ADMIN` |
| POST | `/auth/sign-in` | None | Returns JWT |
| GET | `/tours/destinations` | None | |
| GET | `/tours/available` | None | |
| GET | `/tours/{id}` | None | |
| GET | `/tours/{id}/reviews` | None | |
| POST | `/bookings` | Bearer JWT | |
| GET | `/bookings?userId=` | Bearer JWT | |

---

## Multi-Agent Pipeline

Slash commands drive a multi-agent pipeline. Always start from `orchestrator.agent.md`.

```
orchestrator → framework-agent → test-generation-agent → validation-agent (≥60/100) → execution-agent → fix-agent (max 3 retries)
```

| Command | Purpose |
|---|---|
| `/generate-ui-tests [flow]` | Generate BDD tests for a UI flow |
| `/check-test-coverage` | Analyse coverage gaps (read-only) |
| `/generate-reports` | Run tests + generate Allure report |
| `/update-tests-on-changes` | Detect git changes and update affected tests |

## Folder Permission Boundaries

| Folder | Write? |
|---|---|
| `autotests-backend/` | Yes |
| `UI Agent/memory/` | Yes |
| `api-handler/` | No — API contract is read-only |
| `travel-agency-frontend/` | No — read for locator extraction only |
| `.claude/agents/` | No |
| `.github/` | No |

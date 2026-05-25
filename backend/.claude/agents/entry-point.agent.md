# Travel Agency — Multi-Agent QA System
# Entry Point for Claude Code
# Read this file first. Then read CLAUDE.md at the workspace root.

---

## What This System Does

This is a multi-agent BDD Selenium test automation pipeline for the Travel Agency platform.
Agents are specialised — each does exactly one thing and hands off to the next.

---

## Quick Start with Claude Code

```bash
# Full pipeline — generate, validate, run, fix
claude --file .claude/agents/orchestrator.agent.md

# Or use slash commands (from workspace root)
/generate-ui-tests
/check-test-coverage
/generate-reports
/update-tests-on-changes
```

---

## Agent Registry

| File | Role | Phase |
|------|------|-------|
| `orchestrator.agent.md` | Master — plans, delegates, manages retries | Always |
| `framework-agent.agent.md` | Reads pom.xml, runner, existing tests, frontend locators | 1 |
| `test-generation-agent.agent.md` | Generates Feature files, Page Objects, Step Definitions | 2 |
| `validation-agent.agent.md` | Code quality gate — scores 0–100 | 3 |
| `execution-agent.agent.md` | Runs `mvn clean test`, parses results | 4 |
| `fix-agent.agent.md` | Self-heals locators and compilation errors | 5 |
| `git-agent.agent.md` | Detects changed files, identifies impacted tests | Phase 2 |
| `report-agent.agent.md` | Allure report analysis and AI summaries | Phase 2 |
| `figma-agent.agent.md` | Extracts UI components from Figma via MCP | Phase 2 |
| `memory-agent.agent.md` | Persists locator history, proven flows, flaky records | Phase 3 |

---

## Pipeline Order

```
User Task
    ↓
orchestrator.agent.md          ← START HERE
    ↓
framework-agent.agent.md       ← reads pom.xml + frontend source
    ↓
test-generation-agent.agent.md ← generates all 3 artefacts
    ↓
validation-agent.agent.md      ← score must be ≥ 60 to proceed
    ↓
execution-agent.agent.md       ← mvn clean test
    ↓ (on failures)
fix-agent.agent.md             ← max 3 retries, loops back to execution
```

---

## Key Paths

```
autotests-backend/
├── pom.xml                                    ← framework versions
├── testng.xml
└── src/
    ├── main/java/com/travelagency/tests/ui/
    │   ├── base/                              ← BasePage, DriverFactory, ScenarioContext, Hooks
    │   └── pages/                             ← Page Object classes
    └── test/
        ├── java/com/travelagency/tests/
        │   ├── runner/CucumberRunner.java
        │   └── stepdefinitions/
        └── resources/
            ├── features/ui/                   ← UI Gherkin files
            ├── features/e2e/                  ← End-to-end Gherkin files
            ├── features/api/                  ← API Gherkin files
            └── config/dev.properties

travel-agency-frontend/src/
├── components/Login.jsx
├── components/Signup.jsx
├── components/Navbar.jsx
├── components/bookings/BookingFormModal.jsx
├── pages/AllToursPage.jsx
├── pages/MyBookingsPage.jsx
└── pages/TourDetailPage.jsx
```

---

## Non-Negotiable Coding Standards

1. **NEVER** `Thread.sleep()` — always `WebDriverWait` + `ExpectedConditions`
2. **NEVER** absolute XPath `/html/body/div[1]/...`
3. **NEVER** raw `driver.findElement()` inside Step Definitions
4. **ALWAYS** `@Step` on every Page Object public method
5. **ALWAYS** `@Epic`, `@Feature`, `@Story` on Step Definition classes
6. **ALWAYS** `PageFactory.initElements(driver, this)` in every Page Object constructor
7. Locator priority: `id` → `css` → `data-testid` → readable relative `xpath`
8. Every scenario tagged `@ui` plus `@smoke` or `@regression`


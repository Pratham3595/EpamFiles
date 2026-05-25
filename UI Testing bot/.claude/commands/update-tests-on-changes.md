# /update-tests-on-changes
# Claude Code custom command
# Usage: /update-tests-on-changes
# Example: /update-tests-on-changes

Read `.claude/agents/orchestrator.agent.md` and `.claude/agents/git-agent.agent.md` now.

## Task

Detect what has changed in the codebase since the last commit and update or generate tests accordingly.

## Pipeline

### 1. Detect Changes (git-agent)

Read `.claude/agents/git-agent.agent.md`.

Run:
```bash
git diff HEAD~1 HEAD --name-only
```

Classify every changed file:
- `travel-agency-frontend/src/**` -> UI locators may have changed, tests may need updating
- `api-handler/src/**` -> API contract may have changed, API/E2E tests may need updating
- `autotests-backend/src/**` -> Existing tests changed (no action needed, just report)

### 2. Read Frontend for Locator Changes

For every changed `travel-agency-frontend/src/**` file, read the current version:
- `travel-agency-frontend/src/components/Login.jsx`
- `travel-agency-frontend/src/components/Signup.jsx`
- `travel-agency-frontend/src/components/Navbar.jsx`
- `travel-agency-frontend/src/components/bookings/BookingFormModal.jsx`
- `travel-agency-frontend/src/pages/AllToursPage.jsx`
- `travel-agency-frontend/src/pages/MyBookingsPage.jsx`
- `travel-agency-frontend/src/pages/TourDetailPage.jsx`

Compare current `id=`, `data-testid=`, `name=` attributes against `UI Agent/memory/locator-history.json`.

### 3. Classify Required Actions

| Change Type | Action |
|---|---|
| `id=` renamed in JSX | Update `@FindBy` in affected Page Object (`fix-agent`) |
| New form field added | Generate new `@FindBy` + new step + update feature file |
| Entire new page added | Full generation via `test-generation-agent` |
| API endpoint added | Generate API feature file in `features/api/` |
| Element removed | Remove `@FindBy`, update step defs, update feature |

### 4. Present Impact Plan

Before making any changes:

```
[IMPACT ANALYSIS]
Changed files detected:
  travel-agency-frontend/src/components/Login.jsx

Impact:
  MODIFY  autotests-backend/src/main/java/.../LoginPage.java
    Reason: id="email" renamed to id="user-email" in Login.jsx

  No new tests needed.

Approve changes? (yes/no)
```

**Wait for "yes" before proceeding.**

### 5. Apply Updates

- For locator updates: `fix-agent` applies minimum targeted changes
- For new tests: `test-generation-agent` generates new artefacts
- For each change: produce a Generation Report per `.claude/HOOKS.md`

### 6. Validate and Run

After updates:
- `validation-agent` scores updated files
- `execution-agent` runs `mvn clean test -Dcucumber.filter.tags="@regression"`
- `fix-agent` handles any new failures (max 3 retries)

### 7. Update Memory

`memory-agent` updates `UI Agent/memory/locator-history.json` with new stable locators.

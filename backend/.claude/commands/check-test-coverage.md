# /check-test-coverage
# Claude Code custom command
# Usage: /check-test-coverage
# Example: /check-test-coverage

Read `.claude/agents/orchestrator.agent.md` and `.claude/agents/framework-agent.agent.md` now.

## Task

Analyse the current state of test coverage across all known UI flows and produce a coverage gap report.

## Steps

### 1. Read Framework State

Run `framework-agent`:
- Read all files in `autotests-backend/src/test/resources/features/` (all subdirectories)
- Read all files in `autotests-backend/src/main/java/com/travelagency/tests/ui/pages/`
- Read all files in `autotests-backend/src/test/java/com/travelagency/tests/stepdefinitions/`
- Read `autotests-backend/src/test/java/com/travelagency/tests/runner/CucumberRunner.java`

### 2. Read Frontend to Find All Testable Flows

Read these files to enumerate ALL user-facing interactions:
- `travel-agency-frontend/src/components/Login.jsx`
- `travel-agency-frontend/src/components/Signup.jsx`
- `travel-agency-frontend/src/components/Navbar.jsx`
- `travel-agency-frontend/src/components/bookings/BookingFormModal.jsx`
- `travel-agency-frontend/src/pages/AllToursPage.jsx`
- `travel-agency-frontend/src/pages/MyBookingsPage.jsx`
- `travel-agency-frontend/src/pages/TourDetailPage.jsx`

For each component, list every distinct user action (click, form submit, navigation, filter, etc.).

### 3. Check Surefire/Allure Results (if available)

If test results exist at `autotests-backend/target/surefire-reports/`, read them.
Extract: which scenarios passed, which failed, which were skipped.

### 4. Produce Coverage Report

Output this Markdown report:

```markdown
## Test Coverage Report -- [date]

### UI Flows Covered

| Flow | Feature File | Page Object | Step Defs | Status |
|---|---|---|---|---|
| User Login | user-login.feature | LoginPage.java | LoginSteps.java | COVERED |
| User Registration | user-registration.feature | RegistrationPage.java | RegistrationSteps.java | COVERED |
| Tours Browsing | ? | ? | ? | MISSING |

### Coverage Summary

- Total known flows  : [N]
- Covered flows      : [N]
- Missing flows      : [N]
- Coverage %         : [N]%

### Missing Test Artefacts

| Flow | Missing |
|---|---|
| [flow name] | Feature file, Page Object, Step Definitions |

### Stub Steps (TODO)

| Step Definition | File | Line |
|---|---|---|
| [step text] | LoginSteps.java | 42 |

### Recommendation

Run `/generate-ui-tests [flow name]` for each missing flow above.
```

## No file writes — this is a read-only analysis command.

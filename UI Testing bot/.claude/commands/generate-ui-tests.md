# /generate-ui-tests
# Claude Code custom command
# Usage: /generate-ui-tests [feature name or page]
# Example: /generate-ui-tests login
# Example: /generate-ui-tests "booking flow"

Read `.claude/agents/orchestrator.agent.md` now and follow its instructions.

## Task

Generate complete BDD Selenium test artefacts for: **$ARGUMENTS**

If `$ARGUMENTS` is empty, generate tests for ALL known UI flows:
- User Login
- User Registration
- Tour Browsing and Filtering
- Tour Detail View
- Booking Creation
- My Bookings View

## Pipeline to Execute

Run agents in this exact order:

### 1. framework-agent
Read `.claude/agents/framework-agent.agent.md`.
- Read `autotests-backend/pom.xml`, `testng.xml`, all existing page objects, all existing feature files
- Read these frontend source files for locators:
  - `travel-agency-frontend/src/components/Login.jsx`
  - `travel-agency-frontend/src/components/Signup.jsx`
  - `travel-agency-frontend/src/components/Navbar.jsx`
  - `travel-agency-frontend/src/components/bookings/BookingFormModal.jsx`
  - `travel-agency-frontend/src/pages/AllToursPage.jsx`
  - `travel-agency-frontend/src/pages/MyBookingsPage.jsx`
  - `travel-agency-frontend/src/pages/TourDetailPage.jsx`
- Output: `frameworkInfo` JSON with all versions, paths, and `frontendLocators`

### 2. test-generation-agent
Read `.claude/agents/test-generation-agent.agent.md`.
- Use `frameworkInfo.frontendLocators` for all `@FindBy` values
- Generate Feature file, Page Object, and Step Definitions for the requested flow
- **Before writing any file**: list all files and ask "Approve? (yes/no)"
- **After approval**: write files, then produce a Generation Report

### 3. validation-agent
Read `.claude/agents/validation-agent.agent.md`.
- Score all generated files
- If score < 60: report errors, route back to step 2 (max 2 retries)
- Output: `validationResult` JSON

### 4. execution-agent
Read `.claude/agents/execution-agent.agent.md`.
- Run: `cd autotests-backend && mvn clean test -Dcucumber.filter.tags="@smoke" -Dbrowser=chrome -Dheadless=true`
- Parse results
- If failures: route to fix-agent (max 3 retries)

### 5. fix-agent (if needed)
Read `.claude/agents/fix-agent.agent.md`.
- Fix locators by reading the React source file for the failing page
- Apply minimum targeted fix, produce a fix report
- Signal orchestrator to re-run execution-agent

## Completion

Follow `before_file_write`, `after_file_write`, and `pipeline_complete` hooks from `.claude/HOOKS.md`.

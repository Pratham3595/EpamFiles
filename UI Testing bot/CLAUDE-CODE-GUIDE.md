# Claude Code — Travel Agency QA System
# Complete User Guide
# Read this before using any agent, command, or workflow in this workspace.

---

## What Is This?

This workspace contains a **multi-agent BDD Selenium test automation system** for the Travel Agency platform.

You use **Claude Code** (the CLI — `claude`) to run agents that automatically:
- Analyse your Java + Cucumber + Selenium test framework
- Read your React frontend source to extract real locators
- Generate complete BDD test artefacts (Feature files, Page Objects, Step Definitions)
- Validate generated code quality
- Run the tests via Maven
- Fix failures automatically
- Generate Allure reports with AI summaries

---

## Prerequisites

```bash
# Install Claude Code CLI
npm install -g @anthropic-ai/claude-code

# Verify Java 17
java -version

# Verify Maven
mvn -version

# Verify Node (for Claude Code)
node -version
```

---

## Getting Started

### 1. Open the workspace root

```bash
cd "c:\Users\PrathamGoswami\Desktop\Practice Project"
```

### 2. Start Claude Code

```bash
codemie-claude
```

Claude Code will auto-load `CLAUDE.md` and the `.claude/agents/` definitions.

### 3. Initialise the session

Type:
```
/init
```

Claude Code will:
1. Read `CLAUDE.md` — the master context
2. Confirm all agent files are readable
3. Confirm permission boundaries (what it can and cannot write)
4. Report what it found and await your first instruction

---

## Slash Commands

Type `/` in the Claude Code chat to see all available commands.

### `/generate-ui-tests [page or flow name]`

**What it does:** Generates complete BDD test artefacts for the specified UI flow.

**Examples:**
```
/generate-ui-tests login
/generate-ui-tests "user registration"
/generate-ui-tests "booking flow"
/generate-ui-tests          ← generates tests for ALL known flows
```

**What happens:**
1. Framework Agent reads your test framework + React frontend source
2. Test Generation Agent generates Feature file + Page Object + Step Definitions
3. Asks for your approval before writing any file
4. After approval: writes files and produces a Generation Report
5. Validation Agent scores the code (must be >= 60 to proceed)
6. Execution Agent runs `mvn clean test` in headless Chrome
7. Fix Agent heals any broken locators (max 3 retries)

---

### `/check-test-coverage`

**What it does:** Analyses what UI flows are covered and what is missing.

**Example:**
```
/check-test-coverage
```

**What happens:**
- Reads all existing feature files, page objects, step definitions
- Reads all React component files to enumerate every testable action
- Produces a coverage gap table with percentages
- Lists all TODO stubs in step definitions
- Recommends which flows to generate next

**No files are written — read-only analysis.**

---

### `/generate-reports`

**What it does:** Runs the full test suite and generates an Allure HTML report with AI summary.

**Example:**
```
/generate-reports
```

**What happens:**
1. Runs `mvn clean test` against `http://localhost:5173`
2. Runs `mvn allure:report`
3. Reads the Allure JSON results
4. Produces an AI-enhanced summary (passed/failed/flaky/recommendations)
5. Opens path to the generated HTML report

**Requires the frontend to be running at `http://localhost:5173`.**
Start it with:
```bash
cd travel-agency-frontend && npm run dev
```

---

### `/update-tests-on-changes`

**What it does:** Detects what changed in the codebase since the last commit and updates tests accordingly.

**Example:**
```
/update-tests-on-changes
```

**What happens:**
1. Runs `git diff HEAD~1 HEAD --name-only`
2. For changed React components: reads the current JSX to detect renamed/removed/added locators
3. Compares against `UI Agent/memory/locator-history.json`
4. Presents an impact plan and asks for approval
5. Updates `@FindBy` in affected Page Objects
6. Generates new tests for any newly added UI flows
7. Re-runs validation + execution

---

## Running Specific Agents Directly

```bash
# Run the full pipeline (recommended)
claude --file .claude/agents/orchestrator.agent.md

# Run framework analysis only
claude --file .claude/agents/framework-agent.agent.md

# Run test generation only
claude --file .claude/agents/test-generation-agent.agent.md

# Fix failing tests
claude --file .claude/agents/fix-agent.agent.md

# Generate Allure report summary
claude --file .claude/agents/report-agent.agent.md

# Analyse git diff for test impact
claude --file .claude/agents/git-agent.agent.md
```

---

## Agent Descriptions

| Agent | File | When to Use Directly |
|---|---|---|
| Orchestrator | `orchestrator.agent.md` | Full pipeline or any multi-step task |
| Framework Agent | `framework-agent.agent.md` | Just need framework metadata / locator audit |
| Test Generation | `test-generation-agent.agent.md` | Generate tests when you already have framework info |
| Validation | `validation-agent.agent.md` | Score existing test code without running it |
| Execution | `execution-agent.agent.md` | Just run tests and get results |
| Fix | `fix-agent.agent.md` | Fix known failures without re-generating |
| Git | `git-agent.agent.md` | See what changed and what tests are impacted |
| Report | `report-agent.agent.md` | Analyse existing Allure results |
| Memory | `memory-agent.agent.md` | Read/write locator history and proven flows |
| Figma | `figma-agent.agent.md` | Extract locators from Figma designs (requires API token) |

---

## Approval Gate

**Every agent asks for approval before writing files.** You will see:

```
[PENDING WRITE]
Files to create/modify:
  CREATE  autotests-backend/src/test/resources/features/ui/user-login.feature
  CREATE  autotests-backend/src/main/java/.../LoginPage.java

Reason: Generating Login UI test artefacts.

Approve? (yes/no)
```

Type `yes` to proceed or `no` to cancel and revise.

---

## Generation Reports

After every file write, the agent produces a report:

```
[GENERATION REPORT]
Date      : 2026-05-12
Operation : Generate Login UI tests

Files Changed:
  File                        | Action  | Reason
  ----------------------------|---------|-----------------------------
  features/ui/user-login.feature | Created | BDD scenarios for login
  pages/LoginPage.java        | Created | Page Object for Login.jsx
  stepdefinitions/LoginSteps.java | Created | Step bindings

Design Decisions:
  - id="email" locator from Login.jsx line 124
  - Extended BasePage for WebDriverWait reuse
```

---

## Folder Permissions

These are enforced by `.claude/settings.json`.

| Folder | You Can | Agent Can |
|---|---|---|
| `api-handler/` | Read | Read only — never write |
| `autotests-backend/` | Read + Write | Read + Write |
| `travel-agency-frontend/` | Read | Read only (locator source) |
| `.claude/` | Read | Read only |
| `.github/` | Read | Read only |
| `UI Agent/memory/` | Read + Write | Read + Write |

---

## Running Tests Manually

```bash
cd autotests-backend

# All UI tests
mvn clean test -Dgroups="ui" -Dbrowser=chrome -Dheadless=true

# Smoke tests only
mvn clean test -Dcucumber.filter.tags="@smoke" -Dbrowser=chrome -Dheadless=true

# Full regression
mvn clean test -Dcucumber.filter.tags="@regression" -Dbase.url=http://localhost:5173

# Generate Allure report
mvn allure:report

# Open report
start autotests-backend/target/site/allure-maven-plugin/index.html
```

---

## Common Workflows

### "I want to add tests for a new page"
```
/generate-ui-tests [page name]
```

### "Some tests are failing after a frontend change"
```
/update-tests-on-changes
```

### "I want to see what's covered"
```
/check-test-coverage
```

### "I want a full test report"
```
/generate-reports
```

### "I want to run the whole pipeline from scratch"
```bash
claude --file .claude/agents/orchestrator.agent.md
# Then type: "Full pipeline — generate tests for all UI flows"
```

---

## Key Files Reference

| File | Purpose |
|---|---|
| `CLAUDE.md` | Master context — every agent reads this first |
| `.claude/agents/orchestrator.agent.md` | Pipeline coordinator |
| `.claude/agents/entry-point.agent.md` | System overview and quick start |
| `.claude/HOOKS.md` | Lifecycle notification rules (approval gate, reports) |
| `.claude/settings.json` | Permission boundaries |
| `.claude/commands/` | Slash command definitions |
| `autotests-backend/pom.xml` | Framework dependencies |
| `autotests-backend/testng.xml` | Test runner config |
| `autotests-backend/allure.properties` | Allure config |
| `travel-agency-frontend/src/` | React source — read for locators |
| `UI Agent/memory/locator-history.json` | Proven stable locators |
| `UI Agent/memory/flaky-tests.json` | Known flaky test records |

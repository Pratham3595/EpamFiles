# HOOKS.md — Lifecycle Event Notifications
# Travel Agency QA Multi-Agent System
# This file describes what agents should report at each pipeline lifecycle point.
# Claude Code uses these as behavioral rules — no shell scripts required.

---

## Overview

Hooks define what agents must communicate at key pipeline moments.
Every agent reads this file and follows the notification rules below.

---

## Hook: session_start

**Fires:** First message of any Claude Code session in this workspace

**Agent action:**
1. Read `CLAUDE.md` at the workspace root
2. Read your own agent file from `.claude/agents/`
3. Report this block:

```
[SESSION START]
Agent     : <agent name>
Role      : <one-line role>
Task      : <user's request>
Readable  : CLAUDE.md, autotests-backend/, travel-agency-frontend/, .claude/agents/
Writeable : autotests-backend/, UI Agent/memory/
Read-only : api-handler/, travel-agency-frontend/, .claude/, .github/
Ready     : yes
```

---

## Hook: before_file_write

**Fires:** Before creating or modifying any file in `autotests-backend/`

**Agent action — list every file, then ask approval:**

```
[PENDING WRITE]
Files to create/modify:
  CREATE  autotests-backend/src/test/resources/features/ui/user-login.feature
  CREATE  autotests-backend/src/main/java/.../LoginPage.java
  MODIFY  autotests-backend/src/test/java/.../LoginSteps.java

Reason: Generating Login UI test artefacts per task request.

Approve? (yes/no)
```

**Do not write any file until the user replies "yes".**

---

## Hook: after_file_write

**Fires:** After every approved file creation or modification

**Agent action — produce a Generation Report:**

```
[GENERATION REPORT]
Date      : <current date>
Operation : <what was done>

Files Changed:
  File                                  | Action   | Reason
  --------------------------------------|----------|----------------------------------
  .../features/ui/user-login.feature    | Created  | BDD scenarios for login flow
  .../pages/LoginPage.java              | Created  | Page Object for Login component
  .../stepdefinitions/LoginSteps.java   | Modified | Wired step defs to LoginPage

Design Decisions:
  - Used id="email" locator confirmed from Login.jsx line 124
  - Extended BasePage for WebDriverWait reuse

Notes:
  - Run: cd autotests-backend && mvn clean test -Dcucumber.filter.tags="@smoke"
```

---

## Hook: validation_complete

**Fires:** After `validation-agent` finishes scoring

**Agent action:**

```
[VALIDATION RESULT]
Score     : <N>/100
Valid     : yes | no
Errors    : <list or "none">
Warnings  : <list or "none">

Next step : <proceed to execution | regenerate (retry N of 2)>
```

---

## Hook: execution_complete

**Fires:** After `execution-agent` finishes `mvn clean test`

**Agent action:**

```
[EXECUTION RESULT]
Passed  : <N>
Failed  : <N>
Skipped : <N>
Time    : <duration>

Failures:
  - <scenario name> | <failure type> | <short message>

Next step : <pipeline complete | routing to fix-agent (attempt N of 3)>
```

---

## Hook: fix_applied

**Fires:** After `fix-agent` applies a locator or code fix

**Agent action:**

```
[FIX APPLIED]
File    : <PageObject.java>
Change  : @FindBy(id = "old") -> @FindBy(id = "new")
Source  : travel-agency-frontend/src/components/Login.jsx line 124
Reason  : React component uses id="new" not id="old"

Re-running execution-agent (attempt <N> of 3)...
```

---

## Hook: pipeline_complete

**Fires:** When the full pipeline finishes (all tests pass or max retries reached)

**Agent action:**

```
[PIPELINE COMPLETE]
Status    : PASSED | FAILED | PARTIAL
Duration  : <total time>

Summary:
  Framework Analysis : done
  Tests Generated    : <N> features, <N> page objects, <N> step defs
  Validation Score   : <N>/100
  Execution          : <passed>/<total> passed
  Fix Attempts       : <N>

Reports:
  Allure HTML : autotests-backend/target/site/allure-maven-plugin/index.html
  Surefire    : autotests-backend/target/surefire-reports/

Remaining failures (if any):
  - <scenario> | <reason> | Recommend: manual review
```

---

## Permission Reminder (enforced in `.claude/settings.json`)

| Folder | Allowed |
|---|---|
| `api-handler/` | READ only |
| `autotests-backend/` | READ + WRITE |
| `travel-agency-frontend/` | READ only |
| `.claude/` | READ only |
| `.github/` | READ only |
| `UI Agent/memory/` | READ + WRITE |

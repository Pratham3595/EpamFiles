# /generate-reports
# Claude Code custom command
# Usage: /generate-reports
# Example: /generate-reports

Read `.claude/agents/orchestrator.agent.md` and `.claude/agents/report-agent.agent.md` now.

## Task

Run the test suite, generate the Allure HTML report, and produce an AI-enhanced summary.

## Steps

### 1. Run Tests

Run `execution-agent` (`.claude/agents/execution-agent.agent.md`):

```bash
cd autotests-backend
mvn clean test -Dbase.url=http://localhost:5173 -Dbrowser=chrome -Dheadless=true -Dcucumber.filter.tags="@ui"
mvn allure:report
```

### 2. Read Results

`report-agent` reads:
- `autotests-backend/target/allure-results/*.json`
- `autotests-backend/target/surefire-reports/*.xml`
- `autotests-backend/target/surefire-reports/*.txt`

### 3. Generate AI Summary

Produce the full report from `report-agent.agent.md`:

```markdown
## Test Run Summary -- [date]

**Total:** [N] | Passed: [N] | Failed: [N] | Skipped: [N]
**Duration:** [total time]
**Allure Report:** autotests-backend/target/site/allure-maven-plugin/index.html

### Failed Tests
| Scenario | Feature | Failure Type | Message |
|---|---|---|---|

### Flaky Tests
| Scenario | Flakiness | Recommendation |
|---|---|---|

### Recommendations
1. [Specific actionable fix]

### Quality Score: [N]/100
```

### 4. Update Memory

`memory-agent` updates:
- `UI Agent/memory/flaky-tests.json` with any newly detected flaky tests
- `UI Agent/memory/locator-history.json` with locators from passing tests

## Hooks

Follow `execution_complete` and `pipeline_complete` hooks from `.claude/HOOKS.md`.

## View Report

After `mvn allure:report` completes, open:
```
autotests-backend/target/site/allure-maven-plugin/index.html
```

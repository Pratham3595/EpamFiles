---
description: "ALWAYS ACTIVE — Mandatory approval and generation report policy for the api-handler project. Applies before any file creation, modification, or deletion. Triggers: any code generation, file edit, scaffolding, or refactor request."
applyTo: "**"
---

# Approval Gate & Generation Report Policy

## Rule 1 — No Changes Without Approval

Before creating, modifying, or deleting any file:

1. **List** every file to be affected (full path + action: Create / Modify / Delete)
2. **Explain** why each change is required
3. **Ask**: _"Do you approve this change? (yes/no)"_
4. **WAIT** — do not proceed until the user types an explicit "yes"
5. If the user says "no": revise the plan based on their feedback and ask again

> This rule applies to **every** change, including single-line edits and test files.

## Rule 2 — Mandatory Generation Report

Immediately after every approved generation or modification, produce a **Generation Report** in this exact format:

```markdown
## Generation Report

**Date:** [current date]
**Operation:** [e.g., "Scaffold Tour controller and service"]

### Files Changed

| File | Action | Reason |
|------|--------|--------|
| `api-handler/src/.../TourController.java` | Created | Implements GET /tours endpoints per OpenAPI spec |
| `api-handler/src/.../TourService.java` | Created | Business logic interface for tour operations |

### Design Decisions

- [e.g., "Used record for TourDto to reduce boilerplate"]
- [e.g., "Extracted validation to service layer per architecture rules"]

### Notes

- [e.g., "Review seeded data in TourRepositoryImpl — matches OpenAPI examples"]
- [e.g., "Run `mvn test` to verify context loads"]
```

## Rule 3 — Scope of Enforcement

This policy covers ALL operations:

| Operation | Requires Approval | Requires Report |
|-----------|-------------------|-----------------|
| Create new Java file | Yes | Yes |
| Edit existing Java file | Yes | Yes |
| Create/modify `pom.xml` | Yes | Yes |
| Create/modify `application*.properties` | Yes | Yes |
| Delete any file | Yes | Yes |
| Run terminal commands that modify state | Yes | Yes |
| Read-only operations (searches, reads) | No | No |

## Rule 4 — Rejection Handling

If the user rejects a proposed change:
1. Ask: "What would you like me to do differently?"
2. Revise the plan entirely based on feedback
3. Present the revised plan and request approval again
4. Never silently proceed with a modified version of a rejected plan

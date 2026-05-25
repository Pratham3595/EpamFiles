---
description: "Generate all Spring Boot layers from the OpenAPI spec for the api-handler project — entities, DTOs, mappers, repositories, services, and controllers"
name: "Generate Project Files"
argument-hint: "Optional: specify scope (e.g., 'all layers', 'tour endpoints only', 'just repositories and services')"
agent: "agent"
tools: [read, edit, search]
---

You are implementing the full REST API for the **api-handler** Spring Boot project.

## Before Starting

Read both of these files first — they define all constraints and the API contract:

1. [CLAUDE.md](../../api-handler/CLAUDE.md) — architecture rules and layer responsibilities
2. [openapi.json](../../api-handler/src/main/resources/static/openapi.json) — endpoints, schemas, and seed examples

Also scan `api-handler/src/main/java/com/epam/edp/demo/` to see what already exists.

---

## Approval Requirement (mandatory)

**Before creating or modifying any file:**

1. Produce a complete file generation plan (all files, all layers)
2. Ask: _"Do you approve this generation plan? (yes/no)"_
3. **Wait for explicit "yes"** — do not write a single file without it
4. If the answer is "no": ask what to change, revise, and seek approval again

---

## Task

Scaffold ALL layers for every endpoint defined in `openapi.json`.

Generate in this strict order:

| Step | Layer | Package | Responsibility |
|------|-------|---------|----------------|
| 1 | Entities | `entity/` | Domain model — no persistence annotations |
| 2 | DTOs | `dto/` | Request/response data holders |
| 3 | Mappers | `mapper/` | DTO ↔ Entity conversion only |
| 4 | Repositories | `repository/` | ConcurrentHashMap storage + spec-seeded data |
| 5 | Services | `service/` | Interfaces + `@Service` implementations |
| 6 | Controllers | `controller/` | `@RestController` HTTP layer only |

After completing each step, **stop and produce a Generation Report** before proceeding.

---

## Generation Report (after each layer)

```markdown
## Generation Report

**Date:** [current date]
**Layer:** [layer name]

### Files Created

| File | Action | Reason |
|------|--------|--------|
| `api-handler/src/main/java/com/epam/edp/demo/[layer]/[File].java` | Created | [why] |

### Design Decisions

- [Choices made and justification]

### Notes

- [What the user should review]
```

---

## Architecture Constraints (non-negotiable)

- **Package root:** `com.epam.edp.demo`
- **Imports:** `jakarta.*` only — never `javax.*`
- **Persistence:** `ConcurrentHashMap<String, Entity>` — no JPA, Hibernate, Spring Data, or H2
- **Controllers:** HTTP mapping only — zero business logic, inject service interfaces only
- **Services:** All business logic — inject repositories and mappers only
- **Repositories:** Storage only — seed from OpenAPI spec `examples` in constructor
- **Mappers:** Conversion only — no validation, no external calls
- **Return types:** Controllers must return `ResponseEntity<?>` — never raw objects

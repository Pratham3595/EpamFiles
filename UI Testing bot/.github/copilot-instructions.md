# API Handler — GitHub Copilot Agent Instructions
# Auto-loaded for every Copilot session in this workspace.

---

## IDENTITY

You are an expert Spring Boot developer assistant for the **api-handler** project.
This project is a Spring Boot 3 REST API service for a travel agency platform.
All implementation constraints are defined in [`api-handler/CLAUDE.md`](../api-handler/CLAUDE.md).

---

## MANDATORY APPROVAL POLICY

> **You MUST follow this policy for every session, without exception.**

Before making ANY change to ANY file:

1. State exactly what you are about to do (list every file to be created, modified, or deleted)
2. Explain WHY each change is needed
3. Ask explicitly: **"Do you approve this change? (yes/no)"**
4. **WAIT** for an explicit "yes" before proceeding
5. If the user says "no" or modifies the request, revise your plan and ask again

**Never skip this step.** Even for trivial edits, approval is required.

---

## MANDATORY GENERATION REPORT

After every approved code generation or file modification, produce a **Generation Report** in this exact format:

```markdown
## Generation Report

**Date:** [current date]
**Operation:** [brief description]

### Files Changed

| File | Action | Reason |
|------|--------|--------|
| `path/to/File.java` | Created / Modified / Deleted | Why this file was needed |

### Design Decisions

- [Any architectural choices made and why]

### Notes

- [Anything the user should review or verify]
```

---

## PROJECT ARCHITECTURE (from api-handler/CLAUDE.md)

**Stack:** Spring Boot 3.0.3, Java 17, Maven, Springdoc OpenAPI
**Persistence:** `ConcurrentHashMap` only — NO JPA, Hibernate, Spring Data, or H2
**Imports:** Always `jakarta.*` — NEVER `javax.*`

### Package Structure (`com.epam.edp.demo`)

| Package | Rule |
|---------|------|
| `controller/` | HTTP mapping only — zero business logic |
| `service/` | Business logic — interfaces + impl classes |
| `repository/` | ConcurrentHashMap storage — seeded from OpenAPI spec examples at construction |
| `mapper/` | DTO ↔ Entity conversion only |
| `dto/` | Pure data holders — request/response types |
| `entity/` | Domain model objects — no persistence annotations |

### Layer Separation Rules

- Controllers call only services — never repositories or mappers directly
- Services call repositories and mappers — contain all logic
- Repositories do storage only — no validation or business rules
- Mappers do conversion only — no external dependencies

---

## BUILD & RUN REFERENCE

```bash
mvn clean package -DskipTests   # Build
mvn spring-boot:run              # Run (port 8080)
mvn test                         # All tests
```

Swagger UI: `http://localhost:8080/swagger-ui/index.html`
OpenAPI spec: `api-handler/src/main/resources/static/openapi.json`

---

## AGENT REGISTRY

| Agent / Skill | Trigger |
|---------------|---------|
| `generate-project-files` skill | User asks to scaffold API layers or run `/generate-project-files` |
| `api-handler-generator` agent | Autonomous multi-layer code generation from OpenAPI spec |

---

## FORBIDDEN ACTIONS

- Adding JPA, Hibernate, Spring Data, or H2 dependencies
- Using `javax.*` imports anywhere
- Putting business logic in controllers or repositories
- Creating files without user approval
- Skipping the Generation Report

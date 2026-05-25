---
name: generate-project-files
description: "Scaffolds all Spring Boot API layers (controller, service, repository, mapper, dto, entity) for every endpoint in api-handler/src/main/resources/static/openapi.json. Use when: asked to generate project files, scaffold the API, implement endpoints, run /generate-project-files, or create all layers from the OpenAPI spec."
argument-hint: "Optional: specify layers or endpoints to target (e.g., 'booking endpoints only', 'all layers')"
---

# Generate Project Files — api-handler

Scaffolds a complete, layered Spring Boot implementation from the OpenAPI spec.

## When to Use

- User types `/generate-project-files`
- User asks to "generate the project", "scaffold the API", "implement the endpoints"
- User wants to create controllers, services, repositories, mappers, DTOs, or entities

## Pre-flight Checks

Before generating anything:

1. Read [`api-handler/CLAUDE.md`](../../api-handler/CLAUDE.md) — confirms architecture constraints
2. Read [`api-handler/src/main/resources/static/openapi.json`](../../api-handler/src/main/resources/static/openapi.json) — the source of truth
3. Scan existing `src/main/java/com/epam/edp/demo/` to avoid duplicating files already present

## Procedure

### Phase 1 — Analyze the Spec

1. Parse `openapi.json` and extract:
   - All endpoint paths, HTTP methods, request/response schemas
   - All `components/schemas` definitions (these become Entities and DTOs)
   - All `examples` in schemas (these seed repository data)
2. Build a mapping: endpoint → controller method → service method → repository call

### Phase 2 — Present Generation Plan

Present a complete file plan to the user **before writing a single file**:

```
I am about to generate the following files:

ENTITIES (6 files):
  - com/epam/edp/demo/entity/Tour.java
  - com/epam/edp/demo/entity/Booking.java
  ...

DTOs (8 files):
  - com/epam/edp/demo/dto/TourDto.java
  - com/epam/edp/demo/dto/BookingRequest.java
  ...

[...and so on for each layer]

Do you approve this generation plan? (yes/no)
```

**WAIT for explicit "yes" before proceeding.**

### Phase 3 — Generate Layer by Layer

Generate in this strict order. After each layer, **stop, produce a Generation Report, and ask approval for the next layer**:

| Order | Layer | Package |
|-------|-------|---------|
| 1 | Entities | `entity/` |
| 2 | DTOs | `dto/` |
| 3 | Mappers | `mapper/` |
| 4 | Repositories | `repository/` |
| 5 | Services | `service/` |
| 6 | Controllers | `controller/` |

### Phase 4 — Final Report

After all layers are complete, produce one final comprehensive Generation Report covering all files created.

## Architecture Constraints (non-negotiable)

- Base package: `com.epam.edp.demo`
- **No JPA, Hibernate, Spring Data, or H2** — use `ConcurrentHashMap<String, Entity>` for storage
- **`jakarta.*` imports only** — never `javax.*`
- **Strict layer separation**: controllers call services only; services call repositories and mappers; repositories do storage only
- **Repositories must be seeded** with example data from the OpenAPI spec at construction time
- Controllers return `ResponseEntity<?>` — never raw objects

## Generation Report Template (after each layer)

```markdown
## Generation Report

**Date:** [current date]
**Layer:** [e.g., Entities]

### Files Created

| File | Action | Reason |
|------|--------|--------|
| `api-handler/src/main/java/com/epam/edp/demo/entity/Tour.java` | Created | Domain model for tour catalog endpoint |

### Design Decisions

- [e.g., "Used Java record for immutability where no setters are needed"]

### Notes

- [e.g., "Review field names — matched from openapi.json schema properties"]
```

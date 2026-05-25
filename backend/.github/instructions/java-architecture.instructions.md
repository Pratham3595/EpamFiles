---
description: "Use when writing, editing, reviewing, or generating Java code in the api-handler project. Covers Spring Boot 3 layer architecture, ConcurrentHashMap persistence, strict import rules, and layer separation. Triggers: Java file creation, endpoint implementation, adding dependencies, package structure questions."
applyTo: "api-handler/src/**/*.java"
---

# Java Architecture Guidelines — api-handler

## Import Rules

- **ALWAYS** use `jakarta.*` imports — never `javax.*`
- **NEVER** add: `javax.persistence`, `javax.servlet`, `javax.validation`
- **ALWAYS** use: `jakarta.validation`, `jakarta.servlet`

## Forbidden Dependencies

Do NOT add or reference any of the following:

| Forbidden | Alternative |
|-----------|-------------|
| `@Entity`, `@Table`, `@Column`, `@Id` (JPA) | Plain Java class |
| `JpaRepository`, `CrudRepository` | `ConcurrentHashMap` |
| `EntityManager`, `SessionFactory` | N/A — no ORM |
| `spring-boot-starter-data-jpa` | N/A — no DB |
| `h2` database | N/A — in-memory map only |
| `Hibernate` | N/A |

## Strict Layer Rules

### `controller/`
- HTTP mapping ONLY: `@RestController`, `@RequestMapping`, `@GetMapping`, etc.
- Inject and call only `Service` interfaces — never repositories or mappers directly
- No `if/else` business logic — delegate entirely to service
- Return `ResponseEntity<?>` types

### `service/`
- Define an `interface` and a separate `Impl` class (`@Service`)
- ALL business logic lives here: validation, computation, filtering, sorting
- Inject `Repository` and `Mapper` only
- Throw meaningful exceptions — never return `null`

### `repository/`
- Backed by `ConcurrentHashMap<String, Entity>` — no JPA, no Spring Data
- Constructor must seed data from the OpenAPI spec examples
- No validation or business logic — pure storage operations only
- Inject nothing external

### `mapper/`
- Static methods or `@Component` bean with no external dependencies
- Convert DTO → Entity and Entity → DTO only
- No validation, no service calls, no repository calls

### `dto/`
- Pure data holders: fields + getters/setters (or records)
- May use `jakarta.validation` annotations (`@NotNull`, `@NotBlank`, etc.)
- No business logic

### `entity/`
- Plain Java domain objects — no `@Entity`, no `@Table`
- No persistence annotations whatsoever

## ConcurrentHashMap Seeding Pattern

```java
@Repository
public class TourRepositoryImpl implements TourRepository {

    private final ConcurrentHashMap<String, Tour> store = new ConcurrentHashMap<>();

    public TourRepositoryImpl() {
        // Seed from OpenAPI spec examples
        store.put("1", new Tour("1", "Paris Getaway", ...));
        store.put("2", new Tour("2", "Rome Adventure", ...));
    }
}
```

## Base Package

All classes must be under `com.epam.edp.demo`.

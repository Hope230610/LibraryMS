# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Library Management System (LMS) built with Spring Boot 4.0.1 + MyBatis + MySQL + Redis.

## Build Commands

```bash
# Clean and compile
mvn clean compile

# Run tests
mvn test

# Package (skip tests)
mvn package -DskipTests

# Run application
mvn spring-boot:run

# Or run JAR directly
java -jar target/Lms-0.0.1-SNAPSHOT.jar
```

## Architecture

**Layered Architecture**: Controller -> Service -> Mapper -> MySQL

```
Controller (REST API endpoints, validation, @PreAuthorize)
    ↓
Service (Business logic, @Transactional, SecurityContextHolder)
    ↓
Mapper (MyBatis interfaces + XML SQL)
    ↓
MySQL Database
```

## Key Modules

| Module | Path | Purpose |
|--------|------|---------|
| Account | `/account` | Auth: login, register, logout, password reset, email verification |
| Admin | `/admin` | User management, batch import |
| User | `/user` | Profile management |
| Book | `/books` | Book CRUD, search, collections |
| Borrow | `/borrow` | Borrowing workflow (apply → approve → return), renewals, fines |
| Category | `/categories` | Category management (hierarchical) |
| Reservation | `/reserve` | Queue-based reservation system |
| Fine | `/fines` | Penalty management |
| Comment | `/comments` | Reviews, ratings, likes |
| Message/Notification | `/messages`, `/notifications` | System messaging |
| Report | `/report` | Statistics and CSV export |

## Authentication & Security

- **JWT-based**: Token in `Authorization: Bearer {token}` header
- **Login lockout**: 5 failed attempts = 30 min lockout
- **Email verification**: Required before borrowing (can still login)
- **Redis token blacklist**: For immediate logout
- **Public endpoints**: `/account/login`, `/account/register`, `/account/logout`, `/account/verify-email`

## Response Format

```json
{ "code": 1, "msg": "success", "data": {...} }
```
- `code: 1` = success, `code: 0` = failure

## Configuration

- **Main config**: `src/main/resources/application.yaml`
- **MyBatis mappers**: `src/main/resources/Mapper/*.xml`
- **Entities**: `com.lms.Model.Entity` (auto-scan)
- **JWT secret**: `star-user` (configurable in application.yaml)
- **Redis**: Used for caching, token blacklist, and reservation queues

## API Documentation

After running the application:
- Swagger UI: http://localhost:8080/swagger-ui.html
- Knife4j Docs: http://localhost:8080/doc.html

## Database Patterns

- Tables: `book`, `book_copy`, `borrow_record`, `book_reservation`, `category`, `fine`, `inventory_log`, `users`
- Entities use Lombok, soft delete via `status` field
- Auto-increment BIGINT primary keys
- Foreign keys: `book_id`, `user_id`, `category_id`

## Borrow Workflow

1. User submits borrow application → `PENDING` status
2. Admin approves → status becomes `APPROVED`, copy `BORROWED`
3. User requests return → status `RETURN_PENDING`
4. Admin confirms return → status `RETURNED`, calculates fines
5. Reservation queue: Redis List, 3-day pickup window

## Redis Key Patterns

- Token blacklist: `jwt:blacklist:{token}`
- Reservation queues: `reserve:queue:{bookId}`
- Distributed locks: `borrow:copy:{copyId}` (30s TTL)




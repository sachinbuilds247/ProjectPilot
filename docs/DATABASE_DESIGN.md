# ProjectPilot Database Design — Review 2

**Team:** The Semicolons  
**Project:** ProjectPilot — Online Project Management Tool

## Current database
This application uses an H2 file database with Spring Data JPA/Hibernate:
- JDBC URL: `jdbc:h2:file:./data/projectdb`
- Hibernate creates/updates tables from JPA entities (`spring.jpa.hibernate.ddl-auto=update`).

## Entities

### USERS (`users`)
- `id` — primary key
- `name` — required
- `email` — required, unique
- `password_hash` — BCrypt password hash
- `role` — `TEAM_MEMBER`, `PROJECT_MANAGER`, or `ADMIN`

### PROJECT (`project`)
- `id` — primary key
- `name` — required (accepts `name` or `title` in JSON)
- `description`, `start_date`, `end_date`, `status` (`PLANNED`, `IN_PROGRESS`, `COMPLETED`)
- `owner_email` — project creator/lead email

### TASK (`task`)
- `id` — primary key
- `title` — required
- `description`, `assigned_to`, `priority` (`LOW`, `MEDIUM`, `HIGH`), `deadline`, `status` (`TODO`, `IN_PROGRESS`, `COMPLETED`)
- `project_id` — related project ID

### SYSTEM_SETTINGS (`system_settings`)
- `id` — primary key
- `setting_key` — required, unique (`siteName`, `teamName`, `allowRegistration`, `defaultTaskPriority`, `maintenanceNotice`)
- `setting_value` — configuration value

### ACTIVITY_LOGS (`activity_logs`)
- `id` — primary key
- `actor_email`, `actor_name` — user performing the action
- `action` — event code (`PROJECT_CREATED`, `TASK_ASSIGNED`, `TASK_UPDATED`, `USER_UPDATED`, `SETTINGS_UPDATED`, etc.)
- `message` — human-readable activity description
- `target_type`, `target_id`, `related_email`, `created_at`

## Logical relationships
- One user may own multiple projects (`USERS.email` ↔ `PROJECT.owner_email`).
- One project may contain multiple tasks (`PROJECT.id` ↔ `TASK.project_id`).
- One user may be assigned multiple tasks (`USERS.email` ↔ `TASK.assigned_to`).
- Actions on users, projects, tasks, and settings record entries in `ACTIVITY_LOGS`.

## Connectivity
Browser UI → JavaScript `fetch()` → Spring Boot REST controller (`AppController`) → Spring Data JPA repositories → Hibernate → H2 file database.

## Local H2 console
- URL: `http://localhost:8080/h2-console`
- JDBC URL: `jdbc:h2:file:./data/projectdb`
- Username: `sa`
- Password: *(blank)*

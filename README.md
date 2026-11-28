# ProjectPilot — Online Project Management Tool

**Team:** The Semicolons  
**Technology:** Java 17+, Spring Boot 3.5.5, Spring Data JPA, H2 Database, HTML5, CSS3, JavaScript

## Overview
ProjectPilot is a role-based online project management system with dedicated dashboards for **Administrators**, **Project Managers**, and **Team Members**.

### Role Capabilities & Dashboards
1. **Admin (`ADMIN`)**
   - **Performance Metrics:** System-wide usage charts (users by role, projects by status, tasks by priority, activity volume).
   - **User Management:** Create, edit, assign roles, and delete user accounts with confirmation messages.
   - **Project Management:** View, create, update, and delete all projects.
   - **System Settings:** Configure application title, team name, public registration toggle, default task priority, and system announcement banner.
2. **Project Manager (`PROJECT_MANAGER`)**
   - **Project Overview:** Create, update, and delete projects with timelines and progress bars.
   - **Task Management:** Assign tasks to team members, edit details, track statuses, and delete tasks.
   - **Progress Reports:** Visual progress bars and task completion distribution charts.
   - **Team Member Overview:** View team members, assigned task counts, and completion rates.
3. **Team Member (`TEAM_MEMBER`)**
   - **Task List:** View assigned tasks and update task statuses (`TODO`, `IN_PROGRESS`, `COMPLETED`).
   - **Project Details:** View details and deadlines for projects they are assigned to or own.
   - **Activity Feed:** View recent updates and notifications related to assigned tasks and projects.
   - **Profile Management:** Update personal name, email, and password.

## Run locally
1. Open the `OnlineProjectManagement` folder (the folder containing `pom.xml`).
2. Run:
   ```bash
   mvn spring-boot:run
   ```
3. Wait for the Spring Boot startup message and open `http://localhost:8080`.

## Pre-seeded Demo Accounts
On startup, `DataSeeder` ensures these demo accounts exist (and seeds sample projects/tasks if the database has no projects):
- **Admin:** `admin@projectpilot.com` / `admin123`
- **Project Manager:** `manager@projectpilot.com` / `manager123`
- **Team Member:** `member@projectpilot.com` / `member123`

Public registration creates `TEAM_MEMBER` accounts when enabled in System Settings.

## Database
This project uses an H2 file database:
- **JDBC URL:** `jdbc:h2:file:./data/projectdb`
- **Console:** `http://localhost:8080/h2-console`
- **Username:** `sa`
- **Password:** *(blank)*

See [DATABASE_DESIGN.md](docs/DATABASE_DESIGN.md) and [REVIEW2_TEST_PLAN.md](docs/REVIEW2_TEST_PLAN.md).

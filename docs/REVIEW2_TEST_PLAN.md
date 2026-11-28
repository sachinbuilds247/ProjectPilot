# ProjectFlow Review 2 — Manual Test Plan

Run these checks on the team's computer. Do not mark tests as passed until they have actually been performed.

## Requirements
- JDK 17+
- Maven 3.6+
- Modern web browser

## Run
From the folder containing `pom.xml`:
```bash
mvn spring-boot:run
```
Open `http://localhost:8080`.

## Test checklist
| ID | Test | Expected result |
|---|---|---|
| T01 | Register with valid details | Account created as TEAM_MEMBER |
| T02 | Register duplicate email | Registration rejected |
| T03 | Register password shorter than 6 characters | Validation error |
| T04 | Login with correct credentials | Session created |
| T05 | Login with incorrect credentials | Unauthorized response |
| T06 | Open protected dashboard while signed out | Login required |
| T07 | Manager creates a project | Project saved |
| T08 | Team member tries to create a project | Access denied |
| T09 | Manager creates a task | Task saved |
| T10 | Assigned member updates task status | Status updated |
| T11 | Member edits another member's task | Access denied |
| T12 | Restart application | H2 file data remains available |

## Screenshots to capture for Review 2
1. Spring Boot startup in VS Code terminal.
2. Registration and login pages.
3. Dashboard with real sample data.
4. Project and task management views.
5. H2 console showing generated tables.
6. Public GitHub repository with source folders and README.

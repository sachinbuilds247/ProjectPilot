package com.projectmanagement;

import com.projectmanagement.model.*;
import com.projectmanagement.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final SystemSettingRepository settings;
    private final ActivityLogRepository activities;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public DataSeeder(UserRepository users, ProjectRepository projects, TaskRepository tasks,
                      SystemSettingRepository settings, ActivityLogRepository activities) {
        this.users = users;
        this.projects = projects;
        this.tasks = tasks;
        this.settings = settings;
        this.activities = activities;
    }

    @Override
    public void run(String... args) {
        seedSetting("siteName", "ProjectPilot");
        seedSetting("teamName", "The Semicolons");
        seedSetting("allowRegistration", "true");
        seedSetting("defaultTaskPriority", "MEDIUM");
        seedSetting("maintenanceNotice", "");

        User admin = seedUser("Aarav Sharma", "admin@projectpilot.com", "admin123", "ADMIN");
        User manager = seedUser("Priya Nair", "manager@projectpilot.com", "manager123", "PROJECT_MANAGER");
        User member1 = seedUser("Rohan Verma", "member@projectpilot.com", "member123", "TEAM_MEMBER");
        User member2 = seedUser("Ananya Iyer", "ananya@projectpilot.com", "member123", "TEAM_MEMBER");

        if (projects.count() == 0) {
            Project p1 = new Project();
            p1.setName("ProjectPilot Web Platform");
            p1.setDescription("Role-based dashboards, REST API integration, and task progress visualizations.");
            p1.setStartDate("2026-11-01");
            p1.setEndDate("2026-12-15");
            p1.setStatus("IN_PROGRESS");
            p1.setOwnerEmail(manager.getEmail());
            p1 = projects.save(p1);

            Project p2 = new Project();
            p2.setName("Database & H2 Persistence");
            p2.setDescription("JPA entities, schema design, and activity audit logging for Review 2.");
            p2.setStartDate("2026-10-20");
            p2.setEndDate("2026-11-30");
            p2.setStatus("COMPLETED");
            p2.setOwnerEmail(manager.getEmail());
            p2 = projects.save(p2);

            Project p3 = new Project();
            p3.setName("QA & Security Hardening");
            p3.setDescription("End-to-end role verification, BCrypt auth checks, and responsive UI audit.");
            p3.setStartDate("2026-11-25");
            p3.setEndDate("2026-12-20");
            p3.setStatus("PLANNED");
            p3.setOwnerEmail(admin.getEmail());
            p3 = projects.save(p3);

            tasks.save(makeTask("Design role dashboards", "Build Admin, Project Manager, and Team Member views.", member1.getEmail(), "HIGH", "2026-12-02", "COMPLETED", p1.getId()));
            tasks.save(makeTask("Implement progress charts", "Render project completion bars and workload metrics.", member1.getEmail(), "HIGH", "2026-12-06", "IN_PROGRESS", p1.getId()));
            tasks.save(makeTask("Connect profile settings form", "Allow team members to update name, email, and password.", member2.getEmail(), "MEDIUM", "2026-12-09", "TODO", p1.getId()));
            tasks.save(makeTask("Document ER schema & tables", "Finalize database documentation for Review 2.", member1.getEmail(), "MEDIUM", "2026-11-22", "COMPLETED", p2.getId()));
            tasks.save(makeTask("Verify H2 file persistence", "Ensure data survives application restarts.", member2.getEmail(), "LOW", "2026-11-24", "COMPLETED", p2.getId()));
            tasks.save(makeTask("Run role authorization checklist", "Validate admin, manager, and member access boundaries.", member1.getEmail(), "HIGH", "2026-12-12", "TODO", p3.getId()));

            if (activities.count() == 0) {
                activities.save(new ActivityLog(manager.getEmail(), manager.getName(), "PROJECT_CREATED",
                        manager.getName() + " created project \"ProjectPilot Web Platform\".", "PROJECT", p1.getId(), manager.getEmail()));
                activities.save(new ActivityLog(manager.getEmail(), manager.getName(), "TASK_ASSIGNED",
                        manager.getName() + " assigned \"Implement progress charts\" to " + member1.getEmail() + ".", "TASK", null, member1.getEmail()));
                activities.save(new ActivityLog(admin.getEmail(), admin.getName(), "SETTINGS_UPDATED",
                        "Admin initialized ProjectPilot workspace settings for The Semicolons.", "SETTINGS", null, admin.getEmail()));
            }
        }
    }

    private void seedSetting(String key, String value) {
        if (settings.findBySettingKey(key).isEmpty()) {
            settings.save(new SystemSetting(key, value));
        }
    }

    private User seedUser(String name, String email, String rawPassword, String role) {
        return users.findByEmailIgnoreCase(email)
                .orElseGet(() -> users.save(new User(name, email, encoder.encode(rawPassword), role)));
    }

    private Task makeTask(String title, String description, String assignedTo, String priority,
                          String deadline, String status, Long projectId) {
        Task t = new Task();
        t.setTitle(title);
        t.setDescription(description);
        t.setAssignedTo(assignedTo);
        t.setPriority(priority);
        t.setDeadline(deadline);
        t.setStatus(status);
        t.setProjectId(projectId);
        return t;
    }
}

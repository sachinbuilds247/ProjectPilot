package com.projectmanagement.controller;

import com.projectmanagement.model.*;
import com.projectmanagement.repository.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@RestController
@RequestMapping("/api")
public class AppController {
    private static final Set<String> VALID_ROLES = Set.of("ADMIN", "PROJECT_MANAGER", "TEAM_MEMBER");
    private static final Set<String> VALID_PROJECT_STATUSES = Set.of("PLANNED", "IN_PROGRESS", "COMPLETED");
    private static final Set<String> VALID_TASK_STATUSES = Set.of("TODO", "IN_PROGRESS", "COMPLETED");
    private static final Set<String> VALID_PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH");

    private final UserRepository users;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final SystemSettingRepository settings;
    private final ActivityLogRepository activities;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AppController(UserRepository users, ProjectRepository projects, TaskRepository tasks,
                         SystemSettingRepository settings, ActivityLogRepository activities) {
        this.users = users;
        this.projects = projects;
        this.tasks = tasks;
        this.settings = settings;
        this.activities = activities;
    }

    private User current(HttpSession s) {
        Object id = s.getAttribute("userId");
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first.");
        }
        return users.findById((Long) id).orElseThrow(() -> {
            s.invalidate();
            return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first.");
        });
    }

    private Map<String, Object> publicUser(User u) {
        return Map.of("id", u.getId(), "name", u.getName(), "email", u.getEmail(), "role", u.getRole());
    }

    private boolean isAdmin(User u) {
        return "ADMIN".equals(u.getRole());
    }

    private boolean isManager(User u) {
        return "ADMIN".equals(u.getRole()) || "PROJECT_MANAGER".equals(u.getRole());
    }

    private String getSetting(String key, String fallback) {
        return settings.findBySettingKey(key).map(SystemSetting::getSettingValue).orElse(fallback);
    }

    private void saveSetting(String key, String value) {
        SystemSetting s = settings.findBySettingKey(key).orElseGet(() -> new SystemSetting(key, value));
        s.setSettingValue(value);
        settings.save(s);
    }

    private void logActivity(User actor, String action, String message, String targetType, Long targetId, String relatedEmail) {
        activities.save(new ActivityLog(actor.getEmail(), actor.getName(), action, message, targetType, targetId, relatedEmail));
    }

    private List<Project> visibleProjectsFor(User u) {
        if (isManager(u)) {
            return projects.findAll();
        }
        Set<Long> assignedProjectIds = new HashSet<>();
        for (Task t : tasks.findByAssignedToIgnoreCase(u.getEmail())) {
            if (t.getProjectId() != null) {
                assignedProjectIds.add(t.getProjectId());
            }
        }
        Map<Long, Project> combined = new LinkedHashMap<>();
        for (Project p : projects.findByOwnerEmailIgnoreCase(u.getEmail())) {
            combined.put(p.getId(), p);
        }
        if (!assignedProjectIds.isEmpty()) {
            for (Project p : projects.findAllById(assignedProjectIds)) {
                combined.put(p.getId(), p);
            }
        }
        return new ArrayList<>(combined.values());
    }

    private List<Task> visibleTasksFor(User u) {
        return isManager(u) ? tasks.findAll() : tasks.findByAssignedToIgnoreCase(u.getEmail());
    }

    private void cascadeUserEmailChange(String oldEmail, String newEmail) {
        if (oldEmail.equalsIgnoreCase(newEmail)) {
            return;
        }
        for (Project p : projects.findByOwnerEmailIgnoreCase(oldEmail)) {
            p.setOwnerEmail(newEmail);
            projects.save(p);
        }
        for (Task t : tasks.findByAssignedToIgnoreCase(oldEmail)) {
            t.setAssignedTo(newEmail);
            tasks.save(t);
        }
    }

    // --- Authentication & Profile ---

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> d) {
        if (!"true".equalsIgnoreCase(getSetting("allowRegistration", "true"))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "Public registration is currently disabled by an administrator."));
        }
        String name = d.getOrDefault("name", "").trim();
        String email = d.getOrDefault("email", "").trim().toLowerCase();
        String pass = d.getOrDefault("password", "");
        if (name.isBlank() || email.isBlank() || pass.length() < 6) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Enter name, email and a password of at least 6 characters."));
        }
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email is already registered."));
        }
        User u = users.save(new User(name, email, encoder.encode(pass), "TEAM_MEMBER"));
        logActivity(u, "USER_REGISTERED", u.getName() + " joined ProjectPilot as a Team Member.", "USER", u.getId(), u.getEmail());
        return ResponseEntity.ok(Map.of("message", "Account created. You can now sign in.", "user", publicUser(u)));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> d, HttpSession s) {
        String email = d.getOrDefault("email", "").trim();
        String pass = d.getOrDefault("password", "");
        Optional<User> found = users.findByEmailIgnoreCase(email);
        if (found.isEmpty() || !encoder.matches(pass, found.get().getPasswordHash())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Incorrect email or password."));
        }
        s.setAttribute("userId", found.get().getId());
        return ResponseEntity.ok(publicUser(found.get()));
    }

    @PostMapping("/logout")
    public Map<String, String> logout(HttpSession s) {
        s.invalidate();
        return Map.of("message", "Logged out");
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpSession s) {
        return publicUser(current(s));
    }

    @PutMapping("/me")
    public ResponseEntity<?> updateProfile(@RequestBody Map<String, String> d, HttpSession s) {
        User u = current(s);
        String name = d.getOrDefault("name", u.getName()).trim();
        String email = d.getOrDefault("email", u.getEmail()).trim().toLowerCase();
        String newPassword = d.getOrDefault("password", "");
        if (name.isBlank() || email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Name and email are required."));
        }
        Optional<User> existing = users.findByEmailIgnoreCase(email);
        if (existing.isPresent() && !existing.get().getId().equals(u.getId())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Another account already uses that email."));
        }
        if (!newPassword.isBlank() && newPassword.length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("message", "New password must be at least 6 characters."));
        }
        String oldEmail = u.getEmail();
        u.setName(name);
        u.setEmail(email);
        if (!newPassword.isBlank()) {
            u.setPasswordHash(encoder.encode(newPassword));
        }
        users.save(u);
        cascadeUserEmailChange(oldEmail, email);
        logActivity(u, "PROFILE_UPDATED", u.getName() + " updated their profile details.", "USER", u.getId(), u.getEmail());
        return ResponseEntity.ok(Map.of("message", "Profile updated successfully.", "user", publicUser(u)));
    }

    // --- Admin User Management ---

    @GetMapping("/users")
    public ResponseEntity<?> userList(HttpSession s) {
        User u = current(s);
        if (!isManager(u)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Manager access required."));
        }
        return ResponseEntity.ok(users.findAll().stream().map(this::publicUser).toList());
    }

    @PostMapping("/users")
    public ResponseEntity<?> createUser(@RequestBody Map<String, String> d, HttpSession s) {
        User actor = current(s);
        if (!isAdmin(actor)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin access required."));
        }
        String name = d.getOrDefault("name", "").trim();
        String email = d.getOrDefault("email", "").trim().toLowerCase();
        String pass = d.getOrDefault("password", "");
        String role = d.getOrDefault("role", "TEAM_MEMBER").trim().toUpperCase();
        if (name.isBlank() || email.isBlank() || pass.length() < 6) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Enter name, email and a password of at least 6 characters."));
        }
        if (!VALID_ROLES.contains(role)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid role selected."));
        }
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email is already registered."));
        }
        User created = users.save(new User(name, email, encoder.encode(pass), role));
        logActivity(actor, "USER_CREATED", "Admin created account for " + created.getName() + " (" + created.getRole() + ").",
                "USER", created.getId(), created.getEmail());
        return ResponseEntity.ok(Map.of("message", "User created successfully.", "user", publicUser(created)));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<?> updateUser(@PathVariable Long id, @RequestBody Map<String, String> d, HttpSession s) {
        User actor = current(s);
        if (!isAdmin(actor)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin access required."));
        }
        User target = users.findById(id).orElse(null);
        if (target == null) {
            return ResponseEntity.notFound().build();
        }
        String name = d.getOrDefault("name", target.getName()).trim();
        String email = d.getOrDefault("email", target.getEmail()).trim().toLowerCase();
        String role = d.getOrDefault("role", target.getRole()).trim().toUpperCase();
        String pass = d.getOrDefault("password", "");

        if (name.isBlank() || email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Name and email are required."));
        }
        if (!VALID_ROLES.contains(role)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid role selected."));
        }
        if (target.getId().equals(actor.getId()) && !"ADMIN".equals(role)) {
            return ResponseEntity.badRequest().body(Map.of("message", "You cannot remove your own Admin role."));
        }
        Optional<User> existing = users.findByEmailIgnoreCase(email);
        if (existing.isPresent() && !existing.get().getId().equals(target.getId())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email is already in use by another account."));
        }
        if (!pass.isBlank() && pass.length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("message", "Password must be at least 6 characters."));
        }

        String oldEmail = target.getEmail();
        target.setName(name);
        target.setEmail(email);
        target.setRole(role);
        if (!pass.isBlank()) {
            target.setPasswordHash(encoder.encode(pass));
        }
        users.save(target);
        cascadeUserEmailChange(oldEmail, email);
        logActivity(actor, "USER_UPDATED", "Updated account " + target.getName() + " (" + target.getRole() + ").",
                "USER", target.getId(), target.getEmail());
        return ResponseEntity.ok(Map.of("message", "User updated successfully.", "user", publicUser(target)));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id, HttpSession s) {
        User actor = current(s);
        if (!isAdmin(actor)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin access required."));
        }
        User target = users.findById(id).orElse(null);
        if (target == null) {
            return ResponseEntity.notFound().build();
        }
        if (target.getId().equals(actor.getId())) {
            return ResponseEntity.badRequest().body(Map.of("message", "You cannot delete your own active account."));
        }
        users.deleteById(id);
        logActivity(actor, "USER_DELETED", "Removed user account " + target.getEmail() + ".", "USER", id, target.getEmail());
        return ResponseEntity.ok(Map.of("message", "User deleted successfully."));
    }

    // --- Projects ---

    @GetMapping("/projects")
    public List<Project> projectList(HttpSession s) {
        return visibleProjectsFor(current(s));
    }

    @PostMapping("/projects")
    public ResponseEntity<?> createProject(@RequestBody Project p, HttpSession s) {
        User u = current(s);
        if (!isManager(u)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "Only a project manager or admin can create projects."));
        }
        if (p.getName() == null || p.getName().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Project name is required."));
        }
        p.setName(p.getName().trim());
        p.setOwnerEmail(u.getEmail());
        if (p.getStatus() == null || !VALID_PROJECT_STATUSES.contains(p.getStatus())) {
            p.setStatus("PLANNED");
        }
        Project saved = projects.save(p);
        logActivity(u, "PROJECT_CREATED", u.getName() + " created project \"" + saved.getName() + "\".",
                "PROJECT", saved.getId(), saved.getOwnerEmail());
        return ResponseEntity.ok(saved);
    }

    @PutMapping("/projects/{id}")
    public ResponseEntity<?> updateProject(@PathVariable Long id, @RequestBody Project in, HttpSession s) {
        User u = current(s);
        if (!isManager(u)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Manager access required."));
        }
        Project p = projects.findById(id).orElse(null);
        if (p == null) {
            return ResponseEntity.notFound().build();
        }
        if (in.getName() == null || in.getName().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Project name is required."));
        }
        p.setName(in.getName().trim());
        p.setDescription(in.getDescription());
        p.setStartDate(in.getStartDate());
        p.setEndDate(in.getEndDate());
        if (in.getStatus() != null && VALID_PROJECT_STATUSES.contains(in.getStatus())) {
            p.setStatus(in.getStatus());
        }
        Project saved = projects.save(p);
        logActivity(u, "PROJECT_UPDATED", u.getName() + " updated project \"" + saved.getName() + "\" (" + saved.getStatus() + ").",
                "PROJECT", saved.getId(), saved.getOwnerEmail());
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/projects/{id}")
    public ResponseEntity<?> deleteProject(@PathVariable Long id, HttpSession s) {
        User u = current(s);
        if (!isManager(u)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Manager access required."));
        }
        Project p = projects.findById(id).orElse(null);
        if (p == null) {
            return ResponseEntity.notFound().build();
        }
        tasks.findAll().stream()
                .filter(t -> Objects.equals(t.getProjectId(), id))
                .map(Task::getId)
                .toList()
                .forEach(tasks::deleteById);
        projects.deleteById(id);
        logActivity(u, "PROJECT_DELETED", u.getName() + " deleted project \"" + p.getName() + "\".",
                "PROJECT", id, p.getOwnerEmail());
        return ResponseEntity.ok(Map.of("message", "Project deleted successfully."));
    }

    // --- Tasks ---

    @GetMapping("/tasks")
    public List<Task> taskList(HttpSession s) {
        return visibleTasksFor(current(s));
    }

    @PostMapping("/tasks")
    public ResponseEntity<?> createTask(@RequestBody Task t, HttpSession s) {
        User u = current(s);
        if (!isManager(u)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Manager access required."));
        }
        if (t.getTitle() == null || t.getTitle().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Task title is required."));
        }
        if (t.getProjectId() == null || !projects.existsById(t.getProjectId())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Choose an existing project."));
        }
        t.setTitle(t.getTitle().trim());
        if (t.getAssignedTo() != null) {
            t.setAssignedTo(t.getAssignedTo().trim().toLowerCase());
        }
        if (t.getStatus() == null || !VALID_TASK_STATUSES.contains(t.getStatus())) {
            t.setStatus("TODO");
        }
        if (t.getPriority() == null || !VALID_PRIORITIES.contains(t.getPriority())) {
            t.setPriority(getSetting("defaultTaskPriority", "MEDIUM"));
        }
        Task saved = tasks.save(t);
        String assignee = saved.getAssignedTo() != null && !saved.getAssignedTo().isBlank() ? saved.getAssignedTo() : "unassigned";
        logActivity(u, "TASK_ASSIGNED", u.getName() + " assigned \"" + saved.getTitle() + "\" to " + assignee + ".",
                "TASK", saved.getId(), saved.getAssignedTo());
        return ResponseEntity.ok(saved);
    }

    @PutMapping("/tasks/{id}")
    public ResponseEntity<?> updateTask(@PathVariable Long id, @RequestBody Task in, HttpSession s) {
        User u = current(s);
        Task t = tasks.findById(id).orElse(null);
        if (t == null) {
            return ResponseEntity.notFound().build();
        }
        if (!isManager(u) && !u.getEmail().equalsIgnoreCase(t.getAssignedTo())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "You can only update tasks assigned to you."));
        }
        if (isManager(u)) {
            if (in.getTitle() != null && !in.getTitle().isBlank()) {
                t.setTitle(in.getTitle().trim());
            }
            if (in.getDescription() != null) {
                t.setDescription(in.getDescription());
            }
            if (in.getAssignedTo() != null) {
                t.setAssignedTo(in.getAssignedTo().trim().toLowerCase());
            }
            if (in.getPriority() != null && VALID_PRIORITIES.contains(in.getPriority())) {
                t.setPriority(in.getPriority());
            }
            if (in.getDeadline() != null) {
                t.setDeadline(in.getDeadline());
            }
            if (in.getProjectId() != null && projects.existsById(in.getProjectId())) {
                t.setProjectId(in.getProjectId());
            }
        }
        if (in.getStatus() != null && VALID_TASK_STATUSES.contains(in.getStatus())) {
            t.setStatus(in.getStatus());
        }
        Task saved = tasks.save(t);
        logActivity(u, "TASK_UPDATED", u.getName() + " marked \"" + saved.getTitle() + "\" as " + saved.getStatus().replace('_', ' ') + ".",
                "TASK", saved.getId(), saved.getAssignedTo());
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<?> deleteTask(@PathVariable Long id, HttpSession s) {
        User u = current(s);
        if (!isManager(u)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Manager access required."));
        }
        Task t = tasks.findById(id).orElse(null);
        if (t == null) {
            return ResponseEntity.notFound().build();
        }
        tasks.deleteById(id);
        logActivity(u, "TASK_DELETED", u.getName() + " deleted task \"" + t.getTitle() + "\".",
                "TASK", id, t.getAssignedTo());
        return ResponseEntity.ok(Map.of("message", "Task deleted successfully."));
    }

    // --- Dashboards, Progress Reports, Activity & Settings ---

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(HttpSession s) {
        User u = current(s);
        List<Project> ps = visibleProjectsFor(u);
        List<Task> ts = visibleTasksFor(u);
        long totalTasks = ts.size();
        long completedTasks = ts.stream().filter(t -> "COMPLETED".equals(t.getStatus())).count();
        long pendingTasks = ts.stream().filter(t -> "TODO".equals(t.getStatus())).count();
        long inProgressTasks = ts.stream().filter(t -> "IN_PROGRESS".equals(t.getStatus())).count();
        long completionRate = totalTasks == 0 ? 0 : Math.round((completedTasks * 100.0) / totalTasks);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalProjects", (long) ps.size());
        m.put("totalTasks", totalTasks);
        m.put("completedTasks", completedTasks);
        m.put("pendingTasks", pendingTasks);
        m.put("inProgressTasks", inProgressTasks);
        m.put("completionRate", completionRate);

        if (isManager(u)) {
            List<User> allUsers = users.findAll();
            m.put("totalUsers", (long) allUsers.size());
            m.put("totalActivities", activities.count());
            m.put("projectsByStatus", Map.of(
                    "PLANNED", ps.stream().filter(p -> "PLANNED".equals(p.getStatus())).count(),
                    "IN_PROGRESS", ps.stream().filter(p -> "IN_PROGRESS".equals(p.getStatus())).count(),
                    "COMPLETED", ps.stream().filter(p -> "COMPLETED".equals(p.getStatus())).count()
            ));
            m.put("tasksByPriority", Map.of(
                    "HIGH", ts.stream().filter(t -> "HIGH".equals(t.getPriority())).count(),
                    "MEDIUM", ts.stream().filter(t -> "MEDIUM".equals(t.getPriority())).count(),
                    "LOW", ts.stream().filter(t -> "LOW".equals(t.getPriority())).count()
            ));
            m.put("usersByRole", Map.of(
                    "ADMIN", allUsers.stream().filter(x -> "ADMIN".equals(x.getRole())).count(),
                    "PROJECT_MANAGER", allUsers.stream().filter(x -> "PROJECT_MANAGER".equals(x.getRole())).count(),
                    "TEAM_MEMBER", allUsers.stream().filter(x -> "TEAM_MEMBER".equals(x.getRole())).count()
            ));
        }
        return m;
    }

    @GetMapping("/reports/progress")
    public ResponseEntity<?> progressReports(HttpSession s) {
        User u = current(s);
        if (!isManager(u)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Manager access required."));
        }
        List<Project> allProjects = projects.findAll();
        List<Task> allTasks = tasks.findAll();
        List<User> allUsers = users.findAll();

        List<Map<String, Object>> projectReports = new ArrayList<>();
        for (Project p : allProjects) {
            List<Task> pTasks = allTasks.stream().filter(t -> Objects.equals(t.getProjectId(), p.getId())).toList();
            long total = pTasks.size();
            long done = pTasks.stream().filter(t -> "COMPLETED".equals(t.getStatus())).count();
            long active = pTasks.stream().filter(t -> "IN_PROGRESS".equals(t.getStatus())).count();
            long todo = pTasks.stream().filter(t -> "TODO".equals(t.getStatus())).count();
            long percent = total == 0 ? ("COMPLETED".equals(p.getStatus()) ? 100 : 0) : Math.round((done * 100.0) / total);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", p.getId());
            row.put("name", p.getName());
            row.put("status", p.getStatus());
            row.put("startDate", p.getStartDate());
            row.put("endDate", p.getEndDate());
            row.put("totalTasks", total);
            row.put("completedTasks", done);
            row.put("inProgressTasks", active);
            row.put("todoTasks", todo);
            row.put("progressPercent", percent);
            projectReports.add(row);
        }

        List<Map<String, Object>> memberReports = new ArrayList<>();
        for (User member : allUsers) {
            if (!"TEAM_MEMBER".equals(member.getRole()) && !"PROJECT_MANAGER".equals(member.getRole())) {
                continue;
            }
            List<Task> mTasks = allTasks.stream()
                    .filter(t -> t.getAssignedTo() != null && t.getAssignedTo().equalsIgnoreCase(member.getEmail()))
                    .toList();
            long total = mTasks.size();
            long done = mTasks.stream().filter(t -> "COMPLETED".equals(t.getStatus())).count();
            long active = mTasks.stream().filter(t -> "IN_PROGRESS".equals(t.getStatus())).count();
            long todo = mTasks.stream().filter(t -> "TODO".equals(t.getStatus())).count();
            long rate = total == 0 ? 0 : Math.round((done * 100.0) / total);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", member.getId());
            row.put("name", member.getName());
            row.put("email", member.getEmail());
            row.put("role", member.getRole());
            row.put("assignedTasks", total);
            row.put("completedTasks", done);
            row.put("inProgressTasks", active);
            row.put("todoTasks", todo);
            row.put("completionRate", rate);
            memberReports.add(row);
        }

        return ResponseEntity.ok(Map.of("projects", projectReports, "members", memberReports));
    }

    @GetMapping("/activity")
    public List<ActivityLog> activityFeed(HttpSession s) {
        User u = current(s);
        if (isManager(u)) {
            return activities.findTop30ByOrderByIdDesc();
        }
        return activities.findTop30ByActorEmailIgnoreCaseOrRelatedEmailIgnoreCaseOrderByIdDesc(u.getEmail(), u.getEmail());
    }

    @GetMapping("/settings")
    public Map<String, String> getSettings() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("siteName", getSetting("siteName", "ProjectPilot"));
        m.put("teamName", getSetting("teamName", "The Semicolons"));
        m.put("allowRegistration", getSetting("allowRegistration", "true"));
        m.put("defaultTaskPriority", getSetting("defaultTaskPriority", "MEDIUM"));
        m.put("maintenanceNotice", getSetting("maintenanceNotice", ""));
        return m;
    }

    @PutMapping("/settings")
    public ResponseEntity<?> updateSettings(@RequestBody Map<String, String> d, HttpSession s) {
        User actor = current(s);
        if (!isAdmin(actor)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin access required."));
        }
        String siteName = d.getOrDefault("siteName", getSetting("siteName", "ProjectPilot")).trim();
        String teamName = d.getOrDefault("teamName", getSetting("teamName", "The Semicolons")).trim();
        String allowRegistration = "false".equalsIgnoreCase(d.getOrDefault("allowRegistration", "true")) ? "false" : "true";
        String defaultTaskPriority = d.getOrDefault("defaultTaskPriority", "MEDIUM").trim().toUpperCase();
        String maintenanceNotice = d.getOrDefault("maintenanceNotice", "").trim();

        if (siteName.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Application name cannot be empty."));
        }
        if (!VALID_PRIORITIES.contains(defaultTaskPriority)) {
            defaultTaskPriority = "MEDIUM";
        }

        saveSetting("siteName", siteName);
        saveSetting("teamName", teamName.isBlank() ? "The Semicolons" : teamName);
        saveSetting("allowRegistration", allowRegistration);
        saveSetting("defaultTaskPriority", defaultTaskPriority);
        saveSetting("maintenanceNotice", maintenanceNotice);

        logActivity(actor, "SETTINGS_UPDATED", "Admin updated system-wide settings.", "SETTINGS", null, actor.getEmail());
        return ResponseEntity.ok(Map.of("message", "System settings updated successfully.", "settings", getSettings()));
    }
}

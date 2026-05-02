package com.portfolio.backend;

import jakarta.annotation.PostConstruct;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api")
@CrossOrigin(originPatterns = {
        "http://localhost:*",
        "http://127.0.0.1:*",
        "https://*.vercel.app",
        "https://fsad-project-db6z.vercel.app",
        "https://fsad-project-xi.vercel.app"
})
public class ApiController {
    private final Map<String, Map<String, Object>> users = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> projects = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> errors = new ConcurrentHashMap<>();

    @PostConstruct
    void seedData() {
        addUser(user("a1", "admin", "Admin User", "admin@college.edu", "admin123", "AU", null, null));
        addUser(user("f1", "faculty", "Dr. Sarah Johnson", "sarah@college.edu", "faculty123", "SJ", null, "Computer Science"));
        addUser(user("f2", "faculty", "Prof. Mark Lee", "mark@college.edu", "faculty123", "ML", null, "Software Engineering"));
        addUser(user("s1", "student", "Arjun Sharma", "arjun@student.edu", "student123", "AS", "CS2021001", null));
        addUser(user("s2", "student", "Priya Patel", "priya@student.edu", "student123", "PP", "CS2021002", null));
        addUser(user("s3", "student", "Ravi Kumar", "ravi@student.edu", "student123", "RK", "CS2021003", null));

        addProject(project(
                "p1", "s1", "AI Chatbot System",
                "A conversational AI using NLP to handle customer queries automatically.",
                "Python, TensorFlow, Flask", "evaluated", "2024-12-10T10:00:00Z",
                "chatbot_report.pdf",
                evaluation(88, "Excellent implementation of NLP concepts. The UI could be improved.",
                        rubric(18, 22, 16, 15, 17), "f1", "2024-12-15T09:00:00Z")
        ));
        addProject(project(
                "p2", "s2", "E-Commerce Platform",
                "Full-stack online store with cart, payment integration, and admin panel.",
                "React, Node.js, MongoDB", "submitted", "2024-12-12T14:00:00Z",
                "ecommerce_docs.zip", null
        ));
        addProject(project(
                "p3", "s3", "IoT Smart Home Dashboard",
                "Real-time IoT sensor monitoring dashboard with alert notifications.",
                "React, MQTT, Raspberry Pi", "draft", null, null, null
        ));
    }

    @PostMapping("/login")
    ResponseEntity<?> login(@RequestBody Map<String, Object> body) {
        String email = text(body.get("email"));
        String password = text(body.get("password"));

        Optional<Map<String, Object>> found = users.values().stream()
                .filter(u -> Objects.equals(text(u.get("email")), email))
                .filter(u -> Objects.equals(text(u.get("password")), password))
                .findFirst();

        if (found.isEmpty()) {
            logError("Failed login attempt for " + (email.isBlank() ? "unknown email" : email));
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid email or password."));
        }

        Map<String, Object> safeUser = withoutPassword(found.get());
        return ResponseEntity.ok(Map.of(
                "token", "demo-token-" + safeUser.get("id"),
                "user", safeUser
        ));
    }

    @PostMapping("/register")
    ResponseEntity<?> register(@RequestBody Map<String, Object> body) {
        String name = text(body.get("name"));
        String email = text(body.get("email"));
        String password = text(body.get("password"));
        String role = text(body.getOrDefault("role", "student")).toLowerCase();

        if (name.isBlank() || email.isBlank() || password.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Name, email, and password are required."));
        }
        boolean exists = users.values().stream().anyMatch(u -> Objects.equals(text(u.get("email")), email));
        if (exists) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Email already exists."));
        }

        String id = text(body.get("id"));
        if (id.isBlank()) {
            id = role.substring(0, 1) + System.currentTimeMillis();
        }
        Map<String, Object> newUser = new LinkedHashMap<>(body);
        newUser.put("id", id);
        newUser.put("role", role);
        newUser.put("avatar", text(body.get("avatar")).isBlank() ? initials(name) : text(body.get("avatar")));
        addUser(newUser);

        return ResponseEntity.status(HttpStatus.CREATED).body(withoutPassword(newUser));
    }

    @GetMapping("/users")
    List<Map<String, Object>> getUsers() {
        return users.values().stream()
                .map(this::withoutPassword)
                .sorted(Comparator.comparing(u -> text(u.get("name"))))
                .toList();
    }

    @DeleteMapping("/users/{id}")
    ResponseEntity<?> deleteUser(@PathVariable String id) {
        Map<String, Object> removed = users.remove(id);
        if (removed == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "User not found."));
        }
        return ResponseEntity.ok(Map.of("message", "User removed."));
    }

    @GetMapping("/projects")
    List<Map<String, Object>> getProjects() {
        return projects.values().stream()
                .sorted(Comparator.comparing(p -> text(p.get("submittedAt")), Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @GetMapping("/projects/student/{studentId}")
    List<Map<String, Object>> getStudentProjects(@PathVariable String studentId) {
        return projects.values().stream()
                .filter(p -> Objects.equals(text(p.get("studentId")), studentId))
                .sorted(Comparator.comparing(p -> text(p.get("submittedAt")), Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @PostMapping("/projects")
    ResponseEntity<?> createProject(@RequestBody Map<String, Object> body) {
        Map<String, Object> project = normalizeProject(body);
        String id = text(project.get("id"));
        if (id.isBlank()) {
            id = "p" + System.currentTimeMillis();
            project.put("id", id);
        }
        if (text(project.get("title")).isBlank() || text(project.get("studentId")).isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Project title and studentId are required."));
        }
        addProject(project);
        return ResponseEntity.status(HttpStatus.CREATED).body(project);
    }

    @PutMapping("/projects/{id}")
    ResponseEntity<?> updateProject(@PathVariable String id, @RequestBody Map<String, Object> body) {
        if (!projects.containsKey(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Project not found."));
        }
        Map<String, Object> project = normalizeProject(body);
        project.put("id", id);
        addProject(project);
        return ResponseEntity.ok(project);
    }

    @GetMapping("/errors")
    List<Map<String, Object>> getErrors() {
        return errors.values().stream()
                .sorted(Comparator.comparing(e -> text(e.get("timestamp")), Comparator.reverseOrder()))
                .toList();
    }

    @PostMapping("/errors")
    ResponseEntity<?> createError(@RequestBody Map<String, Object> body) {
        String message = text(body.get("message"));
        if (message.isBlank()) {
            message = "Unknown platform error";
        }
        Map<String, Object> error = logError(message);
        return ResponseEntity.status(HttpStatus.CREATED).body(error);
    }

    @PutMapping("/errors/{id}/resolve")
    ResponseEntity<?> resolveError(@PathVariable String id) {
        Map<String, Object> error = errors.get(id);
        if (error == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Error not found."));
        }
        error.put("resolved", true);
        return ResponseEntity.ok(error);
    }

    @DeleteMapping("/errors/resolved")
    ResponseEntity<?> clearResolvedErrors() {
        errors.values().removeIf(e -> Boolean.TRUE.equals(e.get("resolved")));
        return ResponseEntity.ok(Map.of("message", "Resolved errors cleared."));
    }

    private Map<String, Object> normalizeProject(Map<String, Object> raw) {
        Map<String, Object> project = new LinkedHashMap<>(raw);
        project.putIfAbsent("status", "submitted");
        project.putIfAbsent("submittedAt", Instant.now().toString());
        project.putIfAbsent("fileUrl", null);
        project.putIfAbsent("fileName", null);
        project.putIfAbsent("milestones", defaultMilestones());

        Object evaluationValue = project.get("evaluation");
        if (evaluationValue instanceof Map<?, ?> evaluation) {
            project.put("evaluation", normalizeEvaluation(evaluation));
        }
        return project;
    }

    private Map<String, Object> normalizeEvaluation(Map<?, ?> raw) {
        Map<String, Object> evaluation = new LinkedHashMap<>();
        raw.forEach((key, value) -> evaluation.put(String.valueOf(key), value));

        Object marks = evaluation.get("marks");
        if (marks instanceof Map<?, ?> marksMap) {
            Map<String, Object> rubric = new LinkedHashMap<>();
            marksMap.forEach((key, value) -> rubric.put(String.valueOf(key), toInt(value)));
            evaluation.put("rubric", rubric);
            evaluation.put("marks", rubric.values().stream().mapToInt(this::toInt).sum());
        } else {
            evaluation.put("marks", toInt(marks));
            evaluation.putIfAbsent("rubric", rubric(0, 0, 0, 0, 0));
        }

        evaluation.putIfAbsent("feedback", "");
        evaluation.putIfAbsent("evaluatedBy", "");
        evaluation.putIfAbsent("evaluatedAt", Instant.now().toString());
        return evaluation;
    }

    private Map<String, Object> user(String id, String role, String name, String email, String password,
                                     String avatar, String rollNo, String department) {
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("id", id);
        user.put("role", role);
        user.put("name", name);
        user.put("email", email);
        user.put("password", password);
        user.put("avatar", avatar);
        if (rollNo != null) {
            user.put("rollNo", rollNo);
        }
        if (department != null) {
            user.put("department", department);
        }
        return user;
    }

    private Map<String, Object> project(String id, String studentId, String title, String description,
                                        String tech, String status, String submittedAt, String fileName,
                                        Map<String, Object> evaluation) {
        Map<String, Object> project = new LinkedHashMap<>();
        project.put("id", id);
        project.put("studentId", studentId);
        project.put("title", title);
        project.put("description", description);
        project.put("tech", tech);
        project.put("status", status);
        project.put("submittedAt", submittedAt);
        project.put("fileUrl", null);
        project.put("fileName", fileName);
        project.put("milestones", defaultMilestones());
        project.put("evaluation", evaluation);
        return project;
    }

    private Map<String, Object> evaluation(int marks, String feedback, Map<String, Object> rubric,
                                           String evaluatedBy, String evaluatedAt) {
        Map<String, Object> evaluation = new LinkedHashMap<>();
        evaluation.put("marks", marks);
        evaluation.put("feedback", feedback);
        evaluation.put("rubric", rubric);
        evaluation.put("evaluatedBy", evaluatedBy);
        evaluation.put("evaluatedAt", evaluatedAt);
        return evaluation;
    }

    private Map<String, Object> rubric(int innovation, int technical, int presentation, int documentation, int teamwork) {
        Map<String, Object> rubric = new LinkedHashMap<>();
        rubric.put("innovation", innovation);
        rubric.put("technical", technical);
        rubric.put("presentation", presentation);
        rubric.put("documentation", documentation);
        rubric.put("teamwork", teamwork);
        return rubric;
    }

    private List<Map<String, Object>> defaultMilestones() {
        List<Map<String, Object>> milestones = new ArrayList<>();
        milestones.add(milestone("Proposal", true));
        milestones.add(milestone("Design", true));
        milestones.add(milestone("Development", true));
        milestones.add(milestone("Testing", false));
        return milestones;
    }

    private Map<String, Object> milestone(String title, boolean done) {
        Map<String, Object> milestone = new LinkedHashMap<>();
        milestone.put("title", title);
        milestone.put("done", done);
        return milestone;
    }

    private void addUser(Map<String, Object> user) {
        users.put(text(user.get("id")), user);
    }

    private void addProject(Map<String, Object> project) {
        projects.put(text(project.get("id")), project);
    }

    private Map<String, Object> logError(String message) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("id", UUID.randomUUID().toString());
        error.put("message", message);
        error.put("timestamp", Instant.now().toString());
        error.put("resolved", false);
        errors.put(text(error.get("id")), error);
        return error;
    }

    private Map<String, Object> withoutPassword(Map<String, Object> source) {
        Map<String, Object> safe = new LinkedHashMap<>(source);
        safe.remove("password");
        return safe;
    }

    private String initials(String name) {
        String[] parts = name.trim().split("\\s+");
        StringBuilder value = new StringBuilder();
        for (String part : parts) {
            if (!part.isBlank()) {
                value.append(part.charAt(0));
            }
            if (value.length() == 2) {
                break;
            }
        }
        return value.toString().toUpperCase();
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private int toInt(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(text(value));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}

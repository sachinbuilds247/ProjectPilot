package com.projectmanagement.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "activity_logs")
public class ActivityLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String actorEmail;

    private String actorName;

    @Column(nullable = false)
    private String action;

    @Column(nullable = false, length = 500)
    private String message;

    private String targetType;
    private Long targetId;
    private String relatedEmail;
    private String createdAt;

    public ActivityLog() {}

    public ActivityLog(String actorEmail, String actorName, String action, String message,
                       String targetType, Long targetId, String relatedEmail) {
        this.actorEmail = actorEmail;
        this.actorName = actorName;
        this.action = action;
        this.message = message;
        this.targetType = targetType;
        this.targetId = targetId;
        this.relatedEmail = relatedEmail;
        this.createdAt = Instant.now().toString();
    }

    public Long getId() { return id; }
    public String getActorEmail() { return actorEmail; }
    public String getActorName() { return actorName; }
    public String getAction() { return action; }
    public String getMessage() { return message; }
    public String getTargetType() { return targetType; }
    public Long getTargetId() { return targetId; }
    public String getRelatedEmail() { return relatedEmail; }
    public String getCreatedAt() { return createdAt; }
}

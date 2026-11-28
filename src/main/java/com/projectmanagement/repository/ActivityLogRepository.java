package com.projectmanagement.repository;

import com.projectmanagement.model.ActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    List<ActivityLog> findTop30ByOrderByIdDesc();
    List<ActivityLog> findTop30ByActorEmailIgnoreCaseOrRelatedEmailIgnoreCaseOrderByIdDesc(String actorEmail, String relatedEmail);
}

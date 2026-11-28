package com.projectmanagement.repository;
import com.projectmanagement.model.Task; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface TaskRepository extends JpaRepository<Task,Long>{ List<Task> findByAssignedToIgnoreCase(String email); long countByStatus(String status); }

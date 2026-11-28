package com.projectmanagement.model;
import jakarta.persistence.*;
@Entity
public class Task {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private String title;
 @Column(length=2000) private String description;
 private String assignedTo; private String priority; private String deadline; private String status; private Long projectId;
 public Task(){}
 public Long getId(){return id;} public String getTitle(){return title;} public String getDescription(){return description;}
 public String getAssignedTo(){return assignedTo;} public String getPriority(){return priority;} public String getDeadline(){return deadline;}
 public String getStatus(){return status;} public Long getProjectId(){return projectId;}
 public void setTitle(String v){title=v;} public void setDescription(String v){description=v;} public void setAssignedTo(String v){assignedTo=v;}
 public void setPriority(String v){priority=v;} public void setDeadline(String v){deadline=v;} public void setStatus(String v){status=v;} public void setProjectId(Long v){projectId=v;}
}

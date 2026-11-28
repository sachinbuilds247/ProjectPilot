package com.projectmanagement.model;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.persistence.*;
@Entity
public class Project {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @JsonAlias("title")
 @Column(nullable=false) private String name;
 @Column(length=2000) private String description;
 private String startDate; private String endDate; private String status;
 private String ownerEmail;
 public Project(){}
 public Long getId(){return id;} public String getName(){return name;} public String getDescription(){return description;}
 public String getStartDate(){return startDate;} public String getEndDate(){return endDate;} public String getStatus(){return status;} public String getOwnerEmail(){return ownerEmail;}
 public void setName(String v){name=v;} public void setDescription(String v){description=v;} public void setStartDate(String v){startDate=v;}
 public void setEndDate(String v){endDate=v;} public void setStatus(String v){status=v;} public void setOwnerEmail(String v){ownerEmail=v;}
}

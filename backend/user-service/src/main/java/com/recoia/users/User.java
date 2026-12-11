package com.recoia.users;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="users") public class User {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=120) public String fullName;
 @Column(nullable=false,unique=true,length=180) public String email;
 @Column(nullable=false) public String passwordHash;
 @Column(nullable=false,length=20) public String role="STUDENT";
 @Column(length=1000) public String interests="";
 @Column(length=120) public String studyProgram;
 @Column(length=10) public String preferredLanguage="fr";
 public Instant createdAt=Instant.now();
}

package com.recoia.interactions;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="interactions",indexes={@Index(columnList="studentId"),@Index(columnList="bookId")}) public class Interaction { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id; @Column(nullable=false) public Long studentId; @Column(nullable=false) public Long bookId; @Column(nullable=false,length=30) public String type; public Integer rating; @Column(length=3000) public String comment; public Boolean accepted; public Instant createdAt=Instant.now(); }

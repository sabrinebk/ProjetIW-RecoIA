package com.recoia.interactions;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InteractionRepository extends JpaRepository<Interaction, Long> {
    List<Interaction> findByStudentId(Long studentId);
    List<Interaction> findByBookId(Long bookId);
    Optional<Interaction> findFirstByStudentIdAndBookIdAndType(Long studentId, Long bookId, String type);
    long deleteByStudentIdAndBookIdAndType(Long studentId, Long bookId, String type);
}
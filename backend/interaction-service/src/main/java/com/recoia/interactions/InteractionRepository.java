package com.recoia.interactions;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface InteractionRepository extends JpaRepository<Interaction,Long>{List<Interaction> findByStudentId(Long studentId);List<Interaction> findByBookId(Long bookId);}

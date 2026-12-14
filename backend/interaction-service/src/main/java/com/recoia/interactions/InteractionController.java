package com.recoia.interactions;

import org.springframework.web.bind.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.client.RestClient;
import java.util.*;

@RestController
@RequestMapping("/api/interactions")
public class InteractionController {
    private static final Logger log = LoggerFactory.getLogger(InteractionController.class);
    private final InteractionRepository repo;
    private final RestClient users = RestClient.builder()
        .baseUrl(System.getenv().getOrDefault("USER_URL", "http://localhost:8081"))
        .build();

    public InteractionController(InteractionRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public List<Interaction> all() {
        return repo.findAll();
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Interaction i) {
        if (i.studentId == null || i.bookId == null || i.type == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "studentId, bookId et type requis"));
        }
        if ("RATING".equals(i.type) && (i.rating == null || i.rating < 1 || i.rating > 5)) {
            return ResponseEntity.badRequest().body(Map.of("error", "La note doit être entre 1 et 5"));
        }
        if ("COMMENT".equals(i.type) && (i.comment == null || i.comment.isBlank())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le commentaire ne peut pas être vide"));
        }
        if ("FAVORITE".equals(i.type)) {
            return addFavorite(i.studentId, i.bookId);
        }
        if ("RATING".equals(i.type)) {
            var existing = repo.findFirstByStudentIdAndBookIdAndType(i.studentId, i.bookId, "RATING");
            if (existing.isPresent()) {
                Interaction old = existing.get();
                old.rating = i.rating;
                return ResponseEntity.ok(repo.save(old));
            }
        }
        i.id = null;
        return ResponseEntity.status(HttpStatus.CREATED).body(repo.save(i));
    }

    @GetMapping("/students/{id}")
    public List<Interaction> byStudent(@PathVariable("id") Long id) {
        return repo.findByStudentId(id);
    }

    @GetMapping("/books/{id}")
    public List<Map<String, Object>> byBook(@PathVariable("id") Long id) {
        return repo.findByBookId(id).stream()
            .filter(i -> "COMMENT".equals(i.type) || "RATING".equals(i.type))
            .sorted(Comparator.comparing((Interaction i) -> i.createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())))
            .map(i -> {
                String name = "Lecteur #" + i.studentId;
                try {
                    Map<?, ?> user = users.get().uri("/api/users/{id}", i.studentId)
                        .retrieve().body(Map.class);
                    if (user != null) name = Objects.toString(user.get("fullName"), name);
                } catch (Exception ex) {
                    log.warn("Unable to resolve display name for studentId={} while loading book reviews", i.studentId, ex);
                }
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", i.id);
                row.put("studentId", i.studentId);
                row.put("userName", name);
                row.put("bookId", i.bookId);
                row.put("type", i.type);
                row.put("rating", i.rating);
                row.put("comment", i.comment);
                row.put("createdAt", i.createdAt);
                return row;
            }).toList();
    }

    @PostMapping("/feedback")
    public ResponseEntity<?> feedback(@RequestBody Map<String, Object> b) {
        Interaction i = new Interaction();
        i.studentId = Long.valueOf(b.get("studentId").toString());
        i.bookId = Long.valueOf(b.get("bookId").toString());
        i.type = "RECOMMENDATION_FEEDBACK";
        i.accepted = Boolean.valueOf(b.get("accepted").toString());
        return ResponseEntity.status(HttpStatus.CREATED).body(repo.save(i));
    }

    @GetMapping("/favorites/{studentId}")
    public List<Interaction> favorites(@PathVariable("studentId") Long studentId) {
        return repo.findByStudentId(studentId).stream()
            .filter(i -> "FAVORITE".equals(i.type))
            .sorted(Comparator.comparing((Interaction i) -> i.createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())))
            .toList();
    }

    @PostMapping("/favorites/{studentId}/{bookId}")
    public ResponseEntity<?> addFavorite(@PathVariable("studentId") Long studentId, @PathVariable("bookId") Long bookId) {
        if (studentId == null || bookId == null || studentId <= 0 || bookId <= 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "Identifiants utilisateur et livre invalides"));
        }
        var existing = repo.findFirstByStudentIdAndBookIdAndType(studentId, bookId, "FAVORITE");
        if (existing.isPresent()) return ResponseEntity.ok(existing.get());

        Interaction favorite = new Interaction();
        favorite.studentId = studentId;
        favorite.bookId = bookId;
        favorite.type = "FAVORITE";
        return ResponseEntity.status(HttpStatus.CREATED).body(repo.save(favorite));
    }

    @DeleteMapping("/favorites/{studentId}/{bookId}")
    public ResponseEntity<Void> removeFavorite(@PathVariable("studentId") Long studentId, @PathVariable("bookId") Long bookId) {
        long deleted = repo.deleteByStudentIdAndBookIdAndType(studentId, bookId, "FAVORITE");
        return deleted > 0 ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
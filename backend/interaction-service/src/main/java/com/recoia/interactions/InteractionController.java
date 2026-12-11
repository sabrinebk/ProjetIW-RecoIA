package com.recoia.interactions;
import org.springframework.web.bind.annotation.*; import org.springframework.http.*; import java.util.*;
@RestController @RequestMapping("/api/interactions")
public class InteractionController {
 private final InteractionRepository repo; public InteractionController(InteractionRepository repo){this.repo=repo;}
 @GetMapping public List<Interaction> all(){return repo.findAll();}
 @PostMapping public ResponseEntity<?> create(@RequestBody Interaction i){if(i.studentId==null||i.bookId==null||i.type==null)return ResponseEntity.badRequest().body(Map.of("error","studentId, bookId et type requis"));if("RATING".equals(i.type)&&(i.rating==null||i.rating<1||i.rating>5))return ResponseEntity.badRequest().body(Map.of("error","La note doit être entre 1 et 5"));i.id=null;return ResponseEntity.status(201).body(repo.save(i));}
 @GetMapping("/students/{id}") public List<Interaction> byStudent(@PathVariable Long id){return repo.findByStudentId(id);}
 @GetMapping("/books/{id}") public List<Interaction> byBook(@PathVariable Long id){return repo.findByBookId(id);}
 @PostMapping("/feedback") public ResponseEntity<?> feedback(@RequestBody Map<String,Object> b){Interaction i=new Interaction();i.studentId=Long.valueOf(b.get("studentId").toString());i.bookId=Long.valueOf(b.get("bookId").toString());i.type="RECOMMENDATION_FEEDBACK";i.accepted=Boolean.valueOf(b.get("accepted").toString());return ResponseEntity.status(201).body(repo.save(i));}
 @GetMapping("/favorites/{studentId}") public List<Interaction> favorites(@PathVariable Long studentId){return repo.findByStudentId(studentId).stream().filter(i->"FAVORITE".equals(i.type)).toList();}
}

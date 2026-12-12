package com.recoia.users;
import org.springframework.web.bind.annotation.*; import org.springframework.http.*; import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder; import java.util.*;
@RestController @RequestMapping("/api")
public class UserController {
 private final UserRepository users; private final JwtService jwt; private final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder();
 public UserController(UserRepository users,JwtService jwt){this.users=users;this.jwt=jwt;}
 public record RegisterRequest(String fullName,String email,String password,String interests,String studyProgram,String preferredLanguage){}
 @PostMapping("/auth/register") public ResponseEntity<?> register(@RequestBody RegisterRequest r){
  if(r.fullName()==null||r.email()==null||r.password()==null||r.password().length()<8)return ResponseEntity.badRequest().body(Map.of("error","Nom, email et mot de passe (8 caractères minimum) requis"));
  if(users.existsByEmail(r.email().toLowerCase()))return ResponseEntity.status(409).body(Map.of("error","Email déjà utilisé"));
  User u=new User();u.fullName=r.fullName();u.email=r.email().toLowerCase();u.passwordHash=encoder.encode(r.password());u.interests=Objects.toString(r.interests(),"");u.studyProgram=r.studyProgram();u.preferredLanguage=Objects.toString(r.preferredLanguage(),"fr");
  User saved=users.save(u); return ResponseEntity.status(201).body(view(saved));
 }
 @PostMapping("/auth/login") public ResponseEntity<?> login(@RequestBody Map<String,String> r){
  var u=users.findByEmail(Objects.toString(r.get("email"),"").toLowerCase());
  if(u.isEmpty()||!encoder.matches(Objects.toString(r.get("password"),""),u.get().passwordHash))return ResponseEntity.status(401).body(Map.of("error","Identifiants invalides"));
  return ResponseEntity.ok(Map.of("userId",u.get().id,"fullName",u.get().fullName,"email",u.get().email,"role",u.get().role,"token",jwt.issue(u.get().email,u.get().role)));
 }
 @GetMapping("/users/{id}") public ResponseEntity<?> get(@PathVariable Long id){return users.findById(id).<ResponseEntity<?>>map(u->ResponseEntity.ok(view(u))).orElseGet(()->ResponseEntity.<Map<String,Object>>notFound().build());}
 @GetMapping("/users") public List<Map<String,Object>> list(){return users.findAll().stream().map(this::view).toList();}
 private Map<String,Object> view(User u){return Map.of("id",u.id,"fullName",u.fullName,"email",u.email,"role",u.role,"interests",Objects.toString(u.interests,""),"studyProgram",Objects.toString(u.studyProgram,""),"preferredLanguage",Objects.toString(u.preferredLanguage,"fr"));}
 @PutMapping("/users/{id}/interests") public ResponseEntity<?> interests(@PathVariable Long id,@RequestBody Map<String,String> body){return users.findById(id).map(u->{u.interests=Objects.toString(body.get("interests"),"");u.studyProgram=Objects.toString(body.get("studyProgram"),u.studyProgram);u.preferredLanguage=Objects.toString(body.get("preferredLanguage"),u.preferredLanguage);return ResponseEntity.ok(view(users.save(u)));}).orElseGet(()->ResponseEntity.<Map<String,Object>>notFound().build());}
}

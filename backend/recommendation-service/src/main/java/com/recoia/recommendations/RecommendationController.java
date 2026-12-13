package com.recoia.recommendations;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import java.util.*;
@RestController @RequestMapping("/api/recommendations")
public class RecommendationController {
 private final RestClient ai=RestClient.builder().baseUrl(System.getenv().getOrDefault("AI_URL","http://localhost:8000")).build();
 private final RestClient catalog=RestClient.builder().baseUrl(System.getenv().getOrDefault("CATALOG_URL","http://localhost:8082")).build();
 private final RestClient interactions=RestClient.builder().baseUrl(System.getenv().getOrDefault("INTERACTION_URL","http://localhost:8083")).build();
 private final RestClient users=RestClient.builder().baseUrl(System.getenv().getOrDefault("USER_URL","http://localhost:8081")).build();
 private final AiGrpcClient grpc;
 public RecommendationController(AiGrpcClient grpc){this.grpc=grpc;}
 @GetMapping("/{studentId}") public Object recommend(@PathVariable Long studentId,@RequestParam(defaultValue="12") int limit){
  // Recommendations are served by the AI HTTP API; gRPC health must not block this endpoint.
  List<?> books=catalog.get().uri("/api/books").retrieve().body(List.class);
  // The AI service needs the global interaction history to compare readers and build collaborative recommendations.\n  List<?> history=interactions.get().uri("/api/interactions").retrieve().body(List.class);
  Map<?,?> profile=users.get().uri("/api/users/{id}",studentId).retrieve().body(Map.class);
  Map<String,Object> request=new HashMap<>(); request.put("student_id",studentId); request.put("limit",Math.max(1,Math.min(limit,50)));
  request.put("interests",Objects.toString(profile.get("interests"),"")); request.put("books",books); request.put("interactions",history);
  return ai.post().uri("/recommend").body(request).retrieve().body(Object.class);
 }
 @PostMapping("/reindex") public Object reindex(){return ai.post().uri("/reindex").retrieve().body(Object.class);}
}

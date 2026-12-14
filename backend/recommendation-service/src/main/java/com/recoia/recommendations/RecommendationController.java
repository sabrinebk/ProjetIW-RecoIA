package com.recoia.recommendations;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.*;
@RestController @RequestMapping("/api/recommendations")
public class RecommendationController {
 private static final Logger log=LoggerFactory.getLogger(RecommendationController.class);
 private final RestClient ai=RestClient.builder().baseUrl(System.getenv().getOrDefault("AI_URL","http://localhost:8000")).build();
 private final RestClient catalog=RestClient.builder().baseUrl(System.getenv().getOrDefault("CATALOG_URL","http://localhost:8082")).build();
 private final RestClient interactions=RestClient.builder().baseUrl(System.getenv().getOrDefault("INTERACTION_URL","http://localhost:8083")).build();
 private final RestClient users=RestClient.builder().baseUrl(System.getenv().getOrDefault("USER_URL","http://localhost:8081")).build();
 private final AiGrpcClient grpc;
 public RecommendationController(AiGrpcClient grpc){this.grpc=grpc;}
 @GetMapping("/{studentId}") public Object recommend(@PathVariable("studentId") Long studentId,@RequestParam(name="limit",defaultValue="12") int limit){
  try {
   // Recommendations are served by the AI HTTP API; gRPC health must not block this endpoint.
   List<?> books=catalog.get().uri("/api/books").retrieve().body(List.class);
   // The AI service needs the global interaction history to compare readers and build collaborative recommendations.
   List<?> history=interactions.get().uri("/api/interactions").retrieve().body(List.class);
   Map<?,?> profile=users.get().uri("/api/users/{id}",studentId).retrieve().body(Map.class);
   Map<String,Object> request=new HashMap<>(); request.put("student_id",studentId); request.put("limit",Math.max(1,Math.min(limit,50)));
   request.put("interests",Objects.toString(profile.get("interests"),"")); request.put("books",books); request.put("interactions",history);
   return ai.post().uri("/recommend").body(request).retrieve().body(Object.class);
  } catch (RestClientException ex) {
   log.error("Recommendation pipeline failed for studentId={}. Check Catalog (8082), Interaction (8083), User (8081), and AI HTTP (8000).",studentId,ex);
   throw ex;
  }
 }
 @PostMapping("/reindex") public Object reindex(){
  try { return ai.post().uri("/reindex").retrieve().body(Object.class); }
  catch (RestClientException ex) { log.error("AI reindex request failed. Check AI HTTP service on port 8000.",ex); throw ex; }
 }
}

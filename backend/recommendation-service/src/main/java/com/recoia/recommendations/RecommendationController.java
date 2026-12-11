package com.recoia.recommendations;
import org.springframework.web.bind.annotation.*; import org.springframework.web.client.RestClient; import java.util.*;
@RestController @RequestMapping("/api/recommendations")
public class RecommendationController {
 private final RestClient ai=RestClient.builder().baseUrl(System.getenv().getOrDefault("AI_URL","http://localhost:8000")).build();
 @GetMapping("/{studentId}") public Object recommend(@PathVariable Long studentId,@RequestParam(defaultValue="12") int limit){return ai.post().uri("/recommend").body(Map.of("student_id",studentId,"limit",Math.max(1,Math.min(limit,50)))).retrieve().body(Object.class);}
 @PostMapping("/reindex") public Object reindex(){return ai.post().uri("/reindex").retrieve().body(Object.class);}
}

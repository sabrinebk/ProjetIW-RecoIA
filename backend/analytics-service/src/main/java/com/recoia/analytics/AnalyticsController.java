package com.recoia.analytics;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import java.util.*;
import java.util.stream.*;
@RestController @RequestMapping("/api/analytics")
public class AnalyticsController {
 private final RestClient interactions=RestClient.builder().baseUrl(System.getenv().getOrDefault("INTERACTION_URL","http://localhost:8083")).build();
 private final RestClient catalog=RestClient.builder().baseUrl(System.getenv().getOrDefault("CATALOG_URL","http://localhost:8082")).build();
 @GetMapping("/overview") public Map<String,Object> overview(){
  List<Map<String,Object>> events=events(); long views=events.stream().filter(e->"VIEW".equals(e.get("type"))).count();
  long ratings=events.stream().filter(e->"RATING".equals(e.get("type"))).count();
  long favorites=events.stream().filter(e->"FAVORITE".equals(e.get("type"))).count();
  List<?> books=bookList();
  long accepted=events.stream().filter(e->"RECOMMENDATION_FEEDBACK".equals(e.get("type"))&&Boolean.TRUE.equals(e.get("accepted"))).count();
  long rejected=events.stream().filter(e->"RECOMMENDATION_FEEDBACK".equals(e.get("type"))&&Boolean.FALSE.equals(e.get("accepted"))).count();
  long total=accepted+rejected;
  return Map.of("booksInCatalog",books.size(),"views",views,"ratings",ratings,"favorites",favorites,"recommendationsAccepted",accepted,"recommendationsRejected",rejected,"acceptanceRate",total==0?0.0:Math.round(accepted*1000.0/total)/10.0);
 }
 @GetMapping("/top-books") public List<Map<String,Object>> topBooks(){
  Map<Long,Long> counts=events().stream().filter(e->"VIEW".equals(e.get("type"))).collect(Collectors.groupingBy(e->Long.valueOf(e.get("bookId").toString()),Collectors.counting()));
  return counts.entrySet().stream().sorted(Map.Entry.<Long,Long>comparingByValue().reversed()).limit(10).map(e->Map.<String,Object>of("bookId",e.getKey(),"views",e.getValue())).toList();
 }
 private List<Map<String,Object>> events(){
  try{
   List<?> raw=interactions.get().uri("/api/interactions").retrieve().body(List.class);
   if(raw==null)return List.of();
   List<Map<String,Object>> result=new ArrayList<>();
   for(Object item:raw){
    if(item instanceof Map<?,?> map){
     Map<String,Object> event=new HashMap<>();
     map.forEach((key,value)->{if(key instanceof String name)event.put(name,value);});
     result.add(event);
    }
   }
   return result;
  }catch(Exception e){return List.of();}
 }
 private List<?> bookList(){try{List<?> raw=catalog.get().uri("/api/books").retrieve().body(List.class);return raw==null?List.of():raw;}catch(Exception e){return List.of();}}
}

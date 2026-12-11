package com.recoia.analytics;
import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/api/analytics") public class AnalyticsController { @GetMapping("/overview") public Map<String,Object> overview(){return Map.of("status","UP","note","Analytics endpoints initialized; event aggregation is pending integration with interaction event stream");} }

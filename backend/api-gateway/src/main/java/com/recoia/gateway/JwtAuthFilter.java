package com.recoia.gateway;
import org.springframework.stereotype.Component;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.HttpStatus;
import reactor.core.publisher.Mono;
import javax.crypto.Mac; import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets; import java.time.Instant; import java.util.Base64; import java.util.regex.*;
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {
 private final String secret=System.getenv().getOrDefault("JWT_SECRET","local-dev-secret-change-this-before-deploy-123456789");
 private String signature(String data)throws Exception{Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));}
 private String claim(String json,String key){Matcher m=Pattern.compile("\""+key+"\"\\s*:\\s*(?:\"([^\"]*)\"|(\\d+))").matcher(json);return m.find()?(m.group(1)!=null?m.group(1):m.group(2)):null;}
 public Mono<Void> filter(ServerWebExchange exchange,GatewayFilterChain chain){
  String path=exchange.getRequest().getURI().getPath();
  if(path.startsWith("/api/auth/")||path.startsWith("/actuator/")||path.equals("/actuator"))return chain.filter(exchange);
  String auth=exchange.getRequest().getHeaders().getFirst("Authorization");
  try{
   if(auth==null||!auth.startsWith("Bearer "))return reject(exchange,HttpStatus.UNAUTHORIZED);
   String token=auth.substring(7);String[] parts=token.split("\\.");if(parts.length!=3)return reject(exchange,HttpStatus.UNAUTHORIZED);
   if(!signature(parts[0]+"."+parts[1]).equals(parts[2]))return reject(exchange,HttpStatus.UNAUTHORIZED);
   String payload=new String(Base64.getUrlDecoder().decode(parts[1]),StandardCharsets.UTF_8);
   long exp=Long.parseLong(claim(payload,"exp"));if(exp<Instant.now().getEpochSecond())return reject(exchange,HttpStatus.UNAUTHORIZED);
   String role=claim(payload,"role");
   if((path.startsWith("/api/admin/")||path.startsWith("/api/analytics/")||path.equals("/api/recommendations/reindex"))&&!"ADMIN".equals(role))return reject(exchange,HttpStatus.FORBIDDEN);
   var method=exchange.getRequest().getMethod();
   if(path.startsWith("/api/books")&&method!=null&&(java.util.Set.of("POST","PUT","PATCH","DELETE").contains(method.name()))&&!"ADMIN".equals(role))return reject(exchange,HttpStatus.FORBIDDEN);
   return chain.filter(exchange);
  }catch(Exception e){return reject(exchange,HttpStatus.UNAUTHORIZED);}
 }
 private Mono<Void> reject(ServerWebExchange exchange,HttpStatus status){exchange.getResponse().setStatusCode(status);return exchange.getResponse().setComplete();}
 public int getOrder(){return -100;}
}

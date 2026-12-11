package com.recoia.users;
import org.springframework.stereotype.Service;
import javax.crypto.Mac; import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets; import java.time.Instant; import java.util.Base64;
@Service public class JwtService {
 private final String secret=System.getenv().getOrDefault("JWT_SECRET","local-dev-secret-change-this-before-deploy-123456789");
 private String sign(String data){try{Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 public String issue(String email,String role){long exp=Instant.now().plusSeconds(86400).getEpochSecond();String header=Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));String payload=Base64.getUrlEncoder().withoutPadding().encodeToString(("{\"sub\":\""+email+"\",\"role\":\""+role+"\",\"exp\":"+exp+"}").getBytes(StandardCharsets.UTF_8));String data=header+"."+payload;return data+"."+sign(data);}
}

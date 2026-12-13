package com.recoia.recommendations;
import io.grpc.*;
import io.grpc.stub.ClientCalls;
import org.springframework.stereotype.Component;
import jakarta.annotation.PreDestroy;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
@Component
public class AiGrpcClient {
 // Local startup runs the Python process on this same machine (start-local.ps1).
 private final ManagedChannel channel=ManagedChannelBuilder.forAddress(System.getenv().getOrDefault("AI_GRPC_HOST","localhost"),Integer.parseInt(System.getenv().getOrDefault("AI_GRPC_PORT","50051"))).usePlaintext().build();
 private static final MethodDescriptor.Marshaller<byte[]> MARSHALLER=new MethodDescriptor.Marshaller<>() {
  public InputStream stream(byte[] value){return new ByteArrayInputStream(value);}
  public byte[] parse(InputStream stream){try{return stream.readAllBytes();}catch(IOException e){throw new UncheckedIOException(e);}}
 };
 private static final MethodDescriptor<byte[],byte[]> PING=MethodDescriptor.<byte[],byte[]>newBuilder().setType(MethodDescriptor.MethodType.UNARY).setFullMethodName("recoia.ai.RecommendationBridge/Ping").setRequestMarshaller(MARSHALLER).setResponseMarshaller(MARSHALLER).build();
 public Map<String,String> ping(String caller){
  byte[] text=caller.getBytes(StandardCharsets.UTF_8);byte[] request=new byte[text.length+2];request[0]=10;request[1]=(byte)text.length;System.arraycopy(text,0,request,2,text.length);
  byte[] response=ClientCalls.blockingUnaryCall(channel,PING,CallOptions.DEFAULT,request);
  Map<String,String> result=new HashMap<>();int i=0;
  while(i<response.length){int tag=response[i++]&255;if((tag&7)!=2||i>=response.length)break;int length=response[i++]&255;if(i+length>response.length)break;String value=new String(response,i,length,StandardCharsets.UTF_8);result.put(String.valueOf(tag >> 3), value);i+=length;}
  return Map.of("status",result.getOrDefault("1","UNKNOWN"),"engine",result.getOrDefault("2","unknown"));
 }
 @PreDestroy public void close(){channel.shutdown();}
}
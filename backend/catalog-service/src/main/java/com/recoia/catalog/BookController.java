package com.recoia.catalog;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;
import java.io.*;

@RestController
@RequestMapping("/api/books")
public class BookController {
 private final BookRepository books;
 private final RestClient http = RestClient.builder()
   .defaultHeader("User-Agent", "RecoIA/1.0" + (System.getenv().getOrDefault("OPEN_LIBRARY_CONTACT", "").isBlank()
      ? "" : " (" + System.getenv("OPEN_LIBRARY_CONTACT") + ")"))
   .build();

 public BookController(BookRepository books){this.books=books;}

 @GetMapping
 public List<Book> search(@RequestParam(required=false) String q,@RequestParam(required=false) String category){
  return books.search(q,category);
 }

 @GetMapping("/{id}")
 public ResponseEntity<Book> get(@PathVariable Long id){
  return books.findById(id).map(ResponseEntity::ok).orElseGet(()->ResponseEntity.notFound().build());
 }

 @PostMapping
 public ResponseEntity<Book> create(@RequestBody Book b){
  b.id=null;
  return ResponseEntity.status(201).body(books.save(b));
 }

 @PutMapping("/{id}")
 public ResponseEntity<Book> update(@PathVariable Long id,@RequestBody Book b){
  return books.findById(id).map(old->{
   old.title=b.title; old.isbn=b.isbn; old.authors=b.authors; old.categories=b.categories;
   old.description=b.description; old.publishedYear=b.publishedYear; old.thumbnailUrl=b.thumbnailUrl;
   old.language=b.language;
   return ResponseEntity.ok(books.save(old));
  }).orElseGet(()->ResponseEntity.notFound().build());
 }

 @DeleteMapping("/{id}")
 public ResponseEntity<?> delete(@PathVariable Long id){
  if(!books.existsById(id))return ResponseEntity.notFound().build();
  books.deleteById(id); return ResponseEntity.noContent().build();
 }

 @GetMapping("/search/external")
 public Object external(@RequestParam String q){
  return http.get().uri("https://www.googleapis.com/books/v1/volumes?q={q}&maxResults=20",q).retrieve().body(Map.class);
 }

 @PostMapping("/import/google-books")
 public Map<String,Object> importGoogle(@RequestParam String q){
  Map<?,?> response=http.get().uri("https://www.googleapis.com/books/v1/volumes?q={q}&maxResults=40&printType=books",q).retrieve().body(Map.class);
  int imported=0, updated=0;
  Object items=response==null?null:response.get("items");
  if(items instanceof List<?> list) for(Object item:list){
   try{
    Map<?,?> volume=(Map<?,?>)((Map<?,?>)item).get("volumeInfo");
    if(volume==null)continue;
    String volumeId=Objects.toString(((Map<?,?>)item).get("id"),"");
    String isbn=googleIsbn(volume);
    if(isbn==null)isbn="google:"+volumeId;
    String incomingTitle=Objects.toString(volume.get("title"),"Sans titre");
    String incomingAuthors=join(volume.get("authors"));
    Book existing=findExisting(isbn,incomingTitle,incomingAuthors);
    Book b=existing==null?new Book():existing;
    b.isbn=isbn;
    if(existing==null||blank(b.title))b.title=Objects.toString(volume.get("title"),"Sans titre");
    if(existing==null||blank(b.authors))b.authors=join(volume.get("authors"));
    if(existing==null||blank(b.description))b.description=Objects.toString(volume.get("description"),"");
    if(existing==null||blank(b.categories))b.categories=join(volume.get("categories"));
    if(existing==null||blank(b.thumbnailUrl))b.thumbnailUrl=imageLink(volume.get("imageLinks"));
    if(existing==null||blank(b.language))b.language=Objects.toString(volume.get("language"),"");
    if(b.publishedYear==null)b.publishedYear=year(volume.get("publishedDate"));
    books.save(b);
    if(existing==null)imported++;else updated++;
   }catch(Exception ignored){}
  }
  return Map.of("imported",imported,"updated",updated,"source","Google Books");
 }

 @GetMapping("/search/open-library")
 public Object searchOpenLibrary(@RequestParam String q){
  return http.get().uri("https://openlibrary.org/search.json?q={q}&limit=20",q).retrieve().body(Map.class);
 }

 @PostMapping("/import/open-library")
 public Map<String,Object> importOpenLibrary(@RequestParam String q){
  Map<?,?> response=http.get().uri("https://openlibrary.org/search.json?q={q}&limit=20",q).retrieve().body(Map.class);
  int imported=0,updated=0;
  Object docs=response==null?null:response.get("docs");
  if(docs instanceof List<?> list) for(Object raw:list){
   try{
    Map<?,?> d=(Map<?,?>)raw;
    String key=Objects.toString(d.get("key"),"");
    String isbn=first(d.get("isbn"));
    if(blank(isbn))isbn="ol:"+key.replace("/works/","");
    String incomingTitle=Objects.toString(d.get("title"),"Sans titre");
    String incomingAuthors=join(d.get("author_name"));
    Book existing=findExisting(isbn,incomingTitle,incomingAuthors);
    Book b=existing==null?new Book():existing;
    b.isbn=isbn;
    if(existing==null||blank(b.title))b.title=Objects.toString(d.get("title"),"Sans titre");
    if(existing==null||blank(b.authors))b.authors=join(d.get("author_name"));
    if(existing==null||blank(b.categories))b.categories=join(d.get("subject"));
    if(b.publishedYear==null)b.publishedYear=integer(d.get("first_publish_year"));
    if(existing==null||blank(b.thumbnailUrl)){
     Object cover=d.get("cover_i");
     if(cover!=null)b.thumbnailUrl="https://covers.openlibrary.org/b/id/"+cover+"-L.jpg";
    }
    if(existing==null||blank(b.language))b.language=first(d.get("language"));
    books.save(b);
    if(existing==null)imported++;else updated++;
   }catch(Exception ignored){}
  }
  return Map.of("imported",imported,"updated",updated,"source","Open Library");
 }

 @PostMapping("/enrich/open-library/{isbn}")
 public ResponseEntity<?> enrichOpenLibrary(@PathVariable String isbn){
  var found=books.findByIsbn(isbn);
  if(found.isEmpty())return ResponseEntity.notFound().build();
  Book b=found.get();
  if(blank(b.thumbnailUrl))b.thumbnailUrl="https://covers.openlibrary.org/b/isbn/"+isbn+"-L.jpg";
  return ResponseEntity.ok(books.save(b));
 }

 @PostMapping("/import/json")
 public Map<String,Object> importJson(@RequestBody List<Book> payload){
  int imported=0,rejected=0;
  for(Book b:payload){try{if(blank(b.title)){rejected++;continue;}b.id=null;books.save(b);imported++;}catch(Exception e){rejected++;}}
  return Map.of("total",payload.size(),"imported",imported,"rejected",rejected);
 }

 @PostMapping(value="/import/csv",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
 public Map<String,Object> importCsv(@RequestPart("file") MultipartFile file)throws IOException{
  int imported=0,rejected=0;
  try(BufferedReader reader=new BufferedReader(new InputStreamReader(file.getInputStream(),java.nio.charset.StandardCharsets.UTF_8))){
   String line; boolean header=true;
   while((line=reader.readLine())!=null){
    if(header){header=false;continue;}
    try{
     String[] v=line.split(",",-1);
     if(v.length<1||clean(v,0).isBlank()){rejected++;continue;}
     Book b=new Book(); b.title=clean(v,0); b.authors=clean(v,1); b.categories=clean(v,2);
     b.description=clean(v,3); b.isbn=clean(v,4); b.language=clean(v,5);
     books.save(b); imported++;
    }catch(Exception e){rejected++;}
   }
  }
  return Map.of("imported",imported,"rejected",rejected);
 }

 private Book findExisting(String isbn,String title,String authors){
  Book byIsbn=books.findByIsbn(isbn).orElse(null);
  if(byIsbn!=null)return byIsbn;
  if(!blank(title)&&!blank(authors))return books.findFirstByTitleIgnoreCaseAndAuthorsIgnoreCase(title,authors).orElse(null);
  return null;
 }
 private boolean blank(String value){return value==null||value.isBlank();}
 private String clean(String[] values,int index){if(index>=values.length)return null;return values[index].trim().replace("\"","");}
 private String join(Object value){
  if(value instanceof List<?> list)return String.join(", ",list.stream().map(String::valueOf).limit(12).toList());
  return value==null?"":String.valueOf(value);
 }
 private String first(Object value){return value instanceof List<?> list&&!list.isEmpty()?Objects.toString(list.get(0),""):Objects.toString(value,"");}
 private String googleIsbn(Map<?,?> volume){
  Object ids=volume.get("industryIdentifiers");
  if(ids instanceof List<?> list)for(Object raw:list){
   Map<?,?> id=(Map<?,?>)raw;
   if("ISBN_13".equals(id.get("type")))return Objects.toString(id.get("identifier"),null);
  }
  if(ids instanceof List<?> list)for(Object raw:list){
   Map<?,?> id=(Map<?,?>)raw;
   if("ISBN_10".equals(id.get("type")))return Objects.toString(id.get("identifier"),null);
  }
  return null;
 }
 private String imageLink(Object links){
  if(links instanceof Map<?,?> map)return Objects.toString(map.get("thumbnail"),null);
  return null;
 }
 private Integer year(Object value){
  if(value==null)return null;
  String s=String.valueOf(value);
  try{return Integer.parseInt(s.substring(0,4));}catch(Exception e){return null;}
 }
 private Integer integer(Object value){
  try{return value==null?null:Integer.valueOf(String.valueOf(value));}catch(Exception e){return null;}
 }
}

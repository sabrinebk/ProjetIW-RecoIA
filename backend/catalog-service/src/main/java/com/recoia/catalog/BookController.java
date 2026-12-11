package com.recoia.catalog;
import org.springframework.web.bind.annotation.*; import org.springframework.http.*; import org.springframework.web.client.RestClient; import java.util.*;
@RestController @RequestMapping("/api/books")
public class BookController {
 private final BookRepository books; private final RestClient http=RestClient.create();
 public BookController(BookRepository books){this.books=books;}
 @GetMapping public List<Book> search(@RequestParam(required=false) String q,@RequestParam(required=false) String category){return books.search(q,category);}
 @GetMapping("/{id}") public ResponseEntity<Book> get(@PathVariable Long id){return books.findById(id).map(ResponseEntity::ok).orElseGet(()->ResponseEntity.<Book>notFound().build());}
 @PostMapping public ResponseEntity<Book> create(@RequestBody Book b){b.id=null;return ResponseEntity.status(201).body(books.save(b));}
 @PutMapping("/{id}") public ResponseEntity<Book> update(@PathVariable Long id,@RequestBody Book b){return books.findById(id).map(old->{old.title=b.title;old.isbn=b.isbn;old.authors=b.authors;old.categories=b.categories;old.description=b.description;old.publishedYear=b.publishedYear;old.thumbnailUrl=b.thumbnailUrl;old.language=b.language;return ResponseEntity.ok(books.save(old));}).orElseGet(()->ResponseEntity.<Book>notFound().build());}
 @DeleteMapping("/{id}") public ResponseEntity<?> delete(@PathVariable Long id){if(!books.existsById(id))return ResponseEntity.notFound().build();books.deleteById(id);return ResponseEntity.noContent().build();}
 @GetMapping("/search/external") public Object external(@RequestParam String q){return http.get().uri("https://www.googleapis.com/books/v1/volumes?q={q}&maxResults=20",q).retrieve().body(Map.class);}
 @PostMapping("/import/google-books") public Map<String,Object> importGoogle(@RequestParam String q){Map<?,?> response=http.get().uri("https://www.googleapis.com/books/v1/volumes?q={q}&maxResults=40",q).retrieve().body(Map.class);int imported=0;Object items=response.get("items");if(items instanceof List<?> list)for(Object item:list){try{Map<?,?> volume=(Map<?,?>)((Map<?,?>)item).get("volumeInfo");Book b=new Book();b.title=Objects.toString(volume.get("title"),"Sans titre");b.authors=Objects.toString(volume.get("authors"),"");b.description=Objects.toString(volume.get("description"),"");b.categories=Objects.toString(volume.get("categories"),"");b.thumbnailUrl=volume.get("imageLinks") instanceof Map<?,?> im?Objects.toString(im.get("thumbnail"),null):null;b.language=Objects.toString(volume.get("language"),"");books.save(b);imported++;}catch(Exception ignored){}}return Map.of("imported",imported,"source","Google Books");}

 @GetMapping("/search/open-library") public Object searchOpenLibrary(@RequestParam String q){return http.get().uri("https://openlibrary.org/search.json?q={q}&limit=20",q).retrieve().body(Map.class);}
 @PostMapping("/enrich/open-library/{isbn}") public ResponseEntity<?> enrichOpenLibrary(@PathVariable String isbn){
  var found=books.findByIsbn(isbn); if(found.isEmpty())return ResponseEntity.notFound().build();
  Book b=found.get(); b.thumbnailUrl="https://covers.openlibrary.org/b/isbn/"+isbn+"-L.jpg";
  return ResponseEntity.ok(books.save(b));
 }
}

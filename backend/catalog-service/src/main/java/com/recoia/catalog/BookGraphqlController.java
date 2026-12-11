package com.recoia.catalog;
import org.springframework.graphql.data.method.annotation.*; import org.springframework.stereotype.Controller; import java.util.List;
@Controller public class BookGraphqlController { private final BookRepository books; public BookGraphqlController(BookRepository books){this.books=books;} @QueryMapping public List<Book> books(@Argument String q){return books.search(q,null);} @QueryMapping public Book book(@Argument Long id){return books.findById(id).orElse(null);} }

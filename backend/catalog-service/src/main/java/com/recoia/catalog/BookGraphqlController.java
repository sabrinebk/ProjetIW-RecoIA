package com.recoia.catalog;

import java.util.List;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

@Controller
public class BookGraphqlController {

    private final BookRepository books;

    public BookGraphqlController(BookRepository books) {
        this.books = books;
    }

    @QueryMapping
    public List<Book> books(@Argument("q") String q) {
        return books.search(q, null);
    }

    @QueryMapping
    public Book book(@Argument("id") Long id) {
        return books.findById(id).orElse(null);
    }
}

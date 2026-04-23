package com.library.bookservice.dto;

import com.library.bookservice.entity.Book.BookStatus;
import jakarta.validation.constraints.*;
import lombok.*;
import java.time.LocalDateTime;

public class BookDto {

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class CreateRequest {
        @NotBlank(message = "Title is required")
        private String title;
        @NotBlank(message = "Author is required")
        private String author;
        @NotBlank(message = "ISBN is required")
        @Size(min = 10, max = 13)
        private String isbn;
        @NotBlank(message = "Genre is required")
        private String genre;
        @NotBlank(message = "Publisher is required")
        private String publisher;
        @Min(1)
        private Integer publicationYear;
        @Min(1)
        private Integer totalCopies;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class UpdateRequest {
        private String title;
        private String author;
        private String genre;
        private String publisher;
        private Integer publicationYear;
        private Integer totalCopies;
        private BookStatus status;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class Response {
        private Long id;
        private String title;
        private String author;
        private String isbn;
        private String genre;
        private String publisher;
        private Integer publicationYear;
        private Integer totalCopies;
        private Integer availableCopies;
        private BookStatus status;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class AvailabilityResponse {
        private Long bookId;
        private String title;
        private String isbn;
        private Integer availableCopies;
        private Boolean available;
        private Boolean fromCache;
    }
}
package com.library.bookservice.service;

import com.library.bookservice.dto.BookDto;
import com.library.bookservice.entity.Book;
import com.library.bookservice.entity.Book.BookStatus;
import com.library.bookservice.exception.BookNotFoundException;
import com.library.bookservice.exception.DuplicateIsbnException;
import com.library.bookservice.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookService {

    private final BookRepository bookRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    private static final String BOOK_CACHE = "books";
    private static final String AVAILABILITY_CACHE = "book-availability";
    private static final String BOOK_EVENTS_TOPIC = "book-events";

    // ── CRUD ─────────────────────────────────────────────────────────────

    @Transactional
    public BookDto.Response createBook(BookDto.CreateRequest request) {
        if (bookRepository.existsByIsbn(request.getIsbn())) {
            throw new DuplicateIsbnException("Book with ISBN " + request.getIsbn() + " already exists");
        }

        Book book = Book.builder()
                .title(request.getTitle())
                .author(request.getAuthor())
                .isbn(request.getIsbn())
                .genre(request.getGenre())
                .publisher(request.getPublisher())
                .publicationYear(request.getPublicationYear())
                .totalCopies(request.getTotalCopies())
                .availableCopies(request.getTotalCopies())
                .status(BookStatus.AVAILABLE)
                .build();

        Book saved = bookRepository.save(book);
        kafkaTemplate.send(BOOK_EVENTS_TOPIC, "BOOK_CREATED:" + saved.getId());
        log.info("Created book with ID: {}", saved.getId());
        return toResponse(saved);
    }

    @Cacheable(value = BOOK_CACHE, key = "#id")
    public BookDto.Response getBookById(Long id) {
        log.info("Fetching book {} from DB (cache miss)", id);
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new BookNotFoundException("Book not found with id: " + id));
        return toResponse(book);
    }

    @Cacheable(value = BOOK_CACHE, key = "#isbn")
    public BookDto.Response getBookByIsbn(String isbn) {
        Book book = bookRepository.findByIsbn(isbn)
                .orElseThrow(() -> new BookNotFoundException("Book not found with ISBN: " + isbn));
        return toResponse(book);
    }

    @Transactional
    @CacheEvict(value = { BOOK_CACHE, AVAILABILITY_CACHE }, key = "#id")
    public BookDto.Response updateBook(Long id, BookDto.UpdateRequest request) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new BookNotFoundException("Book not found with id: " + id));

        if (request.getTitle() != null)
            book.setTitle(request.getTitle());
        if (request.getAuthor() != null)
            book.setAuthor(request.getAuthor());
        if (request.getGenre() != null)
            book.setGenre(request.getGenre());
        if (request.getPublisher() != null)
            book.setPublisher(request.getPublisher());
        if (request.getPublicationYear() != null)
            book.setPublicationYear(request.getPublicationYear());
        if (request.getStatus() != null)
            book.setStatus(request.getStatus());
        if (request.getTotalCopies() != null) {
            int diff = request.getTotalCopies() - book.getTotalCopies();
            book.setTotalCopies(request.getTotalCopies());
            book.setAvailableCopies(Math.max(0, book.getAvailableCopies() + diff));
        }

        return toResponse(bookRepository.save(book));
    }

    @Transactional
    @CacheEvict(value = { BOOK_CACHE, AVAILABILITY_CACHE }, key = "#id")
    public void deleteBook(Long id) {
        if (!bookRepository.existsById(id)) {
            throw new BookNotFoundException("Book not found with id: " + id);
        }
        bookRepository.deleteById(id);
        kafkaTemplate.send(BOOK_EVENTS_TOPIC, "BOOK_DELETED:" + id);
        log.info("Deleted book with ID: {}", id);
    }

    // ── Search & Filter ──────────────────────────────────────────────────

    public Page<BookDto.Response> searchBooks(String query, Pageable pageable) {
        return bookRepository.searchBooks(query, pageable).map(this::toResponse);
    }

    public Page<BookDto.Response> getBooksByGenre(String genre, Pageable pageable) {
        return bookRepository.findByGenreIgnoreCase(genre, pageable).map(this::toResponse);
    }

    public Page<BookDto.Response> getAllBooks(Pageable pageable) {
        return bookRepository.findAll(pageable).map(this::toResponse);
    }

    // ── Availability (Redis cached) ───────────────────────────────────────

    @Cacheable(value = AVAILABILITY_CACHE, key = "#id")
    public BookDto.AvailabilityResponse checkAvailability(Long id) {
        log.info("Checking availability for book {} from DB (cache miss)", id);
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new BookNotFoundException("Book not found with id: " + id));
        return BookDto.AvailabilityResponse.builder()
                .bookId(book.getId())
                .title(book.getTitle())
                .isbn(book.getIsbn())
                .availableCopies(book.getAvailableCopies())
                .available(book.getAvailableCopies() > 0)
                .fromCache(false)
                .build();
    }

    // ── Internal (called by transaction-service via Kafka) ───────────────

    @Transactional
    @CacheEvict(value = AVAILABILITY_CACHE, key = "#bookId")
    public boolean reserveBook(Long bookId) {
        int updated = bookRepository.decrementAvailableCopies(bookId);
        if (updated > 0) {
            kafkaTemplate.send(BOOK_EVENTS_TOPIC, "BOOK_RESERVED:" + bookId);
            return true;
        }
        return false;
    }

    @Transactional
    @CacheEvict(value = AVAILABILITY_CACHE, key = "#bookId")
    public void returnBook(Long bookId) {
        bookRepository.incrementAvailableCopies(bookId);
        kafkaTemplate.send(BOOK_EVENTS_TOPIC, "BOOK_RETURNED:" + bookId);
    }

    // ── Mapper ───────────────────────────────────────────────────────────

    private BookDto.Response toResponse(Book book) {
        return BookDto.Response.builder()
                .id(book.getId())
                .title(book.getTitle())
                .author(book.getAuthor())
                .isbn(book.getIsbn())
                .genre(book.getGenre())
                .publisher(book.getPublisher())
                .publicationYear(book.getPublicationYear())
                .totalCopies(book.getTotalCopies())
                .availableCopies(book.getAvailableCopies())
                .status(book.getStatus())
                .createdAt(book.getCreatedAt())
                .updatedAt(book.getUpdatedAt())
                .build();
    }
}

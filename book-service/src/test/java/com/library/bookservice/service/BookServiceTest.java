package com.library.bookservice.service;

import com.library.bookservice.dto.BookDto;
import com.library.bookservice.entity.Book;
import com.library.bookservice.entity.Book.BookStatus;
import com.library.bookservice.exception.BookNotFoundException;
import com.library.bookservice.exception.DuplicateIsbnException;
import com.library.bookservice.repository.BookRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BookService Unit Tests")
class BookServiceTest {

    @Mock private BookRepository bookRepository;
    @Mock private KafkaTemplate<String, String> kafkaTemplate;
    @InjectMocks private BookService bookService;

    private Book sampleBook;
    private BookDto.CreateRequest createRequest;

    @BeforeEach
    void setUp() {
        sampleBook = Book.builder()
                .id(1L)
                .title("Clean Code")
                .author("Robert C. Martin")
                .isbn("9780132350884")
                .genre("Software Engineering")
                .publisher("Prentice Hall")
                .publicationYear(2008)
                .totalCopies(5)
                .availableCopies(5)
                .status(BookStatus.AVAILABLE)
                .build();

        createRequest = BookDto.CreateRequest.builder()
                .title("Clean Code")
                .author("Robert C. Martin")
                .isbn("9780132350884")
                .genre("Software Engineering")
                .publisher("Prentice Hall")
                .publicationYear(2008)
                .totalCopies(5)
                .build();
    }

    // ── Create ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("createBook - success")
    void createBook_Success() {
        when(bookRepository.existsByIsbn(anyString())).thenReturn(false);
        when(bookRepository.save(any(Book.class))).thenReturn(sampleBook);

        BookDto.Response response = bookService.createBook(createRequest);

        assertThat(response).isNotNull();
        assertThat(response.getTitle()).isEqualTo("Clean Code");
        assertThat(response.getIsbn()).isEqualTo("9780132350884");
        assertThat(response.getAvailableCopies()).isEqualTo(5);
        verify(kafkaTemplate).send(eq("book-events"), contains("BOOK_CREATED"));
    }

    @Test
    @DisplayName("createBook - duplicate ISBN throws exception")
    void createBook_DuplicateIsbn_ThrowsException() {
        when(bookRepository.existsByIsbn(anyString())).thenReturn(true);

        assertThatThrownBy(() -> bookService.createBook(createRequest))
                .isInstanceOf(DuplicateIsbnException.class)
                .hasMessageContaining("9780132350884");

        verify(bookRepository, never()).save(any());
    }

    // ── Read ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getBookById - success")
    void getBookById_Success() {
        when(bookRepository.findById(1L)).thenReturn(Optional.of(sampleBook));

        BookDto.Response response = bookService.getBookById(1L);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getTitle()).isEqualTo("Clean Code");
    }

    @Test
    @DisplayName("getBookById - not found throws exception")
    void getBookById_NotFound_ThrowsException() {
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookService.getBookById(99L))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("getBookByIsbn - success")
    void getBookByIsbn_Success() {
        when(bookRepository.findByIsbn("9780132350884")).thenReturn(Optional.of(sampleBook));

        BookDto.Response response = bookService.getBookByIsbn("9780132350884");

        assertThat(response.getIsbn()).isEqualTo("9780132350884");
    }

    @Test
    @DisplayName("getAllBooks - returns paginated results")
    void getAllBooks_ReturnsPaginatedResults() {
        Page<Book> page = new PageImpl<>(List.of(sampleBook));
        when(bookRepository.findAll(any(Pageable.class))).thenReturn(page);

        Page<BookDto.Response> result = bookService.getAllBooks(PageRequest.of(0, 20));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("Clean Code");
    }

    // ── Update ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("updateBook - success")
    void updateBook_Success() {
        BookDto.UpdateRequest updateRequest = BookDto.UpdateRequest.builder()
                .title("Clean Code: Revised Edition")
                .build();

        when(bookRepository.findById(1L)).thenReturn(Optional.of(sampleBook));
        when(bookRepository.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        BookDto.Response response = bookService.updateBook(1L, updateRequest);

        assertThat(response.getTitle()).isEqualTo("Clean Code: Revised Edition");
    }

    @Test
    @DisplayName("updateBook - not found throws exception")
    void updateBook_NotFound_ThrowsException() {
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookService.updateBook(99L, new BookDto.UpdateRequest()))
                .isInstanceOf(BookNotFoundException.class);
    }

    // ── Delete ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteBook - success")
    void deleteBook_Success() {
        when(bookRepository.existsById(1L)).thenReturn(true);

        bookService.deleteBook(1L);

        verify(bookRepository).deleteById(1L);
        verify(kafkaTemplate).send(eq("book-events"), contains("BOOK_DELETED"));
    }

    @Test
    @DisplayName("deleteBook - not found throws exception")
    void deleteBook_NotFound_ThrowsException() {
        when(bookRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> bookService.deleteBook(99L))
                .isInstanceOf(BookNotFoundException.class);

        verify(bookRepository, never()).deleteById(any());
    }

    // ── Availability ─────────────────────────────────────────────────────

    @Test
    @DisplayName("checkAvailability - available")
    void checkAvailability_Available() {
        when(bookRepository.findById(1L)).thenReturn(Optional.of(sampleBook));

        BookDto.AvailabilityResponse response = bookService.checkAvailability(1L);

        assertThat(response.getAvailable()).isTrue();
        assertThat(response.getAvailableCopies()).isEqualTo(5);
    }

    @Test
    @DisplayName("checkAvailability - unavailable when copies = 0")
    void checkAvailability_Unavailable() {
        sampleBook.setAvailableCopies(0);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(sampleBook));

        BookDto.AvailabilityResponse response = bookService.checkAvailability(1L);

        assertThat(response.getAvailable()).isFalse();
        assertThat(response.getAvailableCopies()).isZero();
    }

    // ── Reserve / Return ─────────────────────────────────────────────────

    @Test
    @DisplayName("reserveBook - success when copies available")
    void reserveBook_Success() {
        when(bookRepository.decrementAvailableCopies(1L)).thenReturn(1);

        boolean result = bookService.reserveBook(1L);

        assertThat(result).isTrue();
        verify(kafkaTemplate).send(eq("book-events"), contains("BOOK_RESERVED"));
    }

    @Test
    @DisplayName("reserveBook - fails when no copies available")
    void reserveBook_NoCopies_ReturnsFalse() {
        when(bookRepository.decrementAvailableCopies(1L)).thenReturn(0);

        boolean result = bookService.reserveBook(1L);

        assertThat(result).isFalse();
        verify(kafkaTemplate, never()).send(anyString(), contains("BOOK_RESERVED"));
    }

    @Test
    @DisplayName("returnBook - increments available copies")
    void returnBook_Success() {
        bookService.returnBook(1L);

        verify(bookRepository).incrementAvailableCopies(1L);
        verify(kafkaTemplate).send(eq("book-events"), contains("BOOK_RETURNED"));
    }

    // ── Search ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("searchBooks - returns matching results")
    void searchBooks_ReturnsResults() {
        Page<Book> page = new PageImpl<>(List.of(sampleBook));
        when(bookRepository.searchBooks(eq("Clean"), any(Pageable.class))).thenReturn(page);

        Page<BookDto.Response> result = bookService.searchBooks("Clean", PageRequest.of(0, 20));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("Clean Code");
    }
}

package com.library.transactionservice.service;

import com.library.transactionservice.entity.Transaction;
import com.library.transactionservice.entity.Transaction.TransactionStatus;
import com.library.transactionservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    private static final String TRANSACTION_TOPIC = "transaction-events";
    private static final double DAILY_FINE = 1.0;
    private static final int BORROW_PERIOD_DAYS = 14;

    @Transactional
    public Transaction borrowBook(Long userId, Long bookId) {
        boolean alreadyBorrowed = transactionRepository
                .existsByUserIdAndBookIdAndStatus(userId, bookId, TransactionStatus.BORROWED);
        if (alreadyBorrowed) {
            throw new IllegalStateException("User already has this book borrowed");
        }
        Transaction transaction = Transaction.builder()
                .userId(userId).bookId(bookId)
                .status(TransactionStatus.BORROWED)
                .borrowDate(LocalDate.now())
                .dueDate(LocalDate.now().plusDays(BORROW_PERIOD_DAYS))
                .fineAmount(0.0).build();
        Transaction saved = transactionRepository.save(transaction);
        kafkaTemplate.send(TRANSACTION_TOPIC,
                String.format("BOOK_BORROWED:userId=%d:bookId=%d:txId=%d", userId, bookId, saved.getId()));
        log.info("Transaction {} created: user {} borrowed book {}", saved.getId(), userId, bookId);
        return saved;
    }

    @Transactional
    public Transaction returnBook(Long transactionId) {
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));
        if (transaction.getStatus() == TransactionStatus.RETURNED) {
            throw new IllegalStateException("Book already returned");
        }
        LocalDate today = LocalDate.now();
        transaction.setReturnDate(today);
        transaction.setStatus(TransactionStatus.RETURNED);
        if (today.isAfter(transaction.getDueDate())) {
            long daysOverdue = today.toEpochDay() - transaction.getDueDate().toEpochDay();
            transaction.setFineAmount(daysOverdue * DAILY_FINE);
        }
        Transaction saved = transactionRepository.save(transaction);
        kafkaTemplate.send(TRANSACTION_TOPIC,
                String.format("BOOK_RETURNED:userId=%d:bookId=%d:txId=%d",
                        transaction.getUserId(), transaction.getBookId(), saved.getId()));
        return saved;
    }

    public List<Transaction> getUserTransactions(Long userId) {
        return transactionRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<Transaction> getActiveTransactions(Long userId) {
        return transactionRepository.findByUserIdAndStatus(userId, TransactionStatus.BORROWED);
    }

    @Scheduled(cron = "0 0 1 * * *")
    @Transactional
    public void markOverdueTransactions() {
        List<Transaction> overdue = transactionRepository
                .findByStatusAndDueDateBefore(TransactionStatus.BORROWED, LocalDate.now());
        overdue.forEach(t -> {
            t.setStatus(TransactionStatus.OVERDUE);
            long daysOverdue = LocalDate.now().toEpochDay() - t.getDueDate().toEpochDay();
            t.setFineAmount(daysOverdue * DAILY_FINE);
            kafkaTemplate.send(TRANSACTION_TOPIC,
                    String.format("BOOK_OVERDUE:userId=%d:bookId=%d:fine=%.2f",
                            t.getUserId(), t.getBookId(), t.getFineAmount()));
        });
        transactionRepository.saveAll(overdue);
        log.info("Marked {} transactions as overdue", overdue.size());
    }
}
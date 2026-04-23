package com.library.transactionservice.repository;

import com.library.transactionservice.entity.Transaction;
import com.library.transactionservice.entity.Transaction.TransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    List<Transaction> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Transaction> findByUserIdAndStatus(Long userId, TransactionStatus status);

    List<Transaction> findByStatusAndDueDateBefore(TransactionStatus status, LocalDate date);

    boolean existsByUserIdAndBookIdAndStatus(Long userId, Long bookId, TransactionStatus status);

    long countByStatus(TransactionStatus status);
}
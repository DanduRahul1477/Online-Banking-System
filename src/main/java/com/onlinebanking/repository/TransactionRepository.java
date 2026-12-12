package com.onlinebanking.repository;

import com.onlinebanking.entity.Transaction;
import com.onlinebanking.entity.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

/**
 * Repository for querying and persisting Transaction ledger records.
 */
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByAccountAccountNumberOrderByCreatedAtDesc(String accountNumber);

    List<Transaction> findByAccountAccountNumberAndTransactionTypeOrderByCreatedAtDesc(
            String accountNumber, TransactionType transactionType);

    List<Transaction> findByAccountUserIdOrderByCreatedAtDesc(Long userId);

    List<Transaction> findAllByOrderByCreatedAtDesc();

    List<Transaction> findByTransactionTypeOrderByCreatedAtDesc(TransactionType transactionType);

    long countByTransactionType(TransactionType transactionType);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t WHERE t.transactionType = :type")
    BigDecimal sumAmountByType(@Param("type") TransactionType type);
}

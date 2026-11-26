package com.splitter.expense.repository;

import com.splitter.expense.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    @Query("select distinct e from Expense e left join fetch e.splits where e.groupId = :groupId order by e.id")
    List<Expense> findByGroupIdWithSplits(Long groupId);
}

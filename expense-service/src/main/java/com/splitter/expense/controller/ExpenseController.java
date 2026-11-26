package com.splitter.expense.controller;

import com.splitter.expense.dto.*;
import com.splitter.expense.service.ExpenseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ExpenseController {
    private final ExpenseService service;

    @PostMapping("/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse addExpense(@Valid @RequestBody CreateExpenseRequest req) {
        return service.addExpense(req);
    }

    @GetMapping("/expenses/groups/{groupId}")
    public List<ExpenseResponse> listExpenses(@PathVariable Long groupId) {
        return service.listExpenses(groupId);
    }

    @GetMapping("/expenses/groups/{groupId}/balances")
    public List<BalanceResponse> balances(@PathVariable Long groupId) {
        return service.balances(groupId);
    }

    @GetMapping("/expenses/groups/{groupId}/simplify")
    public List<TransferResponse> simplify(@PathVariable Long groupId) {
        return service.simplify(groupId);
    }

    @PostMapping("/settlements")
    @ResponseStatus(HttpStatus.CREATED)
    public SettlementResponse settle(@Valid @RequestBody CreateSettlementRequest req) {
        return service.settle(req);
    }
}

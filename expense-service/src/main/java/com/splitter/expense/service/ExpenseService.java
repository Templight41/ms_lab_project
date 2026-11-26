package com.splitter.expense.service;

import com.splitter.expense.client.GroupClient;
import com.splitter.expense.client.UserClient;
import com.splitter.expense.dto.*;
import com.splitter.expense.entity.Expense;
import com.splitter.expense.entity.ExpenseSplit;
import com.splitter.expense.entity.Settlement;
import com.splitter.expense.exception.BadRequestException;
import com.splitter.expense.repository.ExpenseRepository;
import com.splitter.expense.repository.SettlementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ExpenseService {
    private final ExpenseRepository expenses;
    private final SettlementRepository settlements;
    private final GroupClient groupClient;
    private final UserClient userClient;

    @Transactional
    public ExpenseResponse addExpense(CreateExpenseRequest req) {
        List<Long> participants = new ArrayList<>(new LinkedHashSet<>(req.participants()));
        Set<Long> members = new HashSet<>(groupClient.getMemberIds(req.groupId()));

        requireMember(members, req.paidBy(), req.groupId());
        participants.forEach(p -> requireMember(members, p, req.groupId()));

        Expense e = new Expense();
        e.setGroupId(req.groupId());
        e.setPaidBy(req.paidBy());
        e.setAmount(req.amount().setScale(2, RoundingMode.UNNECESSARY));
        e.setDescription(req.description());

        // Equal split, rounded down to the paisa. The leftover paisa go to the payer
        // (or to the first participant if the payer is not part of the split).
        BigDecimal n = BigDecimal.valueOf(participants.size());
        BigDecimal share = e.getAmount().divide(n, 2, RoundingMode.DOWN);
        BigDecimal leftover = e.getAmount().subtract(share.multiply(n));
        Long absorbs = participants.contains(req.paidBy()) ? req.paidBy() : participants.get(0);
        for (Long p : participants) {
            e.addSplit(p, p.equals(absorbs) ? share.add(leftover) : share);
        }
        return ExpenseResponse.from(expenses.save(e));
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> listExpenses(Long groupId) {
        groupClient.getMemberIds(groupId); // 404 if the group does not exist
        return expenses.findByGroupIdWithSplits(groupId).stream().map(ExpenseResponse::from).toList();
    }

    @Transactional
    public SettlementResponse settle(CreateSettlementRequest req) {
        if (req.fromUser().equals(req.toUser())) {
            throw new BadRequestException("fromUser and toUser must be different");
        }
        Set<Long> members = new HashSet<>(groupClient.getMemberIds(req.groupId()));
        requireMember(members, req.fromUser(), req.groupId());
        requireMember(members, req.toUser(), req.groupId());

        Settlement s = new Settlement();
        s.setGroupId(req.groupId());
        s.setFromUser(req.fromUser());
        s.setToUser(req.toUser());
        s.setAmount(req.amount().setScale(2, RoundingMode.UNNECESSARY));
        return SettlementResponse.from(settlements.save(s));
    }

    /** balance = total paid − total share + settlements sent − settlements received */
    @Transactional(readOnly = true)
    public List<BalanceResponse> balances(Long groupId) {
        Map<Long, BigDecimal> net = netBalances(groupId);
        Map<Long, String> names = userClient.getNames(net.keySet());
        return net.entrySet().stream()
                .map(en -> new BalanceResponse(en.getKey(), names.get(en.getKey()), en.getValue()))
                .toList();
    }

    /** Greedy: repeatedly match the biggest debtor with the biggest creditor. */
    @Transactional(readOnly = true)
    public List<TransferResponse> simplify(Long groupId) {
        Map<Long, BigDecimal> net = netBalances(groupId);
        Comparator<Map.Entry<Long, BigDecimal>> byAmountDesc =
                Comparator.comparing((Map.Entry<Long, BigDecimal> en) -> en.getValue().abs()).reversed()
                        .thenComparing(Map.Entry::getKey);
        PriorityQueue<Map.Entry<Long, BigDecimal>> creditors = new PriorityQueue<>(byAmountDesc);
        PriorityQueue<Map.Entry<Long, BigDecimal>> debtors = new PriorityQueue<>(byAmountDesc);
        net.forEach((user, bal) -> {
            if (bal.signum() > 0) creditors.add(new AbstractMap.SimpleEntry<>(user, bal));
            else if (bal.signum() < 0) debtors.add(new AbstractMap.SimpleEntry<>(user, bal.negate()));
        });

        List<long[]> pairs = new ArrayList<>();
        List<BigDecimal> amounts = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            var c = creditors.poll();
            var d = debtors.poll();
            BigDecimal x = c.getValue().min(d.getValue());
            pairs.add(new long[]{d.getKey(), c.getKey()});
            amounts.add(x);
            BigDecimal cLeft = c.getValue().subtract(x);
            BigDecimal dLeft = d.getValue().subtract(x);
            if (cLeft.signum() > 0) creditors.add(new AbstractMap.SimpleEntry<>(c.getKey(), cLeft));
            if (dLeft.signum() > 0) debtors.add(new AbstractMap.SimpleEntry<>(d.getKey(), dLeft));
        }

        if (pairs.isEmpty()) {
            return List.of();
        }
        Map<Long, String> names = userClient.getNames(net.keySet());
        List<TransferResponse> result = new ArrayList<>();
        for (int i = 0; i < pairs.size(); i++) {
            long from = pairs.get(i)[0], to = pairs.get(i)[1];
            result.add(new TransferResponse(from, names.get(from), to, names.get(to), amounts.get(i)));
        }
        return result;
    }

    /** Net balance per user, including every current member (even at zero). Ordered by user ID. */
    private Map<Long, BigDecimal> netBalances(Long groupId) {
        Map<Long, BigDecimal> net = new TreeMap<>();
        for (Long m : groupClient.getMemberIds(groupId)) {
            net.put(m, BigDecimal.ZERO.setScale(2));
        }
        for (Expense e : expenses.findByGroupIdWithSplits(groupId)) {
            net.merge(e.getPaidBy(), e.getAmount(), BigDecimal::add);
            for (ExpenseSplit s : e.getSplits()) {
                net.merge(s.getUserId(), s.getShare().negate(), BigDecimal::add);
            }
        }
        for (Settlement s : settlements.findByGroupIdOrderById(groupId)) {
            net.merge(s.getFromUser(), s.getAmount(), BigDecimal::add);
            net.merge(s.getToUser(), s.getAmount().negate(), BigDecimal::add);
        }
        return net;
    }

    private static void requireMember(Set<Long> members, Long userId, Long groupId) {
        if (!members.contains(userId)) {
            throw new BadRequestException("User " + userId + " is not a member of group " + groupId);
        }
    }
}

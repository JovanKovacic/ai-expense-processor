package com.nqode.expense_processor.model;

import java.math.BigDecimal;

public record ExpenseResult(
        String id,
        String category,
        BigDecimal amountEur,
        String decision,
        String reasoning
) {}

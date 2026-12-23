package com.nqode.expense_processor.model;

import java.math.BigDecimal;

public record ExpenseClaim(
        String id,
        String employee,
        String submittedDate,
        BigDecimal amountEur,
        String description,
        String document
) {}
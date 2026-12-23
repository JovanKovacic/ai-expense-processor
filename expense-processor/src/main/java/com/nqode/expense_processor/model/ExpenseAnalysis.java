package com.nqode.expense_processor.model;

import java.math.BigDecimal;

public record ExpenseAnalysis(
        String category,
        BigDecimal amountEur,
        Boolean businessPurpose,
        Boolean containsAlcohol,
        Boolean personalExpense,
        Boolean mealWithClient,
        String clientName,
        String transportType,
        Integer accommodationNights,
        String description
) {}

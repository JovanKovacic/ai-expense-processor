package com.nqode.expense_processor.service;

import com.nqode.expense_processor.model.ExpenseAnalysis;
import com.nqode.expense_processor.model.ExpenseClaim;
import com.nqode.expense_processor.model.ExpenseResult;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

@Service
public class ExpenseDecisionService {

    public ExpenseResult evaluate(
            ExpenseClaim claim,
            ExpenseAnalysis analysis,
            Set<String> duplicateDocuments) {

        String category = analysis.category() == null
                ? "other"
                : analysis.category().toLowerCase().trim();

        BigDecimal amount = analysis.amountEur();

        // Duplicate document
        if (duplicateDocuments.contains(
                claim.document().trim().toLowerCase())) {

            return result(claim, category, amount,
                    "MANUAL_REVIEW",
                    "This document was submitted more than once. Reviewer should verify duplicate submissions.");
        }

        // Missing or invalid amount
        if (amount == null) {
            return result(claim, category, null,
                    "MANUAL_REVIEW",
                    "The document amount could not be determined. Reviewer should verify the invoice.");
        }

        // Credit note
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return result(claim, category, amount,
                    "MANUAL_REVIEW",
                    "Negative amount detected. Reviewer should verify the credit note.");
        }

        // Claim amount mismatch
        if (claim.amountEur() == null ||
                claim.amountEur().subtract(amount).abs()
                        .compareTo(new BigDecimal("0.01")) > 0) {

            return result(claim, category, amount,
                    "MANUAL_REVIEW",
                    "Claim amount does not match the document. Reviewer should verify the correct amount.");
        }

        // Alcohol
        if (Boolean.TRUE.equals(analysis.containsAlcohol())) {
            return result(claim, category, amount,
                    "REJECTED",
                    "The expense contains alcohol, which is not reimbursed.");
        }

        // Personal expenses
        if (Boolean.TRUE.equals(analysis.personalExpense())) {
            return result(claim, category, amount,
                    "REJECTED",
                    "Personal expenses are not reimbursed.");
        }

        // Business purpose
        if (Boolean.FALSE.equals(analysis.businessPurpose())) {
            return result(claim, category, amount,
                    "REJECTED",
                    "The expense does not have a clear business purpose.");
        }

        if (analysis.businessPurpose() == null) {
            return result(claim, category, amount,
                    "MANUAL_REVIEW",
                    "Reviewer should verify the business purpose.");
        }

        // Meal
        if (category.equals("meal")) {

            BigDecimal limit = new BigDecimal("30");

            if (Boolean.TRUE.equals(analysis.mealWithClient())
                    && analysis.clientName() != null
                    && !analysis.clientName().isBlank()) {

                limit = new BigDecimal("80");
            }

            if (amount.compareTo(limit) <= 0) {
                return result(claim, category, amount,
                        "APPROVED",
                        "Meal expense is within the allowed limit of "
                                + limit + " EUR.");
            }

            return result(claim, category, amount,
                    "REJECTED",
                    "Meal expense exceeds the allowed limit of "
                            + limit + " EUR.");
        }

        // Transport
        if (category.equals("transport")) {

            String type = analysis.transportType();

            if ("PUBLIC_TRANSPORT".equals(type)) {
                return result(claim, category, amount,
                        "APPROVED",
                        "Public transport expenses are always approved.");
            }

            if ("TAXI".equals(type)) {
                return result(claim, category, amount,
                        "APPROVED",
                        "Taxi expense is for business purposes.");
            }

            return result(claim, category, amount,
                    "MANUAL_REVIEW",
                    "Reviewer should verify the type and business purpose of transport.");
        }

        // Accommodation
        if (category.equals("accommodation")) {

            Integer nights = analysis.accommodationNights();

            if (nights == null || nights <= 0) {
                return result(claim, category, amount,
                        "MANUAL_REVIEW",
                        "Reviewer should verify the number of accommodation nights.");
            }

            BigDecimal perNight = amount.divide(
                    BigDecimal.valueOf(nights),
                    2,
                    RoundingMode.HALF_UP);

            if (perNight.compareTo(new BigDecimal("120")) <= 0) {
                return result(claim, category, amount,
                        "APPROVED",
                        "Accommodation cost is within the 120 EUR per night limit.");
            }

            return result(claim, category, amount,
                    "MANUAL_REVIEW",
                    "Accommodation cost exceeds 120 EUR per night. Reviewer should verify the expense.");
        }

        // Equipment, software and services
        if (Set.of("equipment", "software", "services").contains(category)) {

            if (amount.compareTo(new BigDecimal("200")) <= 0) {
                return result(claim, category, amount,
                        "APPROVED",
                        "Expense is within the 200 EUR allowed limit.");
            }

            return result(claim, category, amount,
                    "MANUAL_REVIEW",
                    "Amount exceeds 200 EUR. Reviewer should verify the expense.");
        }

        // Unknown category or no specific policy
        return result(claim, category, amount,
                "MANUAL_REVIEW",
                "Reviewer should verify the expense category and applicable policy.");
    }

    private ExpenseResult result(
            ExpenseClaim claim,
            String category,
            BigDecimal amount,
            String decision,
            String reasoning) {

        return new ExpenseResult(
                claim.id(),
                category,
                amount,
                decision,
                reasoning
        );
    }
}
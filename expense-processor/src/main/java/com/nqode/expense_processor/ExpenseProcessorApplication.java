
package com.nqode.expense_processor;

import com.nqode.expense_processor.model.ExpenseClaim;
import com.nqode.expense_processor.model.ExpenseAnalysis;
import com.nqode.expense_processor.model.ExpenseResult;

import com.nqode.expense_processor.service.CsvService;
import com.nqode.expense_processor.service.PdfService;
import com.nqode.expense_processor.service.GeminiService;
import com.nqode.expense_processor.service.ExpenseDecisionService;
import com.nqode.expense_processor.service.ResultsCsvService;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;

@SpringBootApplication
public class ExpenseProcessorApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExpenseProcessorApplication.class, args);
    }

    @Bean
    CommandLineRunner run(
            CsvService csvService,
            PdfService pdfService,
            GeminiService geminiService,
            ExpenseDecisionService decisionService,
            ResultsCsvService resultsCsvService) {

        return args -> {

            Path csvPath = Path.of("input", "claims.csv");
            Path documentsPath = Path.of("documents");
            Path outputPath = Path.of("output", "results.csv");

            List<ExpenseClaim> claims = csvService.loadClaims(csvPath);

            // Find duplicate document submissions
            Map<String, Long> documentCounts = claims.stream()
                    .collect(Collectors.groupingBy(
                            ExpenseClaim::document,
                            Collectors.counting()));

            Set<String> duplicates = documentCounts.entrySet().stream()
                    .filter(entry -> entry.getValue() > 1)
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toSet());

            List<ExpenseResult> results = new ArrayList<>();

            System.out.println("\n========== AI EXPENSE PROCESSOR ==========");
            System.out.println("Claims loaded: " + claims.size());

            for (int i = 0; i < claims.size(); i++) {

                ExpenseClaim claim = claims.get(i);

                System.out.println("\nProcessing claim "
                        + (i + 1) + "/" + claims.size()
                        + " - ID: " + claim.id());

                try {

                    Path pdfPath = documentsPath.resolve(claim.document());

                    if (!Files.exists(pdfPath)) {
                        throw new IllegalStateException(
                                "PDF not found: " + claim.document());
                    }

                    String documentText = pdfService.extractText(pdfPath);

                    if (documentText.isBlank()) {
                        throw new IllegalStateException("PDF is empty");
                    }

                    // Respect Gemini rate limit: approximately 14 requests/minute
                    if (i > 0) {
                        Thread.sleep(4200);
                    }

                    // AI analysis
                    ExpenseAnalysis analysis =
                            geminiService.analyze(documentText, claim.description());

                    // Business rules
                    ExpenseResult result = decisionService.evaluate(
                            claim, analysis, duplicates);

                    results.add(result);

                    System.out.println("Category: " + result.category());
                    System.out.println("Amount: " + result.amountEur());
                    System.out.println("Decision: " + result.decision());

                } catch (Exception e) {

                    System.err.println("Failed claim "
                            + claim.id() + ": " + e.getMessage());

                    results.add(new ExpenseResult(
                            claim.id(),
                            "other",
                            null,
                            "MANUAL_REVIEW",
                            "Automatic processing failed. Reviewer should inspect the document. "
                                    + e.getMessage()
                    ));
                }
            }

            resultsCsvService.saveResults(results, outputPath);

            System.out.println("\n========== PIPELINE FINISHED ==========");
            System.out.println("Processed: " + results.size());
            System.out.println("Results saved to: " + outputPath);
        };
    }
}

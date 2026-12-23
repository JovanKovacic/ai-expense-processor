package com.nqode.expense_processor.service;

import com.nqode.expense_processor.model.ExpenseResult;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Service
public class ResultsCsvService {

    public void saveResults(List<ExpenseResult> results, Path outputPath)
            throws IOException {

        Files.createDirectories(outputPath.getParent());

        try (BufferedWriter writer = Files.newBufferedWriter(
                    outputPath, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(
                    writer,
                    CSVFormat.DEFAULT.builder()
                            .setHeader("id", "category", "amount_eur",
                                    "decision", "reasoning")
                            .build())) {

            for (ExpenseResult result : results) {

                String amount = result.amountEur() == null
                        ? ""
                        : result.amountEur()
                                .setScale(2, RoundingMode.HALF_UP)
                                .toPlainString();

                printer.printRecord(
                        result.id(),
                        result.category(),
                        amount,
                        result.decision(),
                        result.reasoning()
                );
            }
        }
    }
}

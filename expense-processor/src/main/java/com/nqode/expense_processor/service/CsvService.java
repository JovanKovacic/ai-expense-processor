package com.nqode.expense_processor.service;

import com.nqode.expense_processor.model.ExpenseClaim;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class CsvService {

    public List<ExpenseClaim> loadClaims(Path filePath) throws IOException {

        List<ExpenseClaim> claims = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(
                filePath, StandardCharsets.UTF_8);

             CSVParser parser = CSVParser.parse(
                     reader,
                     CSVFormat.DEFAULT.builder()
                             .setHeader()
                             .setSkipHeaderRecord(true)
                             .setTrim(true)
                             .get())) {

            for (CSVRecord record : parser) {

                ExpenseClaim claim = new ExpenseClaim(
                        record.get("id"),
                        record.get("employee"),
                        record.get("submitted_date"),
                        new BigDecimal(record.get("amount_eur")),
                        record.get("description"),
                        record.get("document")
                );

                claims.add(claim);
            }
        }

        return claims;
    }
}

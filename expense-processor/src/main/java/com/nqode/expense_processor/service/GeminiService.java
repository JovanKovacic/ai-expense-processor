
package com.nqode.expense_processor.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;

import com.nqode.expense_processor.model.ExpenseAnalysis;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;

import java.util.List;
import java.util.Map;

@Service
public class GeminiService {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Value("${gemini.api-key}")
    private String apiKey;

    @Value("${gemini.model}")
    private String model;

    public GeminiService(ObjectMapper objectMapper) {

        this.restClient = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com")
                .build();

        this.objectMapper = objectMapper;
    }

    public ExpenseAnalysis analyze(String documentText, String claimDescription) {

    	String prompt = """
    	        You are an expense document analysis assistant.
    	        Your task is to extract accurate information from an invoice or receipt.

    	        Analyze BOTH the employee's claim description and the PDF document.

    	        Extract the following fields:

    	        1. category:
    	           Exactly one of:
    	           meal, transport, accommodation, equipment,
    	           software, services, other.

    	        2. amountEur:
    	           Total expense amount in EUR as a number.
    	           Use the final payable amount, not subtotal or tax.
    	           Preserve negative amounts for credit notes.
    	           Do not invent currency conversions.

    	        3. businessPurpose:
    	           true if the employee's description clearly explains
    	           a legitimate business purpose consistent with the document.
    	           false if the expense clearly has no business purpose.
    	           null if the purpose cannot be determined.

    	        4. containsAlcohol:
    	           true if the document includes alcohol.
    	           Otherwise false.

    	        5. personalExpense:
    	           true if the expense is clearly personal.
    	           Otherwise false.

    	        6. mealWithClient:
    	           true if the meal was with a client.
    	           Otherwise false.

    	        7. clientName:
    	           The client's name if explicitly stated.
    	           Otherwise null.

    	        8. transportType:
    	           Exactly one of:
    	           PUBLIC_TRANSPORT, TAXI, OTHER, NONE, UNKNOWN.

    	        9. accommodationNights:
    	           Number of accommodation nights if identifiable.
    	           Otherwise null.

    	        10. description:
    	            Short explanation of what was purchased and its purpose.

    	        IMPORTANT RULES:

    	        - Use the employee's claim description as context
    	          when determining business purpose.
    	        - The claim description is not proof that the expense is valid.
    	        - Compare the description with the actual invoice.
    	        - Do not assume a business purpose if there is insufficient evidence.
    	        - For meals with clients, identify the client only if their name
    	          is explicitly stated.
    	        - For transport, distinguish public transport from taxis.
    	        - For accommodation, identify the actual number of nights.
    	        - If multiple expense categories exist, select the category
    	          with the largest total amount.
    	        - Read all relevant invoice details carefully.
    	        - Do not confuse invoice numbers, dates, taxes or subtotals
    	          with the final payable amount.
    	        - If information is missing, use null where the field allows it.
    	        - Never invent information.
    	        - Do NOT make the final approval or rejection decision.
    	          The application will apply the expense policy separately.

    	        EMPLOYEE'S CLAIM DESCRIPTION:
    	        """ + claimDescription + """

    	        PDF DOCUMENT:
    	        """ + documentText + """

    	        Return ONLY valid JSON with these exact field names:
    	        category, amountEur, businessPurpose, containsAlcohol,
    	        personalExpense, mealWithClient, clientName, transportType,
    	        accommodationNights, description.
    	        """;

        Map<String, Object> request = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(
                                Map.of("text", prompt)
                        ))
                ),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json"
                )
        );

        for (int attempt = 1; attempt <= 3; attempt++) {

            try {

                JsonNode response = restClient.post()
                        .uri("/v1beta/models/{model}:generateContent", model)
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .body(JsonNode.class);

                if (response == null) {
                    throw new IllegalStateException("Empty Gemini response");
                }

                JsonNode candidates = response.path("candidates");

                if (!candidates.isArray() || candidates.isEmpty()) {
                    throw new IllegalStateException(
                            "Gemini returned no candidates: " + response);
                }

                String json = candidates.get(0)
                        .path("content")
                        .path("parts")
                        .get(0)
                        .path("text")
                        .asText();

                return objectMapper.readValue(json, ExpenseAnalysis.class);

            } catch (RestClientResponseException e) {

                int status = e.getStatusCode().value();

                if ((status != 429 && status != 503) || attempt == 3) {
                    throw new RuntimeException(
                            "Gemini API error: HTTP " + status, e);
                }

                System.out.println(
                        "Gemini returned HTTP " + status
                        + ". Retry attempt " + (attempt + 1));

                waitBeforeRetry(attempt);

            } catch (ResourceAccessException e) {

                if (attempt == 3) {
                    throw new RuntimeException(
                            "Gemini connection failed after 3 attempts", e);
                }

                System.out.println(
                        "Connection error. Retry attempt " + (attempt + 1));

                waitBeforeRetry(attempt);

            } catch (Exception e) {

                throw new RuntimeException(
                        "Failed to analyze document: " + e.getMessage(), e);
            }
        }

        throw new RuntimeException("Gemini analysis failed");
    }

    private void waitBeforeRetry(int attempt) {

        try {
            Thread.sleep(attempt * 2000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Retry interrupted", e);
        }
    }
}

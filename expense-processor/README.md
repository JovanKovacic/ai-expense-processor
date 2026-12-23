# AI Expense Processor

An AI-powered expense processing pipeline built with Java, Spring Boot, and Google Gemini API.

The application automatically processes employee expense claims, extracts information from PDF invoices and receipts, and evaluates each claim against predefined company expense policies.

## Technologies

- Java 21
- Spring Boot
- Google Gemini API (`gemini-flash-lite-latest`)
- Apache PDFBox
- Apache Commons CSV
- Maven

## How It Works

The pipeline consists of the following steps:

1. Loads employee expense claims from `input/claims.csv`.
2. Identifies duplicate document submissions.
3. Extracts text from PDF invoices and receipts.
4. Sends the extracted text and employee claim description to Google Gemini.
5. Uses AI to identify the expense category, amount, business purpose, and other relevant information.
6. Applies deterministic Java business rules to determine the final decision.
7. Exports the results to `output/results.csv`.

## Expense Policies

The application implements the following rules:

- Meals: Maximum €30, or €80 when dining with a named client.
- Public transport: Always approved.
- Taxi: Approved only for business purposes.
- Accommodation: Maximum €120 per night.
- Equipment, software, and services: Expenses up to €200 are approved. Higher amounts require manual review.
- Alcohol: Not reimbursed.
- Personal expenses: Not reimbursed.
- Missing business purpose: Requires manual review.
- Amount discrepancies: Require manual review.
- Duplicate documents: Require manual review.
- Credit notes (negative amounts): Require manual review.

## Setup

### Requirements

- Java 21 or newer
- Maven
- Google Gemini API key

### Configure API Key

The application uses the Google Gemini API Free Tier.

Set your API key as an environment variable.

**Windows CMD:**

```bash
set GEMINI_API_KEY=your_api_key_here
```

**Windows PowerShell:**

```powershell
$env:GEMINI_API_KEY="your_api_key_here"
```

The API key is read from the environment and is not stored in the source code.

### Run the Application

From the project root directory:

```bash
mvn spring-boot:run
```

Alternatively, run `ExpenseProcessorApplication.java` from your IDE.

## Input and Output

**Input:**
- `input/claims.csv` – employee expense claims.
- `documents/` – PDF invoices and receipts.

**Output:**
- `output/results.csv` – processed expense claims.

The output CSV contains:

`id, category, amount_eur, decision, reasoning`

Possible decisions:

- `APPROVED`
- `REJECTED`
- `MANUAL_REVIEW`

## Error Handling

The application includes retry handling for temporary Gemini API errors, including HTTP 429 and 503 responses.

If automatic processing fails, the claim is recorded as `MANUAL_REVIEW` instead of stopping the entire pipeline.

A delay between API requests helps respect API rate limits.

## Design Decisions

The solution separates AI-based document analysis from deterministic business logic.

Gemini is responsible for extracting information from unstructured documents, while Java applies the expense policies and makes the final decision.

This separation makes the business rules predictable, easier to maintain, and independent of the AI model.

## Possible Improvements

- Add automated unit and integration tests.
- Introduce confidence scores for AI-extracted information.
- Add support for scanned PDFs using OCR.
- Improve duplicate detection using document content hashes.
- Add regression tests to compare prompt and model versions.
- Introduce persistent processing logs and resumable execution.

## AI Model

The project uses Google's `gemini-flash-lite-latest` model through the Gemini API Free Tier.

The model was selected for its lightweight design, fast responses, and suitability for structured information extraction.

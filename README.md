# Smart Resume Evaluator

This Spring AI workshop API compares a resume with a job description using OpenAI. It returns a match score, a summary, strengths, missing skills, and recommendations.

## Run on Windows

Use JDK 21 or a compatible newer JDK. Set `OPENAI_API_KEY` in your Windows user environment. Open **Command Prompt** (`cmd.exe`) from the Start menu and run this check in the window where you will start the app.

```bat
if defined OPENAI_API_KEY (echo OPENAI_API_KEY is set) else (echo OPENAI_API_KEY is missing)
```

If the key is missing, open a fresh Command Prompt after saving the variable. In IntelliJ, set it in the app's run configuration or restart IntelliJ to inherit the Windows variable.

From the project directory, start the app.

```bat
mvnw.cmd spring-boot:run
```

## Evaluate a resume

Keep the app running. Open a second **Command Prompt**, paste the line below, and press Enter. It sends a fake resume and job description to `POST /api/evaluate` and prints the HTTP status and JSON body.

```bat
curl.exe -sS -i -H "Content-Type: application/json" --data-raw "{\"resume\":\"Alex Example built Java 21 REST APIs with Spring Boot, PostgreSQL, and JUnit. Alex added integration tests for order workflows.\",\"jobDescription\":\"Backend developer. Required: build REST APIs with Java and Spring Boot, use PostgreSQL, write automated tests, and package services with Docker.\"}" http://localhost:8080/api/evaluate
```

Example response, shortened from the live demo. The match score is an estimate from 0 to 100 and can vary between requests.

```json
{
  "matchScore": 80,
  "summary": "The resume shows Java, Spring Boot, PostgreSQL, and automated testing experience. It does not show Docker experience.",
  "strengths": ["Built REST APIs using Java (Java 21) with Spring Boot"],
  "missingSkills": ["Docker (containerization / packaging of services)"],
  "recommendations": ["Add a Dockerfile to a Spring Boot project and document how to build and run the image locally."]
}
```

The API returns HTTP 400 if either input is blank or missing.

If you see HTTP 502 after setting or changing the key, stop the app with **Ctrl+C** in its launch window. Start it again from a Command Prompt that passes the key check above, then retry the request.

## Evaluate a PDF resume

Send a text-based PDF as `resume` and plain text as `jobDescription`. The response has the same five fields as the text API.

```bat
curl.exe -sS -i -F "resume=@resume.pdf;type=application/pdf" -F "jobDescription=Backend developer. Requires Java, Spring Boot, and Docker." http://localhost:8080/api/evaluate/pdf
```

The app extracts the PDF text locally and replaces detected contact details with `[REDACTED]` in both inputs before sending them to OpenAI. Redaction covers common email addresses, North American and Swedish phone formats, and labeled or recognizable English and Swedish street address lines. Other formats may remain visible. Use synthetic documents for the workshop demo.

The PDF limit is 2 MB and the multipart request limit is 3 MB. A missing or blank input, unreadable PDF, or PDF without extractable text returns HTTP 400. An upload exceeding the configured limits returns HTTP 413. Use a PDF with selectable text and permission to extract it.

## Run the offline tests

```bat
mvnw.cmd test
```

The tests use a stub chat model and run without an OpenAI API key.

See the live demo, experiment results, and walkthrough in the [workshop plan](plan.md#results).

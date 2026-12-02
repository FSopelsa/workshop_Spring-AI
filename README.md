# Smart Resume Evaluator

This Spring AI workshop API compares a resume with a job description using OpenAI. It returns a match score, a summary, strengths, missing skills, and recommendations.

## Run on Windows

Use JDK 21 or a compatible newer JDK. Set `OPENAI_API_KEY` in your Windows user environment and open a new PowerShell window. If you launch from IntelliJ, you can set the same variable in the local run configuration.

From the project directory, start the app.

```powershell
.\mvnw.cmd spring-boot:run
```

## Evaluate a resume

In a second PowerShell window, send synthetic text to `POST /api/evaluate`.

```powershell
$body = @'
{
  "resume": "Alex Example built Java 21 REST APIs with Spring Boot, PostgreSQL, and JUnit. Alex added integration tests for order workflows.",
  "jobDescription": "Backend developer. Required: build REST APIs with Java and Spring Boot, use PostgreSQL, write automated tests, and package services with Docker."
}
'@

Invoke-RestMethod -Method Post `
  -Uri 'http://localhost:8080/api/evaluate' `
  -ContentType 'application/json' `
  -Body $body | ConvertTo-Json -Depth 4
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

## Run the offline tests

```powershell
.\mvnw.cmd test
```

The tests use a stub chat model and run without an OpenAI API key.

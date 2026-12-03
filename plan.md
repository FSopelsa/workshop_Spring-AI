# Smart Resume Evaluator workshop completion plan

## What the teacher wants

Build an API that compares a text resume with a text job description and returns a structured evaluation. The evaluation should identify strengths backed by the resume, job requirements the resume leaves unverified, and concrete next steps. The workshop teaches three techniques. [Workshop brief](Spring-AI-Workshop.md#core-concepts--learning-goals)

- Use a **system persona** to guide the model's perspective, priorities, and tone.
- Bind the two documents at request time with a **prompt template** so the same instructions work for different inputs.
- Map the model response to a **Java record** so API clients can use the score and lists directly.

## Current state

- **API and setup.** `POST /api/evaluate` accepts `resume` and `jobDescription`. Missing or blank input returns HTTP 400 before the model call. The Maven project targets Java 21 with Spring Boot 4.2.0 and Spring AI 2.1.0. It configures OpenAI with `OPENAI_API_KEY` and defaults to `gpt-5-mini`. [Controller](src/main/java/se/lexicon/resumeevaluator/EvaluationController.java), [build](pom.xml), [configuration](src/main/resources/application.properties)
- **Prompts.** `recruiter.st` sets the senior technical recruiter persona and asks for job-relevant evidence. `evaluate.st` puts the resume and job description in separate sections. `EvaluationService` binds both placeholders from the request. [System prompt](src/main/resources/prompts/recruiter.st), [user template](src/main/resources/prompts/evaluate.st), [service](src/main/java/se/lexicon/resumeevaluator/EvaluationService.java)
- **Structured output.** `.call().entity(Evaluation.class)` maps the model response to `matchScore`, `summary`, `strengths`, `missingSkills`, and `recommendations`. Java validation checks the mapped values, including the 0–100 score range. An unusable response returns HTTP 502. [Evaluation record](src/main/java/se/lexicon/resumeevaluator/Evaluation.java), [Spring AI converters](https://github.com/spring-projects/spring-ai/blob/main/spring-ai-docs/src/main/antora/modules/ROOT/pages/structured-output/converters.adoc)
- **Text baseline.** The seven original tests cover prompt binding, typed JSON, invalid input, invalid scores, and malformed model output. The README has Windows run instructions and a sample response. See Results for the completed demos and the expanded test count. [Tests](src/test/java/se/lexicon/resumeevaluator/EvaluationControllerTest.java), [README](README.md)

## Finish the core workshop

The required text features are in place. Refresh the demo evidence for the hand-in.

1. **Run the README demo on the current checkout.** Send the synthetic Java and Spring Boot resume to the job that requires Docker. Verify HTTP 200 and all five response fields. Check that the strengths cite evidence in the resume, Docker appears under missing skills, the recommendation gives a concrete action, and the score is in range. Send a blank field and verify HTTP 400.
2. **Prepare the walkthrough.** Keep one example request and response with the test result. Trace the two input fields into the user template. Show how the recruiter prompt asks for evidence and how the evaluation record gives the API its JSON shape. Explain that missing skills are requirements the resume leaves unverified. Treat the exact score as a model estimate.

The hand-in is ready when the demo results and the seven passing tests can be shown together.

## Optional PDF extension

1. **Accept a resume PDF and job description text.** Add a multipart `POST /api/evaluate/pdf` route and keep the text route available. Use Apache PDFBox to extract text locally in page order. Use upload size limits and return a clear client error for an invalid PDF or one with no extractable text. [Workshop PDF task](Spring-AI-Workshop.md#optional-task-support-pdf-uploads)
2. **Redact before evaluation.** Replace detected email addresses, phone numbers, and recognizable street addresses with `[REDACTED]` in both submitted inputs. Document the address formats covered. Pass the resulting strings to the existing evaluation service and return the same JSON fields.
3. **Prove the privacy step with synthetic inputs.** Capture the prompt in the stub chat model. Verify the original contact details are absent, `[REDACTED]` is present, and Java and Docker evidence survives extraction and redaction. Verify invalid and textless files fail before the model call.

## Preliminary

1. **Measure the persona effect.** Compare the recruiter persona with a neutral evaluator. Keep the model, inputs, evaluation criteria, and output format fixed. Compare evidence cited, tone, and how actionable the advice is. This is the first experiment to run after the core demo.
2. **Change one piece of evidence.** Add one sentence about building and running a Docker image to the synthetic resume. Check whether Docker moves from missing skills to strengths. Repeat with a job that lists Docker as preferred and compare how the rationale weighs the gap. Record the observed results without expecting an exact score.
3. **Compare valid JSON with good judgment.** Inspect a raw model reply and the mapped `Evaluation` for the same exercise. Use the existing malformed-response test to show what mapping catches. Then manually inspect a well-formed evaluation that credits an unsupported skill to show why the response still needs an evidence check.

## Results

### Live text demo

The README request returned HTTP 200 on December 3, 2026. Its score was **90**. The response credited Java 21, Spring Boot REST APIs, PostgreSQL, JUnit, and integration tests. Docker was the only missing skill. The first recommendation was to create a Dockerfile for an existing service and document how to build and run the image. A separate request with a blank resume returned HTTP 400.

For the walkthrough, follow `resume` and `jobDescription` from the request into `evaluate.st`. The recruiter prompt asks the model to cite job-relevant evidence. The model identified Docker as a gap because the job required it and the resume supplied no Docker evidence. Spring AI mapped the reply to `Evaluation` and the controller returned its score, summary, strengths, missing skills, and recommendations as JSON.

### Preliminary experiments

Each case used `gpt-5-mini`, the workshop template, and the same output schema. The neutral condition replaced only the system prompt's first sentence with “You are a neutral resume evaluator.” The evidence condition added “Alex wrote a Dockerfile for a Spring Boot API and built and ran its Docker image.” The preferred-skill condition moved Docker to a separate preferred requirement. Each condition ran once.

| Condition | Score | Observed result |
| --- | ---: | --- |
| Recruiter, Docker required | 85 | Flagged Docker. Asked for concrete resume evidence such as an image name and build and run commands. |
| Neutral evaluator, Docker required | 85 | Flagged the same gap and gave similarly actionable advice. Also suggested quantifying API and testing work. |
| Recruiter, added one sentence about building and running a Docker image | 95 | Listed Docker under strengths and returned an empty missing-skills list. |
| Recruiter, Docker preferred, original resume | 95 | Kept Docker under missing skills and described it as a preferred qualification. |

- **Persona.** Both roles grounded their main conclusions in the resume. The recruiter emphasized artifacts a recruiter could inspect. The neutral version also suggested practical Docker work. These single runs offer examples of tone and emphasis. More repetitions would be needed to isolate a consistent persona effect.
- **Evidence and priorities.** Adding a Docker example changed the category Docker appeared in. Changing Docker from required to preferred changed the rationale while the evidence gap remained. The required-skill baseline scored 90 in the API demo and 85 in the experiment. Use the evidence and explanation to assess quality and treat the score as approximate.
- **Structured output.** `responseEntity(Evaluation.class)` exposed the raw model text and the mapped record from the same call. All four replies mapped and passed Java validation. The offline test verifies HTTP 502 for non-JSON. A deliberately fabricated, well-formed evaluation credited Docker on the original resume and passed validation. Shape and score range are testable in Java. Claims about experience still need comparison with the source text.

### PDF extension

The first test run with Spring AI's PDF reader showed that layout spacing split a synthetic phone number. The final route uses Apache PDFBox directly to extract pages in order and close each PDF after reading. It collapses horizontal whitespace before redaction so extra spaces within a phone number are handled. Tests observe the exact prompt sent to the stub model and check both contact removal and preservation of evaluation evidence. [PDF demo instructions](README.md#evaluate-a-pdf-resume)

A fresh offline build with `mvnw.cmd -o verify` passed all **11 tests** and packaged the executable JAR. The packaged app returned HTTP 200 for a synthetic PDF and job description, with a score of **80** and Docker as the gap. It returned HTTP 400 for an invalid PDF and HTTP 413 for a 2 MiB plus one byte upload.

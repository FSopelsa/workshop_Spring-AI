package se.lexicon.resumeevaluator;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EvaluationController.class)
@Import({EvaluationService.class, PdfEvaluationService.class, EvaluationControllerTest.StubConfiguration.class})
class EvaluationControllerTest {

    private static final String REQUEST = """
            {"resume":"Built Spring Boot APIs in Java {sample}.","jobDescription":"Requires Java and Docker."}
            """;

    private static final String RESPONSE = """
            {
              "matchScore": 70,
              "summary": "The resume shows Java experience.",
              "strengths": ["Built APIs in Java"],
              "missingSkills": ["Docker"],
              "recommendations": ["Build and containerize a sample API."]
            }
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubChatModel model;

    @BeforeEach
    void resetStub() {
        model.lastPrompt = null;
        model.response = RESPONSE;
    }

    @Test
    void evaluatesTextAndReturnsTypedJson() throws Exception {
        evaluate(REQUEST)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchScore").value(70))
                .andExpect(jsonPath("$.summary").value("The resume shows Java experience."))
                .andExpect(jsonPath("$.strengths[0]").value("Built APIs in Java"))
                .andExpect(jsonPath("$.missingSkills[0]").value("Docker"))
                .andExpect(jsonPath("$.recommendations[0]").value("Build and containerize a sample API."));

        assertThat(model.lastPrompt.getSystemMessage().getText()).contains("senior technical recruiter");
        assertThat(model.lastPrompt.getUserMessage().getText())
                .contains("Built Spring Boot APIs in Java {sample}.", "Requires Java and Docker.")
                .doesNotContain("{resumeText}", "{jobDescriptionText}");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"resume\":\"  \",\"jobDescription\":\"Requires Java.\"}",
            "{\"resume\":\"Built a Java API.\",\"jobDescription\":\"\"}",
            "{\"resume\":\"Built a Java API.\"}"
    })
    void rejectsMissingOrBlankInputWithoutCallingModel(String request) throws Exception {
        evaluate(request).andExpect(status().isBadRequest());
        assertThat(model.lastPrompt).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"101", "null"})
    void rejectsInvalidScore(String invalidScore) throws Exception {
        model.response = RESPONSE.replace("70", invalidScore);

        evaluate(REQUEST)
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("OpenAI returned an incomplete or invalid evaluation."));
    }

    @Test
    void rejectsUnparseableModelOutput() throws Exception {
        model.response = "This is not JSON.";

        evaluate(REQUEST)
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("OpenAI could not return a usable evaluation."));
    }

    @Test
    void extractsPdfPagesAndRedactsBothInputsBeforeCallingModel() throws Exception {
        var pdf = pdf(List.of(
                List.of("alex@example.test", "+1 (202) 555-0127", "123 Example Street, Springfield, IL 62701",
                        "Built REST APIs in Java 21."),
                List.of("Added Docker support.")));

        mvc.perform(multipart("/api/evaluate/pdf").file(pdf)
                        .param("jobDescription", """
                                Requires Java and Docker.
                                hiring@example.test
                                +46 70 123 45 67
                                Exempelgatan 12, 123 45 Stockholm
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchScore").value(70))
                .andExpect(jsonPath("$.summary").isString())
                .andExpect(jsonPath("$.strengths").isArray())
                .andExpect(jsonPath("$.missingSkills").isArray())
                .andExpect(jsonPath("$.recommendations").isArray());

        String prompt = model.lastPrompt.getUserMessage().getText();
        assertThat(prompt).contains("[REDACTED]", "Requires Java and Docker.")
                .containsSubsequence("Built REST APIs in Java 21.", "Added Docker support.")
                .doesNotContain("alex@example.test", "(202)", "555-0127", "123 Example Street", "Springfield",
                        "hiring@example.test", "+46 70 123 45 67", "Exempelgatan", "Stockholm");
        assertThat(prompt.split("\\[REDACTED\\]", -1)).hasSize(7);
    }

    @Test
    void rejectsInvalidPdfWithoutCallingModel() throws Exception {
        var invalid = new MockMultipartFile("resume", "resume.pdf", "application/pdf",
                "Not a PDF.".getBytes(StandardCharsets.UTF_8));

        mvc.perform(multipart("/api/evaluate/pdf").file(invalid).param("jobDescription", "Requires Java."))
                .andExpect(status().isBadRequest());
        assertThat(model.lastPrompt).isNull();
    }

    @Test
    void rejectsPdfWithoutExtractableTextWithoutCallingModel() throws Exception {
        mvc.perform(multipart("/api/evaluate/pdf").file(pdf(List.of(List.of())))
                        .param("jobDescription", "Requires Java."))
                .andExpect(status().isBadRequest());
        assertThat(model.lastPrompt).isNull();
    }

    @Test
    void rejectsBlankMultipartJobDescriptionWithoutCallingModel() throws Exception {
        mvc.perform(multipart("/api/evaluate/pdf").file(pdf(List.of(List.of("Built Java APIs."))))
                        .param("jobDescription", " "))
                .andExpect(status().isBadRequest());
        assertThat(model.lastPrompt).isNull();
    }

    private static MockMultipartFile pdf(List<List<String>> pages) throws IOException {
        try (var document = new PDDocument(); var bytes = new ByteArrayOutputStream()) {
            for (var lines : pages) {
                var page = new PDPage();
                document.addPage(page);
                try (var content = new PDPageContentStream(document, page)) {
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    content.beginText();
                    content.setLeading(16);
                    content.newLineAtOffset(70, 700);
                    for (String line : lines) {
                        content.showText(line);
                        content.newLine();
                    }
                    content.endText();
                }
            }
            document.save(bytes);
            return new MockMultipartFile("resume", "resume.pdf", "application/pdf", bytes.toByteArray());
        }
    }

    private ResultActions evaluate(String request) throws Exception {
        return mvc.perform(post("/api/evaluate").contentType(MediaType.APPLICATION_JSON).content(request));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class StubConfiguration {

        @Bean
        StubChatModel model() {
            return new StubChatModel();
        }

        @Bean
        ChatClient.Builder chatClientBuilder(StubChatModel model) {
            return ChatClient.builder(model);
        }
    }

    static class StubChatModel implements ChatModel {

        private Prompt lastPrompt;
        private String response;

        @Override
        public @NonNull ChatResponse call(@NonNull Prompt prompt) {
            lastPrompt = prompt;
            return new ChatResponse(List.of(new Generation(new AssistantMessage(response))));
        }
    }
}

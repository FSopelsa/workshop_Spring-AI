package se.lexicon.resumeevaluator;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EvaluationController.class)
@Import({EvaluationService.class, EvaluationControllerTest.StubConfiguration.class})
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

package se.lexicon.resumeevaluator;

import jakarta.validation.Validator;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EvaluationService {

    private final ChatClient chatClient;
    private final Resource userPrompt;
    private final Validator validator;

    public EvaluationService(
            ChatClient.Builder chatClientBuilder,
            Validator validator,
            @Value("classpath:prompts/recruiter.st") Resource systemPrompt,
            @Value("classpath:prompts/evaluate.st") Resource userPrompt
    ) {
        this.chatClient = chatClientBuilder.defaultSystem(systemPrompt).build();
        this.userPrompt = userPrompt;
        this.validator = validator;
    }

    public Evaluation evaluate(String resume, String jobDescription) {
        ChatClient.ChatClientRequestSpec prompt = chatClient.prompt()
                .user(user -> user.text(userPrompt)
                        .param("resumeText", resume)
                        .param("jobDescriptionText", jobDescription));

        Evaluation evaluation;
        try {
            evaluation = prompt.call().entity(Evaluation.class);
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "OpenAI could not return a usable evaluation.", exception);
        }

        if (evaluation == null || !validator.validate(evaluation).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "OpenAI returned an incomplete or invalid evaluation.");
        }

        return evaluation;
    }
}

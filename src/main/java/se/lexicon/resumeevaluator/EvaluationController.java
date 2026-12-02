package se.lexicon.resumeevaluator;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EvaluationController {

    private final EvaluationService service;

    public EvaluationController(EvaluationService service) {
        this.service = service;
    }

    @PostMapping("/api/evaluate")
    public Evaluation evaluate(@Valid @RequestBody EvaluationRequest request) {
        return service.evaluate(request.resume(), request.jobDescription());
    }
}

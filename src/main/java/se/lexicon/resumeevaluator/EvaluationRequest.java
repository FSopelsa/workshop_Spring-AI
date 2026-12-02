package se.lexicon.resumeevaluator;

import jakarta.validation.constraints.NotBlank;

public record EvaluationRequest(@NotBlank String resume, @NotBlank String jobDescription) {
}

package se.lexicon.resumeevaluator;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record Evaluation(
        @NotNull @Min(0) @Max(100) Integer matchScore,
        @NotBlank String summary,
        @NotNull List<@NotBlank String> strengths,
        @NotNull List<@NotBlank String> missingSkills,
        @NotNull List<@NotBlank String> recommendations
) {
}

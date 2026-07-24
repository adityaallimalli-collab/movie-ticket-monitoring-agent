package com.adity.movietickets.dto;

import jakarta.validation.constraints.NotBlank;

public record AiPromptRequest(
        @NotBlank(message = "Prompt cannot be blank") String prompt
) {
}

package com.brainspark.nursepulse.platform.iam.interfaces.rest.resources;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Resource received to start a password reset.
 */
@Schema(
    name = "ForgotPasswordRequest",
    description = "Password reset request identified by the account's registered email",
    example = "{\"email\": \"nurse.maria@example.com\"}"
)
public record ForgotPasswordResource(
    @NotBlank(message = "{validation.not-blank}")
    @Email(message = "{validation.email}")
    @Schema(description = "Registered account email", example = "nurse.maria@example.com")
    String email
) {
}

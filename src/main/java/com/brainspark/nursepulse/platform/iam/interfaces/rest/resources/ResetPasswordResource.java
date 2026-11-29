package com.brainspark.nursepulse.platform.iam.interfaces.rest.resources;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Resource received to complete a password reset using the token sent by email.
 */
@Schema(
    name = "ResetPasswordRequest",
    description = "Password reset completion request",
    example = "{\"token\": \"a1b2c3...\", \"newPassword\": \"NewSecurePass123!\"}"
)
public record ResetPasswordResource(
    @NotBlank(message = "{validation.not-blank}")
    @Schema(description = "Reset token received by email", example = "a1b2c3d4-...")
    String token,

    @NotBlank(message = "{validation.not-blank}")
    @Size(min = 12, max = 20, message = "{validation.size}")
    @Pattern(
        regexp = "^(?=.*[A-Z])(?=.*[^A-Za-z0-9\\s]).+$",
        message = "{validation.password.complexity}"
    )
    @Schema(
        description = "New password (12 to 20 characters, including at least one uppercase letter and one special character)",
        example = "NewSecurePass123!",
        minLength = 12,
        maxLength = 20
    )
    String newPassword
) {
}

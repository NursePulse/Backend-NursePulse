package com.brainspark.nursepulse.platform.iam.domain.model.commands;

/**
 * Command to complete a password reset using the token sent by email.
 *
 * @param token the reset token issued by a prior {@link ForgotPasswordCommand}
 * @param newPassword the new plaintext password to set
 */
public record ResetPasswordCommand(String token, String newPassword) {
}

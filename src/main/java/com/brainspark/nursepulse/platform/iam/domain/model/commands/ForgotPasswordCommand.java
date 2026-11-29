package com.brainspark.nursepulse.platform.iam.domain.model.commands;

/**
 * Command to start a password reset for the account associated with the given email.
 *
 * @param email the account's registered email
 */
public record ForgotPasswordCommand(String email) {
}

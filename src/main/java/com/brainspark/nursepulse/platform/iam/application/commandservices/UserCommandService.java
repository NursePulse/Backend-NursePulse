package com.brainspark.nursepulse.platform.iam.application.commandservices;

import com.brainspark.nursepulse.platform.iam.domain.model.aggregates.User;
import com.brainspark.nursepulse.platform.iam.domain.model.commands.ForgotPasswordCommand;
import com.brainspark.nursepulse.platform.iam.domain.model.commands.ResetPasswordCommand;
import com.brainspark.nursepulse.platform.iam.domain.model.commands.SignInCommand;
import com.brainspark.nursepulse.platform.iam.domain.model.commands.SignUpCommand;
import com.brainspark.nursepulse.platform.iam.domain.model.commands.UpdateUserRolesCommand;
import com.brainspark.nursepulse.platform.iam.domain.model.commands.VerifyEmailCommand;
import com.brainspark.nursepulse.platform.shared.application.result.ApplicationError;
import com.brainspark.nursepulse.platform.shared.application.result.Result;
import org.apache.commons.lang3.tuple.ImmutablePair;

/**
 * Application service contract for IAM user commands.
 */
public interface UserCommandService {
    /**
     * Handles user sign-in.
     *
     * @param command sign-in command
     * @return authenticated user and token pair, or an application error
     */
    Result<ImmutablePair<User, String>, ApplicationError> handle(SignInCommand command);

    /**
     * Handles user sign-up.
     *
     * @param command sign-up command
     * @return created user aggregate, or an application error
     */
    Result<User, ApplicationError> handle(SignUpCommand command);

    /**
     * Handles the replacement of the roles assigned to a user.
     *
     * @param command update user roles command
     * @return updated user aggregate, or an application error
     */
    Result<User, ApplicationError> handle(UpdateUserRolesCommand command);

    /**
     * Handles email verification using the token sent at sign-up.
     *
     * @param command verify email command
     * @return the verified user aggregate, or an application error
     */
    Result<User, ApplicationError> handle(VerifyEmailCommand command);

    /**
     * Handles a password reset request. Always succeeds from the caller's perspective
     * regardless of whether the email is registered, to avoid user enumeration.
     *
     * @param command forgot password command
     * @return success, or an application error for infrastructure-level failures
     */
    Result<Void, ApplicationError> handle(ForgotPasswordCommand command);

    /**
     * Handles the completion of a password reset using the token sent by email.
     *
     * @param command reset password command
     * @return the updated user aggregate, or an application error
     */
    Result<User, ApplicationError> handle(ResetPasswordCommand command);

}

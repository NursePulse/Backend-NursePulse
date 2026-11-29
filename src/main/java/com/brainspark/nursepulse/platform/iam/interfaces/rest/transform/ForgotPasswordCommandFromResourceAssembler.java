package com.brainspark.nursepulse.platform.iam.interfaces.rest.transform;

import com.brainspark.nursepulse.platform.iam.domain.model.commands.ForgotPasswordCommand;
import com.brainspark.nursepulse.platform.iam.interfaces.rest.resources.ForgotPasswordResource;

/**
 * Assembler that translates {@link ForgotPasswordResource} into {@link ForgotPasswordCommand}.
 */
public class ForgotPasswordCommandFromResourceAssembler {
    public static ForgotPasswordCommand toCommandFromResource(ForgotPasswordResource resource) {
        return new ForgotPasswordCommand(resource.email());
    }
}

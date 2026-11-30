package com.brainspark.nursepulse.platform.iam.interfaces.rest.transform;

import com.brainspark.nursepulse.platform.iam.domain.model.commands.ResetPasswordCommand;
import com.brainspark.nursepulse.platform.iam.interfaces.rest.resources.ResetPasswordResource;

/**
 * Assembler that translates {@link ResetPasswordResource} into {@link ResetPasswordCommand}.
 */
public class ResetPasswordCommandFromResourceAssembler {
    public static ResetPasswordCommand toCommandFromResource(ResetPasswordResource resource) {
        return new ResetPasswordCommand(resource.token(), resource.newPassword());
    }
}

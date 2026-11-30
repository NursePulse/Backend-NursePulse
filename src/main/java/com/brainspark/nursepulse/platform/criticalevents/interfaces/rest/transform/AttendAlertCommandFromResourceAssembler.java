package com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.transform;

import com.brainspark.nursepulse.platform.criticalevents.domain.model.commands.AttendAlertCommand;

public final class AttendAlertCommandFromResourceAssembler {

    private AttendAlertCommandFromResourceAssembler() {
    }

    /**
     * Builds the command from the path id and the authenticated actor. There is no request
     * body: the identity of whoever attends the alert comes only from the security context.
     */
    public static AttendAlertCommand toCommandFromResource(Long alertId, String authenticatedActor) {
        return new AttendAlertCommand(
                alertId,
                authenticatedActor
        );
    }
}

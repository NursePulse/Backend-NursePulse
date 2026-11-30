package com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.transform;

import com.brainspark.nursepulse.platform.criticalevents.domain.model.commands.CloseAlertCommand;
import com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.resources.CloseAlertResource;

public final class CloseAlertCommandFromResourceAssembler {

    private CloseAlertCommandFromResourceAssembler() {
    }

    /**
     * Builds the command from the payload (resolution notes only) and the authenticated actor,
     * which is the single source of truth for {@code closedBy}.
     */
    public static CloseAlertCommand toCommandFromResource(
            Long alertId,
            CloseAlertResource resource,
            String authenticatedActor
    ) {
        return new CloseAlertCommand(
                alertId,
                authenticatedActor,
                resource.resolutionNotes()
        );
    }
}

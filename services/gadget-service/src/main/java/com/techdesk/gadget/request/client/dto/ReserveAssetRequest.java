package com.techdesk.gadget.request.client.dto;

import java.util.UUID;

// Local projection of ReserveAssetRequest.
public record ReserveAssetRequest(
        UUID employeeId
) {}

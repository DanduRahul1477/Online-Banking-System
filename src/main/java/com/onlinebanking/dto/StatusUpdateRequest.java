package com.onlinebanking.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for updating account or customer status (ACTIVE / BLOCKED / CLOSED).
 */
public class StatusUpdateRequest {

    @NotBlank(message = "Status is required")
    private String status;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}

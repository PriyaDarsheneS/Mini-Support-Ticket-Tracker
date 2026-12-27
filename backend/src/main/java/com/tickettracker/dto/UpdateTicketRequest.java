package com.tickettracker.dto;

import com.tickettracker.entity.TicketStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateTicketRequest(
        @NotNull(message = "Status is required") TicketStatus status,
        @NotNull(message = "Current ticket version is required") Long version
) {}

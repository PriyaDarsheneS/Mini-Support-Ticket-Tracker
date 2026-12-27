package com.tickettracker.dto;

import com.tickettracker.entity.TicketPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTicketRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must be 150 characters or fewer")
        String title,
        @NotBlank(message = "Description is required")
        String description,
        @NotNull(message = "Priority is required")
        TicketPriority priority
) {}

package com.tickettracker.dto;

import com.tickettracker.entity.Ticket;
import com.tickettracker.entity.TicketPriority;
import com.tickettracker.entity.TicketStatus;
import java.time.Instant;

public record TicketResponse(Long id, String title, String description, TicketPriority priority,
                             TicketStatus status, long version, Instant createdAt, Instant updatedAt) {
    public static TicketResponse from(Ticket ticket) {
        return new TicketResponse(ticket.getId(), ticket.getTitle(), ticket.getDescription(),
                ticket.getPriority(), ticket.getStatus(), ticket.getVersion(),
                ticket.getCreatedAt(), ticket.getUpdatedAt());
    }
}

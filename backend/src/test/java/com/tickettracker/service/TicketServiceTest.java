package com.tickettracker.service;

import com.tickettracker.dto.CreateTicketRequest;
import com.tickettracker.dto.UpdateTicketRequest;
import com.tickettracker.entity.Ticket;
import com.tickettracker.entity.TicketPriority;
import com.tickettracker.entity.TicketStatus;
import com.tickettracker.exception.StaleTicketUpdateException;
import com.tickettracker.repository.TicketRepository;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TicketServiceTest {
    private final TicketRepository repository = mock(TicketRepository.class);
    private final TicketService service = new TicketService(repository);

    @Test
    void creationDefaultsStatusToOpen() {
        when(repository.save(any(Ticket.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var response = service.create(new CreateTicketRequest("Printer", "Paper jam", TicketPriority.HIGH));
        assertEquals(TicketStatus.OPEN, response.status());
        assertEquals(0, response.version());
    }

    @Test
    void rejectsStaleVersionWithoutSaving() {
        Ticket ticket = new Ticket("Printer", "Paper jam", TicketPriority.HIGH);
        when(repository.findById(7L)).thenReturn(Optional.of(ticket));
        assertThrows(StaleTicketUpdateException.class,
                () -> service.updateStatus(7L, new UpdateTicketRequest(TicketStatus.RESOLVED, 1L)));
        verify(repository, never()).saveAndFlush(any(Ticket.class));
    }

    @Test
    void updatesWhenSubmittedVersionIsCurrent() {
        Ticket ticket = new Ticket("Printer", "Paper jam", TicketPriority.HIGH);
        when(repository.findById(7L)).thenReturn(Optional.of(ticket));
        when(repository.saveAndFlush(ticket)).thenReturn(ticket);
        var response = service.updateStatus(7L, new UpdateTicketRequest(TicketStatus.IN_PROGRESS, 0L));
        assertEquals(TicketStatus.IN_PROGRESS, response.status());
        verify(repository).saveAndFlush(ticket);
    }
}

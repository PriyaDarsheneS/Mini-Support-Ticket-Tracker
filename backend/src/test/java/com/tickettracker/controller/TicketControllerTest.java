package com.tickettracker.controller;

import com.tickettracker.dto.TicketResponse;
import com.tickettracker.entity.TicketPriority;
import com.tickettracker.entity.TicketStatus;
import com.tickettracker.exception.GlobalExceptionHandler;
import com.tickettracker.exception.StaleTicketUpdateException;
import com.tickettracker.exception.TicketNotFoundException;
import com.tickettracker.service.TicketService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.time.Instant;
import java.util.List;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TicketControllerTest {
    private final TicketService service = mock(TicketService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TicketController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    @Test
    void createsTicketWithCreatedStatus() throws Exception {
        when(service.create(any())).thenReturn(response(1L, TicketStatus.OPEN));
        mvc.perform(post("/api/tickets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Printer\",\"description\":\"Paper jam\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void rejectsBlankTitle() throws Exception {
        mvc.perform(post("/api/tickets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"description\":\"Paper jam\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.path").value("/api/tickets"));
        verify(service, never()).create(any());
    }

    @Test
    void rejectsBlankDescription() throws Exception {
        mvc.perform(post("/api/tickets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Printer\",\"description\":\" \",\"priority\":\"HIGH\"}"))
                .andExpect(status().isBadRequest());
        verify(service, never()).create(any());
    }

    @Test
    void rejectsInvalidPriority() throws Exception {
        mvc.perform(post("/api/tickets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Printer\",\"description\":\"Paper jam\",\"priority\":\"URGENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verify(service, never()).create(any());
    }

    @Test
    void returnsNotFoundForMissingTicket() throws Exception {
        when(service.findById(999L)).thenThrow(new TicketNotFoundException(999L));
        mvc.perform(get("/api/tickets/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void filtersByStatus() throws Exception {
        when(service.findAll(TicketStatus.RESOLVED)).thenReturn(List.of(response(2L, TicketStatus.RESOLVED)));
        mvc.perform(get("/api/tickets").param("status", "RESOLVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("RESOLVED"));
    }

    @Test
    void updatesTicketStatus() throws Exception {
        when(service.updateStatus(eq(1L), any())).thenReturn(response(1L, TicketStatus.IN_PROGRESS, 1));
        mvc.perform(patch("/api/tickets/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void rejectsInvalidStatus() throws Exception {
        mvc.perform(patch("/api/tickets/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"WAITING\",\"version\":0}"))
                .andExpect(status().isBadRequest());
        verify(service, never()).updateStatus(anyLong(), any());
    }

    @Test
    void staleUpdateReturnsConflict() throws Exception {
        when(service.updateStatus(eq(1L), any())).thenThrow(new StaleTicketUpdateException(1L));
        mvc.perform(patch("/api/tickets/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Ticket 1 was modified by another request. Refresh it and retry your update."));
    }

    @Test
    void missingUpdateVersionIsRejected() throws Exception {
        mvc.perform(patch("/api/tickets/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isBadRequest());
        verify(service, never()).updateStatus(anyLong(), any());
    }

    private TicketResponse response(Long id, TicketStatus status) {
        return response(id, status, 0);
    }

    private TicketResponse response(Long id, TicketStatus status, long version) {
        Instant now = Instant.now();
        return new TicketResponse(id, "Printer", "Paper jam", TicketPriority.HIGH, status, version, now, now);
    }
}

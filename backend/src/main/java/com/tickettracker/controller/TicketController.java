package com.tickettracker.controller;

import com.tickettracker.dto.CreateTicketRequest;
import com.tickettracker.dto.DashboardStatisticsResponse;
import com.tickettracker.dto.TicketResponse;
import com.tickettracker.dto.UpdateTicketRequest;
import com.tickettracker.entity.TicketStatus;
import com.tickettracker.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {
    private final TicketService service;

    public TicketController(TicketService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse create(@Valid @RequestBody CreateTicketRequest request) {
        return service.create(request);
    }

    @GetMapping
    public List<TicketResponse> findAll(@RequestParam(required = false) TicketStatus status) {
        return service.findAll(status);
    }

    @GetMapping("/stats")
    public DashboardStatisticsResponse getDashboardStatistics() {
        return service.getDashboardStatistics();
    }

    @GetMapping("/{id}")
    public TicketResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PatchMapping("/{id}")
    public TicketResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateTicketRequest request) {
        return service.updateStatus(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}

package com.tickettracker.service;

import com.tickettracker.dto.CreateTicketRequest;
import com.tickettracker.dto.DashboardStatisticsResponse;
import com.tickettracker.dto.TicketResponse;
import com.tickettracker.dto.UpdateTicketRequest;
import com.tickettracker.entity.TicketPriority;
import com.tickettracker.entity.Ticket;
import com.tickettracker.entity.TicketStatus;
import com.tickettracker.exception.TicketNotFoundException;
import com.tickettracker.exception.StaleTicketUpdateException;
import com.tickettracker.repository.TicketRepository;
import com.tickettracker.repository.TicketStatusPriorityCount;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class TicketService {
    private final TicketRepository repository;

    public TicketService(TicketRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public TicketResponse create(CreateTicketRequest request) {
        return TicketResponse.from(repository.save(
                new Ticket(request.title().trim(), request.description().trim(), request.priority())));
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> findAll(TicketStatus status) {
        List<Ticket> tickets = status == null
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByStatusOrderByCreatedAtDesc(status);
        return tickets.stream().map(TicketResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DashboardStatisticsResponse getDashboardStatistics() {
        long total = 0;
        long open = 0;
        long inProgress = 0;
        long resolved = 0;
        long highPriority = 0;
        for (TicketStatusPriorityCount count : repository.getDashboardCounts()) {
            long value = count.getTicketCount();
            total += value;
            if (count.getStatus() == TicketStatus.OPEN) open += value;
            if (count.getStatus() == TicketStatus.IN_PROGRESS) inProgress += value;
            if (count.getStatus() == TicketStatus.RESOLVED) resolved += value;
            if (count.getPriority() == TicketPriority.HIGH) highPriority += value;
        }
        return new DashboardStatisticsResponse(total, open, inProgress, resolved, highPriority);
    }

    @Transactional(readOnly = true)
    public TicketResponse findById(Long id) {
        return TicketResponse.from(findTicket(id));
    }

    @Transactional
    public TicketResponse updateStatus(Long id, UpdateTicketRequest request) {
        Ticket ticket = findTicket(id);
        if (ticket.getVersion() != request.version()) {
            throw new StaleTicketUpdateException(id);
        }
        ticket.setStatus(request.status());
        return TicketResponse.from(repository.saveAndFlush(ticket));
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(findTicket(id));
    }

    private Ticket findTicket(Long id) {
        return repository.findById(id).orElseThrow(() -> new TicketNotFoundException(id));
    }
}

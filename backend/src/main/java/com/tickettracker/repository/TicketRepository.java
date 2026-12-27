package com.tickettracker.repository;

import com.tickettracker.entity.Ticket;
import com.tickettracker.entity.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    List<Ticket> findAllByOrderByCreatedAtDesc();
    List<Ticket> findByStatusOrderByCreatedAtDesc(TicketStatus status);

    @Query("""
            select t.status as status, t.priority as priority, count(t) as ticketCount
            from Ticket t
            group by t.status, t.priority
            """)
    List<TicketStatusPriorityCount> getDashboardCounts();
}

package com.tickettracker.repository;

import com.tickettracker.entity.TicketPriority;
import com.tickettracker.entity.TicketStatus;

public interface TicketStatusPriorityCount {
    TicketStatus getStatus();
    TicketPriority getPriority();
    Long getTicketCount();
}

package com.tickettracker.exception;

public class StaleTicketUpdateException extends RuntimeException {
    public StaleTicketUpdateException(Long id) {
        super("Ticket " + id + " was modified by another request. Refresh it and retry your update.");
    }
}

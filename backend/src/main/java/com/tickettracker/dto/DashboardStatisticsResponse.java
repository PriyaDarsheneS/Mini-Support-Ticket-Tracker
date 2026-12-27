package com.tickettracker.dto;

public record DashboardStatisticsResponse(
        long total,
        long open,
        long inProgress,
        long resolved,
        long highPriority
) {}

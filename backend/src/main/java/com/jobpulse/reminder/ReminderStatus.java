package com.jobpulse.reminder;

/**
 * PENDING -> PROCESSING -> SENT, or back to PENDING for a bounded retry
 * after delivery failure, then FAILED when attempts are exhausted.
 * PROCESSING is the scheduler's leased atomic claim state.
 */
public enum ReminderStatus {
    PENDING,
    PROCESSING,
    SENT,
    FAILED
}

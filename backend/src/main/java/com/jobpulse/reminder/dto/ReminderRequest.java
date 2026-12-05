package com.jobpulse.reminder.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record ReminderRequest(
        @NotNull @Future Instant remindAt,
        @Size(max = 500) String message
) {
}

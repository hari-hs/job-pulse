package com.jobpulse.application.dto;

import com.jobpulse.application.ApplicationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record JobApplicationRequest(
        @NotBlank @Size(max = 255) String companyName,
        @NotBlank @Size(max = 255) String jobTitle,
        @Size(max = 2048) String jobUrl,
        @NotNull ApplicationStatus status,
        LocalDate appliedDate,
        @Size(max = 255) String location,
        @Size(max = 255) String source,
        String notes
) {
}

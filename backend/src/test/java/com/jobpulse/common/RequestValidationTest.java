package com.jobpulse.common;

import com.jobpulse.application.ApplicationStatus;
import com.jobpulse.application.dto.JobApplicationRequest;
import com.jobpulse.reminder.dto.ReminderRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class RequestValidationTest {
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void applicationTextLimitsMatchDatabaseColumns() {
        JobApplicationRequest request = new JobApplicationRequest(
                "c".repeat(256), "t".repeat(256), null, ApplicationStatus.APPLIED,
                null, null, null, null);

        var violations = validator.validate(request);

        assertEquals(2, violations.size());
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("companyName")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("jobTitle")));
    }

    @Test
    void reminderMessageIsLimitedToDatabaseColumnAndScheduleMustBeFuture() {
        ReminderRequest tooLong = new ReminderRequest(Instant.now().plusSeconds(60), "m".repeat(501));
        ReminderRequest inPast = new ReminderRequest(Instant.now().minusSeconds(1), null);

        assertTrue(validator.validate(tooLong).stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("message")));
        assertTrue(validator.validate(inPast).stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("remindAt")));
    }
}

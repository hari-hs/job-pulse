package com.jobpulse.reminder;

import com.jobpulse.application.ApplicationStatus;
import com.jobpulse.application.JobApplication;
import com.jobpulse.application.JobApplicationRepository;
import com.jobpulse.user.User;
import com.jobpulse.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ReminderRecoveryIntegrationTest {
    @Autowired ReminderService reminderService;
    @Autowired ReminderRepository reminderRepository;
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired UserRepository userRepository;
    @Autowired EntityManager entityManager;

    @Test
    void staleProcessingReminderIsListedAndCanBeClaimedAgainOnlyOnce() {
        Reminder reminder = saveReminder(ReminderStatus.PROCESSING, 1, Instant.now().minusSeconds(1800));

        assertTrue(reminderService.findDueForSending().stream().anyMatch(item -> item.getId().equals(reminder.getId())));
        assertTrue(reminderService.claim(reminder.getId()));
        assertFalse(reminderService.claim(reminder.getId()));
    }

    @Test
    void staleProcessingReminderWithExhaustedAttemptsBecomesFailed() {
        Reminder reminder = saveReminder(ReminderStatus.PROCESSING, 3, Instant.now().minusSeconds(1800));

        var due = reminderService.findDueForSending();
        entityManager.refresh(reminder);

        assertFalse(due.stream().anyMatch(item -> item.getId().equals(reminder.getId())));
        assertEquals(ReminderStatus.FAILED, reminder.getStatus());
        assertNull(reminder.getProcessingStartedAt());
    }

    @Test
    void failedDeliveryReturnsReminderForRetryAndStopsAtAttemptLimit() {
        Reminder retryable = saveReminder(ReminderStatus.PROCESSING, 1, Instant.now());
        reminderService.markFailed(retryable.getId());
        entityManager.refresh(retryable);
        assertEquals(ReminderStatus.PENDING, retryable.getStatus());

        Reminder exhausted = saveReminder(ReminderStatus.PROCESSING, 3, Instant.now());
        reminderService.markFailed(exhausted.getId());
        entityManager.refresh(exhausted);
        assertEquals(ReminderStatus.FAILED, exhausted.getStatus());
        assertNull(exhausted.getProcessingStartedAt());
    }

    private Reminder saveReminder(ReminderStatus status, int attempts, Instant processingStartedAt) {
        User user = new User();
        user.setEmail("reminder-recovery-" + UUID.randomUUID() + "@example.com");
        user.setPasswordHash("test-hash");
        userRepository.saveAndFlush(user);

        JobApplication application = new JobApplication();
        application.setUser(user);
        application.setCompanyName("Reminder Recovery Co");
        application.setJobTitle("Engineer");
        application.setStatus(ApplicationStatus.APPLIED);
        applicationRepository.saveAndFlush(application);

        Reminder reminder = new Reminder();
        reminder.setApplication(application);
        reminder.setRemindAt(Instant.now().minusSeconds(3600));
        reminder.setStatus(status);
        reminder.setAttemptCount(attempts);
        reminder.setProcessingStartedAt(processingStartedAt);
        return reminderRepository.saveAndFlush(reminder);
    }
}

package com.jobpulse.reminder;

import com.jobpulse.application.JobApplication;
import com.jobpulse.application.JobApplicationNotFoundException;
import com.jobpulse.application.JobApplicationRepository;
import com.jobpulse.reminder.dto.ReminderRequest;
import com.jobpulse.reminder.dto.ReminderResponse;
import com.jobpulse.user.User;
import com.jobpulse.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final long processingTimeoutMs;
    private final int maxAttempts;

    public ReminderService(
            ReminderRepository reminderRepository,
            JobApplicationRepository jobApplicationRepository,
            UserRepository userRepository,
            @Value("${reminder.scheduler.processing-timeout-ms:900000}") long processingTimeoutMs,
            @Value("${reminder.scheduler.max-attempts:3}") int maxAttempts
    ) {
        this.reminderRepository = reminderRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.userRepository = userRepository;
        this.processingTimeoutMs = processingTimeoutMs;
        this.maxAttempts = maxAttempts;
    }

    public List<ReminderResponse> listForApplication(String email, Long applicationId) {
        JobApplication application = findOwnedApplication(email, applicationId);
        return reminderRepository.findByApplicationIdOrderByRemindAtAsc(application.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public ReminderResponse create(String email, Long applicationId, ReminderRequest request) {
        JobApplication application = findOwnedApplication(email, applicationId);
        Reminder reminder = new Reminder();
        reminder.setApplication(application);
        reminder.setRemindAt(request.remindAt());
        reminder.setMessage(request.message());
        reminder.setStatus(ReminderStatus.PENDING);
        Reminder saved = reminderRepository.save(reminder);
        return toResponse(saved);
    }

    public void delete(String email, Long reminderId) {
        User user = getUser(email);
        Reminder reminder = reminderRepository.findByIdAndApplication_User_Id(reminderId, user.getId())
                .orElseThrow(() -> new ReminderNotFoundException(reminderId));
        reminderRepository.delete(reminder);
    }

    /** Reminders due now, with their application/user already loaded -- for the scheduler only, not exposed via HTTP. */
    @Transactional
    public List<Reminder> findDueForSending() {
        Instant now = Instant.now();
        Instant staleBefore = now.minusMillis(processingTimeoutMs);
        reminderRepository.failExhaustedStale(staleBefore, maxAttempts);
        return reminderRepository.findDueForSending(now, staleBefore, maxAttempts);
    }

    /** Attempts to claim due or lease-expired work. False means it is no longer claimable. */
    @Transactional
    public boolean claim(Long reminderId) {
        Instant now = Instant.now();
        return reminderRepository.claim(reminderId, now, now.minusMillis(processingTimeoutMs), maxAttempts) == 1;
    }

    @Transactional
    public void markSent(Long reminderId) {
        reminderRepository.markSent(reminderId, Instant.now());
    }

    /** Returns failed work to PENDING until maxAttempts is reached, then records terminal FAILED status. */
    @Transactional
    public void markFailed(Long reminderId) {
        reminderRepository.markFailed(reminderId, maxAttempts);
    }

    private JobApplication findOwnedApplication(String email, Long applicationId) {
        User user = getUser(email);
        return jobApplicationRepository.findByIdAndUserId(applicationId, user.getId())
                .orElseThrow(() -> new JobApplicationNotFoundException(applicationId));
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found: " + email));
    }

    private ReminderResponse toResponse(Reminder reminder) {
        return new ReminderResponse(
                reminder.getId(),
                reminder.getApplication().getId(),
                reminder.getRemindAt(),
                reminder.getMessage(),
                reminder.getStatus(),
                reminder.getSentAt()
        );
    }
}

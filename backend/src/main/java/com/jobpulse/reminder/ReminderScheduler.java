package com.jobpulse.reminder;

import com.jobpulse.application.JobApplication;
import com.jobpulse.email.EmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Polls for due reminders and delivers email notifications. Atomic claims
 * prevent overlapping runs from processing an active reminder concurrently.
 * A claim has a lease so work interrupted by a crash can be retried. Delivery
 * can still duplicate if the mail server accepts a message but the process
 * fails before recording SENT; SMTP and PostgreSQL cannot share a transaction.
 * Failed sends return to PENDING until the configured attempt limit.
 */
@Component
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final ReminderService reminderService;
    private final EmailSender emailSender;

    public ReminderScheduler(ReminderService reminderService, EmailSender emailSender) {
        this.reminderService = reminderService;
        this.emailSender = emailSender;
    }

    @Scheduled(fixedDelayString = "${reminder.scheduler.fixed-delay-ms}")
    public void sendDueReminders() {
        List<Reminder> due = reminderService.findDueForSending();
        for (Reminder reminder : due) {
            processReminder(reminder);
        }
    }

    private void processReminder(Reminder reminder) {
        if (!reminderService.claim(reminder.getId())) {
            log.debug("Reminder {} already claimed by another run, skipping", reminder.getId());
            return;
        }

        try {
            JobApplication application = reminder.getApplication();
            String recipient = application.getUser().getEmail();
            String subject = "Reminder: %s at %s".formatted(application.getJobTitle(), application.getCompanyName());

            StringBuilder body = new StringBuilder("This is a reminder to follow up on your ")
                    .append(application.getJobTitle())
                    .append(" application at ")
                    .append(application.getCompanyName())
                    .append(".");
            if (reminder.getMessage() != null && !reminder.getMessage().isBlank()) {
                body.append("\n\nNote: ").append(reminder.getMessage());
            }

            emailSender.send(recipient, subject, body.toString());
            reminderService.markSent(reminder.getId());
        } catch (Exception e) {
            log.warn("Failed to send reminder {}: {}", reminder.getId(), e.getMessage());
            reminderService.markFailed(reminder.getId());
        }
    }
}

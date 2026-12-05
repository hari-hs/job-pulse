package com.jobpulse.reminder;

import com.jobpulse.application.JobApplication;
import com.jobpulse.email.EmailSender;
import com.jobpulse.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReminderSchedulerTest {
    @Mock ReminderService reminderService;
    @Mock EmailSender emailSender;
    @InjectMocks ReminderScheduler scheduler;

    @Test
    void successfulDeliveryMarksReminderSent() {
        Reminder reminder = dueReminder();
        when(reminderService.findDueForSending()).thenReturn(List.of(reminder));
        when(reminderService.claim(21L)).thenReturn(true);

        scheduler.sendDueReminders();

        verify(emailSender).send(eq("user@example.com"), contains("Engineer"), contains("Follow up"));
        verify(reminderService).markSent(21L);
        verify(reminderService, never()).markFailed(21L);
    }

    @Test
    void failedDeliveryRequestsBoundedRetryTransition() {
        Reminder reminder = dueReminder();
        when(reminderService.findDueForSending()).thenReturn(List.of(reminder));
        when(reminderService.claim(21L)).thenReturn(true);
        doThrow(new IllegalStateException("mail unavailable"))
                .when(emailSender).send(anyString(), anyString(), anyString());

        scheduler.sendDueReminders();

        verify(reminderService).markFailed(21L);
        verify(reminderService, never()).markSent(21L);
    }

    @Test
    void alreadyClaimedReminderIsNotSentAgain() {
        Reminder reminder = dueReminder();
        when(reminderService.findDueForSending()).thenReturn(List.of(reminder));
        when(reminderService.claim(21L)).thenReturn(false);

        scheduler.sendDueReminders();

        verifyNoInteractions(emailSender);
        verify(reminderService, never()).markSent(anyLong());
        verify(reminderService, never()).markFailed(anyLong());
    }

    private Reminder dueReminder() {
        User user = new User();
        user.setEmail("user@example.com");
        JobApplication application = new JobApplication();
        application.setUser(user);
        application.setCompanyName("Acme");
        application.setJobTitle("Engineer");
        Reminder reminder = new Reminder();
        org.springframework.test.util.ReflectionTestUtils.setField(reminder, "id", 21L);
        reminder.setApplication(application);
        reminder.setRemindAt(Instant.now().minusSeconds(1));
        reminder.setMessage("Follow up");
        reminder.setStatus(ReminderStatus.PENDING);
        return reminder;
    }
}

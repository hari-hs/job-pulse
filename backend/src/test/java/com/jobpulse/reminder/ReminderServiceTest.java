package com.jobpulse.reminder;

import com.jobpulse.application.JobApplication;
import com.jobpulse.application.JobApplicationRepository;
import com.jobpulse.reminder.dto.ReminderRequest;
import com.jobpulse.user.User;
import com.jobpulse.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReminderServiceTest {
    @Mock ReminderRepository reminderRepository;
    @Mock JobApplicationRepository applicationRepository;
    @Mock UserRepository userRepository;
    ReminderService service;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        service = new ReminderService(reminderRepository, applicationRepository, userRepository, 900_000, 3);
    }

    @Test
    void createStoresPendingReminderOnOwnedApplication() {
        User user = user();
        JobApplication application = new JobApplication();
        ReflectionTestUtils.setField(application, "id", 4L);
        application.setUser(user);
        application.setStatus(com.jobpulse.application.ApplicationStatus.APPLIED);
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findByIdAndUserId(4L, user.getId())).thenReturn(Optional.of(application));
        when(reminderRepository.save(any(Reminder.class))).thenAnswer(invocation -> {
            Reminder reminder = invocation.getArgument(0);
            reminder.setStatus(ReminderStatus.PENDING);
            return reminder;
        });
        Instant remindAt = Instant.now().plusSeconds(3600);

        var response = service.create("owner@example.com", 4L, new ReminderRequest(remindAt, "Follow up"));

        assertEquals(4L, response.applicationId());
        assertEquals(remindAt, response.remindAt());
        assertEquals("Follow up", response.message());
        assertEquals(ReminderStatus.PENDING, response.status());
    }

    @Test
    void listForApplicationReturnsApplicationReminders() {
        User user = user();
        JobApplication application = new JobApplication();
        ReflectionTestUtils.setField(application, "id", 4L);
        application.setUser(user);
        application.setStatus(com.jobpulse.application.ApplicationStatus.APPLIED);
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findByIdAndUserId(4L, user.getId())).thenReturn(Optional.of(application));
        Reminder reminder = new Reminder();
        reminder.setApplication(application);
        reminder.setRemindAt(Instant.now().plusSeconds(3600));
        reminder.setStatus(ReminderStatus.PENDING);
        when(reminderRepository.findByApplicationIdOrderByRemindAtAsc(4L)).thenReturn(List.of(reminder));

        var reminders = service.listForApplication("owner@example.com", 4L);

        assertEquals(1, reminders.size());
        assertEquals(ReminderStatus.PENDING, reminders.get(0).status());
    }

    @Test
    void deleteRequiresReminderOwnership() {
        User user = user();
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(reminderRepository.findByIdAndApplication_User_Id(8L, user.getId())).thenReturn(Optional.empty());

        assertThrows(ReminderNotFoundException.class, () -> service.delete("owner@example.com", 8L));
        verify(reminderRepository, never()).delete(any(Reminder.class));
    }

    @Test
    void deleteRemovesOwnedReminder() {
        User user = user();
        Reminder reminder = new Reminder();
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(reminderRepository.findByIdAndApplication_User_Id(8L, user.getId())).thenReturn(Optional.of(reminder));

        service.delete("owner@example.com", 8L);

        verify(reminderRepository).delete(reminder);
    }

    @Test
    void createRejectsApplicationOwnedByAnotherUser() {
        User user = user();
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findByIdAndUserId(4L, user.getId())).thenReturn(Optional.empty());

        assertThrows(com.jobpulse.application.JobApplicationNotFoundException.class,
                () -> service.create("owner@example.com", 4L,
                        new ReminderRequest(Instant.now().plusSeconds(3600), null)));
        verify(reminderRepository, never()).save(any());
    }

    @Test
    void failedSendUsesConfiguredAttemptLimit() {
        service.markFailed(8L);

        verify(reminderRepository).markFailed(8L, 3);
    }

    private User user() {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", 7L);
        user.setEmail("owner@example.com");
        return user;
    }
}

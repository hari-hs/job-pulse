package com.jobpulse.application;

import com.jobpulse.application.dto.JobApplicationRequest;
import com.jobpulse.application.dto.StatusChangeRequest;
import com.jobpulse.common.PageResponse;
import com.jobpulse.user.User;
import com.jobpulse.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {
    @Mock JobApplicationRepository applicationRepository;
    @Mock ApplicationStatusHistoryRepository historyRepository;
    @Mock UserRepository userRepository;
    @InjectMocks JobApplicationService service;

    private User ownedUser() {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", 7L);
        user.setEmail("owner@example.com");
        return user;
    }

    private JobApplicationRequest request(ApplicationStatus status, String company) {
        return new JobApplicationRequest(company, "Engineer", null, status, null, null, null, null);
    }

    @Test
    void createSavesApplicationAndInitialStatusHistory() {
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(ownedUser()));
        when(applicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create("owner@example.com", request(ApplicationStatus.APPLIED, "Acme"));

        assertEquals("Acme", response.companyName());
        assertEquals(ApplicationStatus.APPLIED, response.status());
        verify(historyRepository).save(argThat(entry -> entry.getStatus() == ApplicationStatus.APPLIED && entry.getNote() == null));
    }

    @Test
    void listReturnsOnlyRepositoryPageForCurrentUser() {
        User user = ownedUser();
        JobApplication application = new JobApplication();
        application.setUser(user);
        application.setCompanyName("Acme");
        application.setJobTitle("Engineer");
        application.setStatus(ApplicationStatus.APPLIED);
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(application)));

        PageResponse<?> result = service.search("owner@example.com", null, null, null, null, null, PageRequest.of(0, 20));

        assertEquals(1, result.totalElements());
        verify(applicationRepository).findAll(any(Specification.class), eq(PageRequest.of(0, 20)));
    }

    @Test
    void updateChangesApplicationFieldsWithoutChangingStatus() {
        User user = ownedUser();
        JobApplication application = new JobApplication();
        application.setUser(user);
        application.setCompanyName("Old");
        application.setJobTitle("Engineer");
        application.setStatus(ApplicationStatus.PHONE_SCREEN);
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findByIdAndUserId(12L, user.getId())).thenReturn(Optional.of(application));
        when(applicationRepository.save(application)).thenReturn(application);

        var response = service.update("owner@example.com", 12L, request(ApplicationStatus.APPLIED, "New"));

        assertEquals("New", response.companyName());
        assertEquals(ApplicationStatus.PHONE_SCREEN, response.status());
        verifyNoInteractions(historyRepository);
    }

    @Test
    void deleteRequiresOwnership() {
        User user = ownedUser();
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findByIdAndUserId(12L, user.getId())).thenReturn(Optional.empty());

        assertThrows(JobApplicationNotFoundException.class, () -> service.delete("owner@example.com", 12L));
        verify(applicationRepository, never()).delete(any(JobApplication.class));
    }

    @Test
    void userCannotReadOrUpdateAnotherUsersApplication() {
        User user = ownedUser();
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findByIdAndUserId(12L, user.getId())).thenReturn(Optional.empty());

        assertThrows(JobApplicationNotFoundException.class, () -> service.get("owner@example.com", 12L));
        assertThrows(JobApplicationNotFoundException.class,
                () -> service.update("owner@example.com", 12L, request(ApplicationStatus.APPLIED, "Changed")));
        verify(applicationRepository, times(2)).findByIdAndUserId(12L, 7L);
        verify(applicationRepository, never()).save(any(JobApplication.class));
    }

    @Test
    void deleteRemovesOwnedApplication() {
        User user = ownedUser();
        JobApplication application = new JobApplication();
        application.setUser(user);
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findByIdAndUserId(12L, user.getId())).thenReturn(Optional.of(application));

        service.delete("owner@example.com", 12L);

        verify(applicationRepository).delete((JobApplication) same(application));
    }

    @Test
    void statusChangeAppendsHistoryAndHistoryReadUsesOwnedApplication() {
        User user = ownedUser();
        JobApplication application = new JobApplication();
        application.setUser(user);
        application.setStatus(ApplicationStatus.APPLIED);
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findByIdAndUserId(12L, user.getId())).thenReturn(Optional.of(application));
        when(applicationRepository.save(application)).thenReturn(application);

        var response = service.changeStatus("owner@example.com", 12L,
                new StatusChangeRequest(ApplicationStatus.PHONE_SCREEN, "First round"));

        assertEquals(ApplicationStatus.PHONE_SCREEN, response.status());
        verify(historyRepository).save(argThat(entry -> entry.getStatus() == ApplicationStatus.PHONE_SCREEN
                && "First round".equals(entry.getNote())));
    }

    @Test
    void changingToCurrentStatusDoesNotCreateDuplicateHistory() {
        User user = ownedUser();
        JobApplication application = new JobApplication();
        application.setUser(user);
        application.setStatus(ApplicationStatus.APPLIED);
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findByIdAndUserId(12L, user.getId())).thenReturn(Optional.of(application));

        var response = service.changeStatus("owner@example.com", 12L,
                new StatusChangeRequest(ApplicationStatus.APPLIED, "No change"));

        assertEquals(ApplicationStatus.APPLIED, response.status());
        verify(applicationRepository, never()).save(any(JobApplication.class));
        verifyNoInteractions(historyRepository);
    }
}

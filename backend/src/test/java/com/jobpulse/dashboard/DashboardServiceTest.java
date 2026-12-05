package com.jobpulse.dashboard;

import com.jobpulse.application.ApplicationStatus;
import com.jobpulse.application.JobApplication;
import com.jobpulse.application.JobApplicationRepository;
import com.jobpulse.user.User;
import com.jobpulse.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {
    @Mock JobApplicationRepository applicationRepository;
    @Mock UserRepository userRepository;
    @InjectMocks DashboardService service;

    @Test
    void summaryCalculatesTotalsBreakdownResponseRateAndWeeklyCounts() {
        User user = new User();
        user.setEmail("owner@example.com");
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        LocalDate today = LocalDate.now();
        LocalDate currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        JobApplication applied = application(ApplicationStatus.APPLIED, today);
        JobApplication interview = application(ApplicationStatus.PHONE_SCREEN, currentMonday);
        JobApplication rejected = application(ApplicationStatus.REJECTED, null);
        when(applicationRepository.findAllByUserIdOrderByCreatedAtDesc(user.getId()))
                .thenReturn(List.of(applied, interview, rejected));

        var summary = service.getSummary("owner@example.com");

        assertEquals(3, summary.totalApplications());
        assertEquals(1L, summary.statusBreakdown().get(ApplicationStatus.APPLIED));
        assertEquals(1L, summary.statusBreakdown().get(ApplicationStatus.PHONE_SCREEN));
        assertEquals(1L, summary.statusBreakdown().get(ApplicationStatus.REJECTED));
        assertEquals(2.0 / 3.0, summary.responseRate(), 0.000001);
        assertEquals(12, summary.weeklyTrend().size());
        assertEquals(currentMonday, summary.weeklyTrend().get(11).weekStart());
        assertEquals(2, summary.weeklyTrend().get(11).count());
    }

    @Test
    void emptySummaryHasZeroResponseRateAndTwelveEmptyWeeks() {
        User user = new User();
        user.setEmail("owner@example.com");
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(applicationRepository.findAllByUserIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());

        var summary = service.getSummary("owner@example.com");

        assertEquals(0, summary.totalApplications());
        assertEquals(0.0, summary.responseRate());
        assertEquals(12, summary.weeklyTrend().size());
        assertTrue(summary.weeklyTrend().stream().allMatch(point -> point.count() == 0));
    }

    private JobApplication application(ApplicationStatus status, LocalDate appliedDate) {
        JobApplication application = new JobApplication();
        application.setStatus(status);
        application.setAppliedDate(appliedDate);
        return application;
    }
}

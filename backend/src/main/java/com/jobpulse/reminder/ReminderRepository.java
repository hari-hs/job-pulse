package com.jobpulse.reminder;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ReminderRepository extends JpaRepository<Reminder, Long> {

    List<Reminder> findByApplicationIdOrderByRemindAtAsc(Long applicationId);

    /** Traverses reminder -> application -> user, since a reminder has no user_id of its own. */
    Optional<Reminder> findByIdAndApplication_User_Id(Long id, Long userId);

    /**
     * JOIN FETCH pulls the application and its user into memory in this one
     * query, so the scheduler can read recipient/company/job-title later
     * without triggering a lazy-load outside an open session.
     */
    @Query("SELECT r FROM Reminder r JOIN FETCH r.application a JOIN FETCH a.user "
            + "WHERE r.remindAt <= :now AND (r.status = com.jobpulse.reminder.ReminderStatus.PENDING "
            + "OR (r.status = com.jobpulse.reminder.ReminderStatus.PROCESSING AND r.processingStartedAt <= :staleBefore "
            + "AND r.attemptCount < :maxAttempts)) "
            + "ORDER BY r.remindAt ASC")
    List<Reminder> findDueForSending(@Param("now") Instant now, @Param("staleBefore") Instant staleBefore,
                                     @Param("maxAttempts") int maxAttempts);

    @Modifying
    @Query("UPDATE Reminder r SET r.status = com.jobpulse.reminder.ReminderStatus.FAILED, r.processingStartedAt = null "
            + "WHERE r.status = com.jobpulse.reminder.ReminderStatus.PROCESSING "
            + "AND r.processingStartedAt <= :staleBefore AND r.attemptCount >= :maxAttempts")
    int failExhaustedStale(@Param("staleBefore") Instant staleBefore, @Param("maxAttempts") int maxAttempts);

    /**
     * Atomically claims a due reminder or reclaims one whose processing lease
     * expired. Returns 1 when this caller claims it, or 0 when it is no longer
     * eligible for processing.
     */
    @Modifying
    @Query("UPDATE Reminder r SET r.status = com.jobpulse.reminder.ReminderStatus.PROCESSING, "
            + "r.processingStartedAt = :now, r.attemptCount = r.attemptCount + 1 "
            + "WHERE r.id = :id AND r.remindAt <= :now AND (r.status = com.jobpulse.reminder.ReminderStatus.PENDING "
            + "OR (r.status = com.jobpulse.reminder.ReminderStatus.PROCESSING AND r.processingStartedAt <= :staleBefore)) "
            + "AND r.attemptCount < :maxAttempts")
    int claim(@Param("id") Long id, @Param("now") Instant now, @Param("staleBefore") Instant staleBefore,
              @Param("maxAttempts") int maxAttempts);

    @Modifying
    @Query("UPDATE Reminder r SET r.status = com.jobpulse.reminder.ReminderStatus.SENT, r.sentAt = :sentAt, "
            + "r.processingStartedAt = null WHERE r.id = :id AND r.status = com.jobpulse.reminder.ReminderStatus.PROCESSING")
    void markSent(@Param("id") Long id, @Param("sentAt") Instant sentAt);

    @Modifying
    @Query("UPDATE Reminder r SET r.status = CASE WHEN r.attemptCount >= :maxAttempts "
            + "THEN com.jobpulse.reminder.ReminderStatus.FAILED ELSE com.jobpulse.reminder.ReminderStatus.PENDING END, "
            + "r.processingStartedAt = null WHERE r.id = :id AND r.status = com.jobpulse.reminder.ReminderStatus.PROCESSING")
    int markFailed(@Param("id") Long id, @Param("maxAttempts") int maxAttempts);
}

package com.jobpulse.application;

import com.jobpulse.application.dto.JobApplicationRequest;
import com.jobpulse.user.User;
import com.jobpulse.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ApplicationSearchIntegrationTest {
    @Autowired JobApplicationService service;
    @Autowired UserRepository userRepository;

    @Test
    void searchesCompanyTitleAndNotesWithoutCrossingOwnershipAndSupportsSortAndPaging() {
        String ownerEmail = "search-owner-" + UUID.randomUUID() + "@example.com";
        String otherEmail = "search-other-" + UUID.randomUUID() + "@example.com";
        createUser(ownerEmail);
        createUser(otherEmail);
        create(ownerEmail, "Acme Labs", "Engineer", "Follow up next week");
        create(ownerEmail, "Blue Systems", "UX Designer", "Referral from Acme");
        create(ownerEmail, "Cloud Co", "Acme Integration", "Prepare portfolio");
        create(otherEmail, "Private Co", "Developer", "Acme confidential");

        var matches = service.search(ownerEmail, null, null, "ACME", null, null, PageRequest.of(0, 10));
        var notesMatch = service.search(ownerEmail, null, null, "follow", null, null, PageRequest.of(0, 10));
        var sortedPage = service.search(ownerEmail, null, null, null, null, null,
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "companyName")));

        assertEquals(3, matches.totalElements());
        assertEquals(1, notesMatch.totalElements());
        assertEquals("Acme Labs", matches.content().get(0).companyName());
        assertEquals(3, sortedPage.totalElements());
        assertEquals(2, sortedPage.content().size());
        assertEquals("Acme Labs", sortedPage.content().get(0).companyName());
        assertEquals("Blue Systems", sortedPage.content().get(1).companyName());
    }

    private void createUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("test-hash");
        userRepository.saveAndFlush(user);
    }

    private void create(String email, String company, String title, String notes) {
        service.create(email, new JobApplicationRequest(company, title, null,
                ApplicationStatus.APPLIED, null, null, null, notes));
    }
}

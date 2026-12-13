
package com.cognitiveinterviewer.testcase.controller;

import com.cognitiveinterviewer.testcase.dto.*;
import com.cognitiveinterviewer.testcase.service.TestCaseService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class TestCaseController {

    private final TestCaseService testCaseService;

    public TestCaseController(TestCaseService testCaseService) {
        this.testCaseService = testCaseService;
    }

    // ADMIN: Create a test case
    @PostMapping("/questions/{questionId}/test-cases")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public TestCaseAdminResponse create(
            @PathVariable Long questionId,
            @Valid @RequestBody CreateTestCaseRequest request
    ) {
        return testCaseService.create(questionId, request);
    }

    // ADMIN: View all test cases, including hidden cases
    @GetMapping("/questions/{questionId}/test-cases")
    @PreAuthorize("hasRole('ADMIN')")
    public List<TestCaseAdminResponse> getAllForAdmin(
            @PathVariable Long questionId
    ) {
        return testCaseService.getAllForAdmin(questionId);
    }

    // CANDIDATE: View public test cases only
    @GetMapping("/questions/{questionId}/public-test-cases")
    public List<PublicTestCaseResponse> getPublicTestCases(
            @PathVariable Long questionId
    ) {
        return testCaseService.getPublicTestCases(questionId);
    }

    // ADMIN: Deactivate a test case
    @PatchMapping("/test-cases/{testCaseId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(
            @PathVariable Long testCaseId
    ) {
        testCaseService.deactivate(testCaseId);
    }
}

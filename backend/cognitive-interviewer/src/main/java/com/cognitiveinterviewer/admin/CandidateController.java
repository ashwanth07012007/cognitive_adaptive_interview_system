package com.cognitiveinterviewer.admin;

import com.cognitiveinterviewer.user.entity.Role;
import com.cognitiveinterviewer.user.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class CandidateController {

    private final UserRepository userRepository;

    public CandidateController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/candidates")
    public List<CandidateDto> candidates() {
        return userRepository.findByRoleOrderByFullNameAsc(Role.CANDIDATE)
                .stream()
                .map(user -> new CandidateDto(user.getId(), user.getFullName(), user.getEmail()))
                .toList();
    }

    public record CandidateDto(Long id, String name, String email) {}
}

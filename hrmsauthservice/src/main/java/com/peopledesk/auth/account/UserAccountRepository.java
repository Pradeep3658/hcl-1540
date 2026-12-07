package com.peopledesk.auth.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByIdAndWorkspaceId(Long id, String workspaceId);
    java.util.List<UserAccount> findAllByWorkspaceId(String workspaceId);
    long countByWorkspaceId(String workspaceId);
    Optional<UserAccount> findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByEmployeeIdAndWorkspaceId(Long employeeId, String workspaceId);
}

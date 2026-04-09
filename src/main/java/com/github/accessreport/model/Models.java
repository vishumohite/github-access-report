package com.github.accessreport.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public class Models {

    // --- GitHub API response types ---

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GitHubRepo(
            long id,
            String name,
            @JsonProperty("full_name") String fullName,
            @JsonProperty("private") boolean isPrivate,
            String visibility
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GitHubCollaborator(
            long id,
            String login,
            @JsonProperty("avatar_url") String avatarUrl,
            @JsonProperty("role_name") String roleName,
            Permissions permissions
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Permissions(
            boolean admin,
            boolean maintain,
            boolean push,
            boolean triage,
            boolean pull
    ) {
        public String highestRole() {
            if (admin) return "admin";
            if (maintain) return "maintain";
            if (push) return "write";
            if (triage) return "triage";
            return "read";
        }
    }

    // --- Report output types ---

    public record AccessReport(
            String organization,
            Instant generatedAt,
            ReportSummary summary,
            List<UserAccess> users
    ) {}

    public record ReportSummary(
            int totalUsers,
            int totalRepositories,
            int totalAccessEntries
    ) {}

    public record UserAccess(
            String username,
            String avatarUrl,
            List<RepoAccess> repositories
    ) {}

    public record RepoAccess(
            String repository,
            String permission,
            boolean isPrivate
    ) {}

    public record ErrorResponse(
            int status,
            String error,
            String message,
            Instant timestamp
    ) {}
}

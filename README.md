# GitHub Organization Access Report

A Spring Boot service that connects to the GitHub API and generates a report showing which users have access to which repositories within an organization.

## Prerequisites

- Java 17+
- Maven 3.8+
- A GitHub Personal Access Token with `read:org` and `repo` scopes

## Quick Start

```bash
# Set your GitHub token
export GITHUB_TOKEN=ghp_your_token_here

# Build and run
./mvnw spring-boot:run
```

The server starts on port 8080.

## API Usage

### Get Access Report

```
GET /api/orgs/{org}/access-report
```

Example:

```bash
curl http://localhost:8080/api/orgs/my-org/access-report | jq .
```

### Response Format

```json
{
  "organization": "my-org",
  "generatedAt": "2026-04-09T12:00:00Z",
  "summary": {
    "totalUsers": 42,
    "totalRepositories": 15,
    "totalAccessEntries": 180
  },
  "users": [
    {
      "username": "alice",
      "avatarUrl": "https://avatars.githubusercontent.com/u/123",
      "repositories": [
        {
          "repository": "backend-api",
          "permission": "admin",
          "isPrivate": true
        }
      ]
    }
  ]
}
```

## Authentication

The service authenticates with GitHub using a Personal Access Token (PAT). Set it via the `GITHUB_TOKEN` environment variable. The token needs these scopes:

| Scope | Why |
|-------|-----|
| `read:org` | List organization repos and members |
| `repo` | Access private repo collaborator lists |

For GitHub Apps, use an installation token with Repository and Organization read permissions.

## Configuration

All configurable via environment variables or `application.properties`:

| Property | Default | Description |
|----------|---------|-------------|
| `GITHUB_TOKEN` | (none) | GitHub PAT |
| `github.page-size` | 100 | Items per API page (max 100) |
| `github.max-concurrent-requests` | 10 | Parallel collaborator fetches |
| `github.cache-ttl-minutes` | 5 | How long to cache a report |

## Design Decisions

**Concurrency**: Collaborator lists for each repo are fetched concurrently using Project Reactor's `flatMap` with a bounded concurrency of 10. This keeps things fast for 100+ repos without hammering GitHub's rate limits.

**Pagination**: All list endpoints use GitHub's `Link` header pagination to handle orgs of any size.

**Caching**: Reports are cached in-memory (Caffeine) for 5 minutes to avoid redundant API calls on repeated requests.

**User-centric view**: The raw GitHub data is repo-centric (repo -> collaborators). The service inverts this to user-centric (user -> repos) since that's more useful for access auditing.

**Error handling**: GitHub API errors (401, 403, 404) are propagated with the original status code. 5xx errors from GitHub are returned as 502 to the caller.

## Project Structure

```
src/main/java/com/github/accessreport/
├── AccessReportApplication.java      # Entry point
├── config/
│   ├── GitHubProperties.java         # Typed config
│   └── WebClientConfig.java          # WebClient + cache setup
├── controller/
│   └── AccessReportController.java   # REST endpoint
├── exception/
│   └── GitHubApiException.java       # API error wrapper
├── model/
│   └── Models.java                   # Records for API + report types
└── service/
    └── GitHubAccessService.java      # Core logic: fetch, paginate, aggregate
```

## Running Tests

```bash
./mvnw test
```

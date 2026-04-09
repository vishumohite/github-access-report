package com.github.accessreport.service;

import com.github.accessreport.config.GitHubProperties;
import com.github.accessreport.exception.GitHubApiException;
import com.github.accessreport.model.Models.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class GitHubAccessService {

    private static final Logger log = LoggerFactory.getLogger(GitHubAccessService.class);
    private static final Pattern NEXT_LINK = Pattern.compile("<([^>]+)>;\\s*rel=\"next\"");

    private final WebClient client;
    private final GitHubProperties props;

    public GitHubAccessService(WebClient gitHubWebClient, GitHubProperties props) {
        this.client = gitHubWebClient;
        this.props = props;
    }

    @Cacheable("accessReport")
    public Mono<AccessReport> generateReport(String org) {
        log.info("Generating access report for org: {}", org);

        return fetchAllRepos(org)
                .collectList()
                .flatMap(repos -> {
                    log.info("Found {} repositories for {}", repos.size(), org);
                    return fetchCollaboratorsForAll(org, repos)
                            .map(repoCollabs -> buildReport(org, repos, repoCollabs));
                });
    }

    private Flux<GitHubRepo> fetchAllRepos(String org) {
        String startUrl = "/orgs/{org}/repos?per_page={perPage}&type=all&page=1";
        return fetchPaginated(startUrl, GitHubRepo.class, Map.of("org", org, "perPage", props.getPageSize()));
    }

    private Flux<GitHubCollaborator> fetchCollaborators(String org, String repo) {
        String startUrl = "/repos/{org}/{repo}/collaborators?per_page={perPage}&affiliation=all&page=1";
        return fetchPaginated(startUrl, GitHubCollaborator.class,
                Map.of("org", org, "repo", repo, "perPage", props.getPageSize()));
    }

    /**
     * Fetches collaborators for all repos concurrently, bounded by maxConcurrentRequests.
     */
    private Mono<Map<String, List<GitHubCollaborator>>> fetchCollaboratorsForAll(
            String org, List<GitHubRepo> repos) {

        return Flux.fromIterable(repos)
                .flatMap(repo ->
                        fetchCollaborators(org, repo.name())
                                .collectList()
                                .map(collabs -> Map.entry(repo.name(), collabs))
                                .doOnError(e -> log.warn("Failed to fetch collaborators for {}: {}",
                                        repo.name(), e.getMessage()))
                                .onErrorReturn(Map.entry(repo.name(), List.of())),
                        props.getMaxConcurrentRequests()
                )
                .collectList()
                .map(entries -> entries.stream()
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    }

    /**
     * Generic paginated fetch that follows GitHub's Link header.
     */
    private <T> Flux<T> fetchPaginated(String urlTemplate, Class<T> type, Map<String, Object> vars) {
        String expandedUrl = expandTemplate(urlTemplate, vars);

        return fetchPage(expandedUrl, type)
                .expand(page -> {
                    if (page.nextUrl == null) return Mono.empty();
                    return fetchPage(page.nextUrl, type);
                })
                .flatMapIterable(page -> page.items);
    }

    private <T> Mono<Page<T>> fetchPage(String url, Class<T> type) {
        return client.get()
                .uri(url)
                .exchangeToMono(response -> {
                    if (response.statusCode().is4xxClientError() || response.statusCode().is5xxServerError()) {
                        return response.bodyToMono(String.class)
                                .flatMap(body -> Mono.error(new GitHubApiException(
                                        response.statusCode().value(), body)));
                    }
                    String linkHeader = response.headers().asHttpHeaders().getFirst("Link");
                    String nextUrl = parseLinkNext(linkHeader);
                    return response.bodyToFlux(type)
                            .collectList()
                            .map(items -> new Page<>(items, nextUrl));
                });
    }

    private String parseLinkNext(String linkHeader) {
        if (linkHeader == null) return null;
        Matcher m = NEXT_LINK.matcher(linkHeader);
        if (m.find()) {
            String url = m.group(1);
            // Strip the base URL if present so WebClient can use it relative
            if (url.startsWith(props.getApiBaseUrl())) {
                url = url.substring(props.getApiBaseUrl().length());
            }
            return url;
        }
        return null;
    }

    private String expandTemplate(String template, Map<String, Object> vars) {
        String result = template;
        for (var entry : vars.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", String.valueOf(entry.getValue()));
        }
        return result;
    }

    private AccessReport buildReport(String org, List<GitHubRepo> repos,
                                     Map<String, List<GitHubCollaborator>> repoCollabs) {
        // Invert: repo->collaborators to user->repos
        Map<String, UserBuilder> userMap = new TreeMap<>();

        Map<String, GitHubRepo> repoLookup = repos.stream()
                .collect(Collectors.toMap(GitHubRepo::name, r -> r));

        for (var entry : repoCollabs.entrySet()) {
            String repoName = entry.getKey();
            GitHubRepo repo = repoLookup.get(repoName);
            boolean isPrivate = repo != null && repo.isPrivate();

            for (GitHubCollaborator collab : entry.getValue()) {
                String permission = collab.roleName() != null
                        ? collab.roleName()
                        : (collab.permissions() != null ? collab.permissions().highestRole() : "unknown");

                userMap.computeIfAbsent(collab.login(),
                                login -> new UserBuilder(login, collab.avatarUrl()))
                        .addRepo(new RepoAccess(repoName, permission, isPrivate));
            }
        }

        List<UserAccess> users = userMap.values().stream()
                .map(UserBuilder::build)
                .toList();

        int totalEntries = users.stream().mapToInt(u -> u.repositories().size()).sum();

        return new AccessReport(
                org,
                Instant.now(),
                new ReportSummary(users.size(), repos.size(), totalEntries),
                users
        );
    }

    private static class UserBuilder {
        private final String login;
        private final String avatarUrl;
        private final List<RepoAccess> repos = new ArrayList<>();

        UserBuilder(String login, String avatarUrl) {
            this.login = login;
            this.avatarUrl = avatarUrl;
        }

        void addRepo(RepoAccess repo) { repos.add(repo); }

        UserAccess build() {
            repos.sort(Comparator.comparing(RepoAccess::repository));
            return new UserAccess(login, avatarUrl, List.copyOf(repos));
        }
    }

    private record Page<T>(List<T> items, String nextUrl) {}
}

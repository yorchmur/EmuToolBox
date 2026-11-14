# Spec Delta

## ADDED Requirements

### Requirement: Checks reuse cached GitHub answers
GitHub API answers SHALL be cached on the device and reused as GitHub's cache headers allow. Within GitHub's freshness window a repeated lookup SHALL be answered from the cache without a request. After it, the lookup SHALL ask GitHub whether the answer changed, and an unchanged answer SHALL reuse the cached release. Rate-limit refusals SHALL NOT be cached. Answers given with a token and without one SHALL NOT be mixed.

#### Scenario: Refresh twice in a row
- **WHEN** the user taps "Refresh" twice within a minute and no release changed
- **THEN** the second Refresh shows the same results without sending the release lookups to GitHub again

#### Scenario: Unchanged release later
- **WHEN** the user taps "Refresh" again after GitHub's freshness window and the release is unchanged
- **THEN** GitHub answers "not modified" and the panel keeps the same new version

#### Scenario: Rate limit not replayed
- **WHEN** a lookup was refused because of the rate limit and the user taps "Refresh" after the limit resets
- **THEN** the lookup is sent to GitHub again

# Spec Delta

## ADDED Requirements

### Requirement: Results apply only to the repository checked
A check result SHALL be recorded for a source only if the source still points at the repository that was checked when the result arrives. A result for a repository the source no longer points at SHALL be discarded. This applies to a successful release, a failure reason, and a rate-limit reason.

#### Scenario: Source edited during refresh
- **WHEN** a refresh is checking a source's old repository and the user changes that source to a different repository before the check finishes
- **THEN** the old repository's release is not shown on the panel, which stays in the not-checked state until the next Refresh

#### Scenario: Rename during refresh
- **WHEN** a refresh is checking a source and the user changes only its Name before the check finishes
- **THEN** the check result is recorded as usual

# update-checking Specification

## Purpose

Shows the user, on the Apps screen, which watched GitHub repositories have a release newer than the one they last downloaded, and keeps that view in step with the Settings source list when the user refreshes.

## Requirements

### Requirement: Apps screen layout
The Apps screen SHALL show a "Refresh" button at the top, an update counter at the top right, and one panel per tracked repository below them.

#### Scenario: Screen elements
- **WHEN** the user opens the Apps screen with three tracked repositories
- **THEN** the Refresh button and the counter are at the top and three panels are listed below

### Requirement: Empty state
When there are no panels, the Apps screen SHALL show a message telling the user to add a source in Settings.

#### Scenario: No sources
- **WHEN** the Apps screen has no panels
- **THEN** it shows a message directing the user to Settings to add a source

### Requirement: Refresh reconciles panels with Settings
Tapping "Refresh" SHALL make the set of panels match the Settings source list: a panel SHALL be added for every source without one, and every panel whose source is no longer in Settings SHALL be removed. Deleting a source in Settings SHALL also remove its panel immediately.

#### Scenario: New source gets a panel
- **WHEN** the user adds a source in Settings, returns to Apps and taps "Refresh"
- **THEN** a panel for that source appears

#### Scenario: Deleted source loses its panel
- **WHEN** the user deletes a source in Settings and returns to Apps
- **THEN** its panel is gone, and tapping "Refresh" does not bring it back

### Requirement: Refresh checks the latest release
On Refresh, the app SHALL look up each source's latest published GitHub release (excluding drafts and pre-releases) and record its tag as that panel's new version.

#### Scenario: Latest release found
- **WHEN** the repository's latest release has tag "v1.19"
- **THEN** after Refresh the panel's new version is "v1.19"

### Requirement: Update detection
A panel SHALL be marked "update available" when its new version differs from its previous version, comparing tags as exact text. A source never downloaded through EmuToolBox has no previous version and SHALL count as having an update when it has a release.

#### Scenario: Newer release
- **WHEN** previous version is "v1.18" and new version is "v1.19"
- **THEN** the panel shows the update-available sign

#### Scenario: Same release
- **WHEN** previous and new version are both "v1.19"
- **THEN** the panel shows the up-to-date sign

#### Scenario: Never downloaded
- **WHEN** a source has a release but nothing was downloaded for it yet
- **THEN** the panel shows the update-available sign

### Requirement: Panel content
Each panel SHALL show the application name from the source's Name field, a "Details" button, and a sign that distinguishes "update available", "up to date" and "check failed" by both icon and text, not by colour alone.

#### Scenario: Panel shows name and sign
- **WHEN** the "PPSSPP" source has an update available
- **THEN** its panel shows "PPSSPP", a "Details" button and a labelled update-available sign

### Requirement: Update counter
The counter SHALL show how many panels are currently marked "update available", including 0, and SHALL update whenever a panel's state changes.

#### Scenario: Count after refresh
- **WHEN** a refresh finishes with two of four panels marked update available
- **THEN** the counter shows 2

#### Scenario: Count drops after download
- **WHEN** the user downloads the new version for one of those two panels
- **THEN** the counter shows 1

### Requirement: Refresh progress
While a refresh is running, the app SHALL show progress and SHALL ignore further Refresh taps until it finishes. Sources SHALL be checked independently so that a slow source does not hold back the others' results.

#### Scenario: Double tap
- **WHEN** the user taps "Refresh" twice quickly
- **THEN** only one refresh runs

### Requirement: Per-source failures are isolated
If checking one source fails, only that panel SHALL show the "check failed" sign with a short reason, and it SHALL keep its last known new version. Other sources SHALL still be checked and updated. Reasons SHALL distinguish at least: no network, repository not found, no releases, and GitHub rate limit reached.

#### Scenario: One repository missing
- **WHEN** one source's repository no longer exists and the others are reachable
- **THEN** that panel shows "check failed" with a "repository not found" reason and the other panels refresh normally

#### Scenario: Rate limit
- **WHEN** GitHub refuses requests because the hourly limit is reached
- **THEN** affected panels show a reason saying the GitHub limit was reached and when checking will be possible again, if GitHub reported it

#### Scenario: Offline
- **WHEN** the device has no network and the user taps "Refresh"
- **THEN** every panel keeps its previous content and shows a "no network" reason

### Requirement: Results persist between launches
Panels and their last known versions, signs and failure reasons SHALL be shown as they were after the last refresh when the app is reopened, before any new refresh.

#### Scenario: Reopen app
- **WHEN** the user refreshes, closes the app and reopens it
- **THEN** the Apps screen shows the same panels, signs and counter without refreshing

### Requirement: Encrypted transport only
All requests to GitHub SHALL use HTTPS, and the app SHALL NOT permit cleartext network traffic. Repository owner and name SHALL only reach the request URL after passing the source validation rules.

#### Scenario: Cleartext blocked
- **WHEN** any component of the app attempts an http:// request
- **THEN** the request is refused by the platform

### Requirement: Results apply only to the repository checked
A check result SHALL be recorded for a source only if the source still points at the repository that was checked when the result arrives. A result for a repository the source no longer points at SHALL be discarded. This applies to a successful release, a failure reason, and a rate-limit reason.

#### Scenario: Source edited during refresh
- **WHEN** a refresh is checking a source's old repository and the user changes that source to a different repository before the check finishes
- **THEN** the old repository's release is not shown on the panel, which stays in the not-checked state until the next Refresh

#### Scenario: Rename during refresh
- **WHEN** a refresh is checking a source and the user changes only its Name before the check finishes
- **THEN** the check result is recorded as usual

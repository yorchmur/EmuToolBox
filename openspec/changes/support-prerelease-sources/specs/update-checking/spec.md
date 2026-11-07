# Spec Delta

## MODIFIED Requirements

### Requirement: Refresh checks the latest release
On Refresh, the app SHALL look up each source's latest GitHub release and record its tag as that panel's new version. Drafts SHALL always be excluded. For a source with "Include pre-releases" off, the latest release SHALL be the newest stable release, excluding pre-releases. For a source with it on, the latest release SHALL be the newest release, whether stable or pre-release, in GitHub's release order.

#### Scenario: Latest release found
- **WHEN** the repository's latest release has tag "v1.19"
- **THEN** after Refresh the panel's new version is "v1.19"

#### Scenario: Newer pre-release, switch off
- **WHEN** a repository's newest release is pre-release "v2.0-beta.1", the newest stable release is "v1.9", and the source has "Include pre-releases" off
- **THEN** after Refresh the panel's new version is "v1.9"

#### Scenario: Newer pre-release, switch on
- **WHEN** a repository's newest release is pre-release "v2.0-beta.1", the newest stable release is "v1.9", and the source has "Include pre-releases" on
- **THEN** after Refresh the panel's new version is "v2.0-beta.1" and its APK and ZIP assets are those of "v2.0-beta.1"

#### Scenario: Only pre-releases, switch on
- **WHEN** every release of "https://github.com/sassiestrhihno/boxshelf-beta" is a pre-release, the newest is "v1.82.0-beta.8", and the source has "Include pre-releases" on
- **THEN** after Refresh the panel's new version is "v1.82.0-beta.8" and its APK can be downloaded from Details

#### Scenario: Switch turned off again
- **WHEN** a source showing new version "v2.0-beta.1" has "Include pre-releases" turned off and the user taps "Refresh"
- **THEN** the panel's new version becomes the newest stable release

### Requirement: Per-source failures are isolated
If checking one source fails, only that panel SHALL show the "check failed" sign with a short reason, and it SHALL keep its last known new version. Other sources SHALL still be checked and updated. Reasons SHALL distinguish at least: no network, repository not found, no releases, only pre-releases, and GitHub rate limit reached.

#### Scenario: One repository missing
- **WHEN** one source's repository no longer exists and the others are reachable
- **THEN** that panel shows "check failed" with a "repository not found" reason and the other panels refresh normally

#### Scenario: Rate limit
- **WHEN** GitHub refuses requests because the hourly limit is reached
- **THEN** affected panels show a reason saying the GitHub limit was reached and when checking will be possible again, if GitHub reported it

#### Scenario: Offline
- **WHEN** the device has no network and the user taps "Refresh"
- **THEN** every panel keeps its previous content and shows a "no network" reason

#### Scenario: Repository without releases
- **WHEN** a source's repository exists but has no releases at all
- **THEN** its panel shows "check failed" with a "no releases" reason, whether "Include pre-releases" is on or off

#### Scenario: Only pre-releases, switch off
- **WHEN** every release of a source's repository is a pre-release and the source has "Include pre-releases" off
- **THEN** its panel shows "check failed" with a reason saying only pre-releases are available and they can be included in the source's settings

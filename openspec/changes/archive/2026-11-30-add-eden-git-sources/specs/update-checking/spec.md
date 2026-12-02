# Spec Delta

## MODIFIED Requirements

### Requirement: Refresh checks the latest release
On Refresh, the app SHALL look up each source's latest release on that source's own host, GitHub or git.eden-emu.dev, and record its tag as that panel's new version. Drafts SHALL always be excluded. For a source with "Include pre-releases" off, the latest release SHALL be the newest stable release, excluding pre-releases. For a source with it on, the latest release SHALL be the newest release, whether stable or pre-release, in the host's release order.

#### Scenario: Latest release found
- **WHEN** the repository's latest release has tag "v1.19"
- **THEN** after Refresh the panel's new version is "v1.19"

#### Scenario: Eden source checked on its server
- **WHEN** a source for "https://git.eden-emu.dev/eden-emu/eden" exists, its newest stable release on git.eden-emu.dev is "v0.2.1" with Android APKs attached, and the user taps "Refresh"
- **THEN** the panel's new version is "v0.2.1", its APKs are offered in Details, and no request for this source is sent to GitHub

#### Scenario: Eden nightly checked
- **WHEN** a source for "https://git.eden-emu.dev/eden-ci/nightly" exists, its newest release is "v1795995219.ef22d01ad2" with no attached files and APK links in its notes, and the user taps "Refresh"
- **THEN** the panel's new version is "v1795995219.ef22d01ad2" and the APKs linked in its notes are offered in Details

#### Scenario: Newer pre-release, switch off
- **WHEN** a repository's newest release is pre-release "v2.0-beta.1", the newest stable release is "v1.9", and the source has "Include pre-releases" off
- **THEN** after Refresh the panel's new version is "v1.9"

#### Scenario: Newer pre-release, switch on
- **WHEN** a repository's newest release is pre-release "v2.0-beta.1", the newest stable release is "v1.9", and the source has "Include pre-releases" on
- **THEN** after Refresh the panel's new version is "v2.0-beta.1" and its APK and ZIP assets are those of "v2.0-beta.1"

#### Scenario: Eden pre-release, switch on
- **WHEN** an Eden source's newest release on git.eden-emu.dev is a pre-release "v0.3.0-rc1", the newest stable release is "v0.2.1", and the source has "Include pre-releases" on
- **THEN** after Refresh the panel's new version is "v0.3.0-rc1"

#### Scenario: Only pre-releases, switch on
- **WHEN** every release of "https://github.com/sassiestrhihno/boxshelf-beta" is a pre-release, the newest is "v1.82.0-beta.8", and the source has "Include pre-releases" on
- **THEN** after Refresh the panel's new version is "v1.82.0-beta.8" and its APK can be downloaded from Details

#### Scenario: Switch turned off again
- **WHEN** a source showing new version "v2.0-beta.1" has "Include pre-releases" turned off and the user taps "Refresh"
- **THEN** the panel's new version becomes the newest stable release

### Requirement: Per-source failures are isolated
If checking one source fails, only that panel SHALL show the "check failed" sign with a short reason, and it SHALL keep its last known new version. Other sources SHALL still be checked and updated. Reasons SHALL distinguish at least: no network, server could not be reached, repository not found, no releases, only pre-releases, and the host's rate limit reached.

#### Scenario: One repository missing
- **WHEN** one source's repository no longer exists and the others are reachable
- **THEN** that panel shows "check failed" with a "repository not found" reason and the other panels refresh normally

#### Scenario: Rate limit
- **WHEN** GitHub refuses requests because the hourly limit is reached
- **THEN** affected panels show a reason saying the GitHub limit was reached and when checking will be possible again, if GitHub reported it

#### Scenario: Eden rate limit
- **WHEN** git.eden-emu.dev refuses a request because of its rate limit
- **THEN** that panel shows a reason saying the git.eden-emu.dev limit was reached, and the reason does not mention GitHub

#### Scenario: Offline
- **WHEN** the device has no network and the user taps "Refresh"
- **THEN** every panel keeps its previous content; GitHub panels show a "no network" reason and git.eden-emu.dev panels show the server-unreachable reason

#### Scenario: Eden server down
- **WHEN** git.eden-emu.dev does not answer and GitHub is reachable
- **THEN** each git.eden-emu.dev panel keeps its last known new version and shows a reason saying git.eden-emu.dev could not be reached, and the GitHub panels refresh normally

#### Scenario: Repository without releases
- **WHEN** a source's repository exists but has no releases at all
- **THEN** its panel shows "check failed" with a "no releases" reason, whether "Include pre-releases" is on or off

#### Scenario: Only pre-releases, switch off
- **WHEN** every release of a source's repository is a pre-release and the source has "Include pre-releases" off
- **THEN** its panel shows "check failed" with a reason saying only pre-releases are available and they can be included in the source's settings

### Requirement: Encrypted transport only
All requests to GitHub and to git.eden-emu.dev SHALL use HTTPS, and the app SHALL NOT permit cleartext network traffic. Repository owner and name SHALL only reach a request URL after passing the source validation rules, and SHALL only be sent to the host the source was saved with.

#### Scenario: Cleartext blocked
- **WHEN** any component of the app attempts an http:// request
- **THEN** the request is refused by the platform

#### Scenario: Request goes to the source's host
- **WHEN** Refresh checks a git.eden-emu.dev source
- **THEN** its release lookup is an https request to git.eden-emu.dev and to no other host

### Requirement: Results apply only to the repository checked
A check result SHALL be recorded for a source only if the source still points at the repository that was checked, on the same host, when the result arrives. A result for a repository the source no longer points at SHALL be discarded. This applies to a successful release, a failure reason, and a rate-limit reason.

#### Scenario: Source edited during refresh
- **WHEN** a refresh is checking a source's old repository and the user changes that source to a different repository before the check finishes
- **THEN** the old repository's release is not shown on the panel, which stays in the not-checked state until the next Refresh

#### Scenario: Host changed during refresh
- **WHEN** a refresh is checking "https://github.com/eden-emu/eden" and the user changes that source to "https://git.eden-emu.dev/eden-emu/eden" before the check finishes
- **THEN** the GitHub result is discarded and the panel stays in the not-checked state until the next Refresh

#### Scenario: Rename during refresh
- **WHEN** a refresh is checking a source and the user changes only its Name before the check finishes
- **THEN** the check result is recorded as usual

## ADDED Requirements

### Requirement: Eden server unreachable reason
For a git.eden-emu.dev source, a connection failure (timeout, unknown host, refused connection, TLS failure) SHALL be reported with a reason saying git.eden-emu.dev could not be reached. For a GitHub source the same failure SHALL stay "no network". The reason SHALL be kept between launches like any other failure reason.

#### Scenario: Reason names the server
- **WHEN** a git.eden-emu.dev source's check times out
- **THEN** its panel shows "check failed" with a reason naming git.eden-emu.dev, not "no network"

#### Scenario: Reopen after an unreachable check
- **WHEN** the user closes and reopens the app after that check
- **THEN** the panel still shows the reason naming git.eden-emu.dev

### Requirement: Eden checks reuse cached answers
Answers from git.eden-emu.dev SHALL be cached on the device and reused as that server's cache headers allow, by the same rules as GitHub answers. Rate-limit refusals SHALL NOT be cached. A rate limit reported by one host SHALL NOT stop or mark the checks of sources on the other host.

#### Scenario: Refresh twice in a row
- **WHEN** the user taps "Refresh" twice within the server's freshness window and no Eden release changed
- **THEN** the second Refresh shows the same results for Eden sources

#### Scenario: GitHub limit does not block Eden
- **WHEN** GitHub reports its rate limit during a Refresh that also checks a git.eden-emu.dev source
- **THEN** the Eden source is still checked on git.eden-emu.dev and its panel does not show the GitHub limit reason

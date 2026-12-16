# update-checking Specification

## Purpose

Shows the user, on the Apps screen, which watched GitHub repositories have a release newer than the one they last downloaded, and keeps that view in step with the Settings source list when the user refreshes.

## Requirements

### Requirement: Apps screen layout
The Apps screen SHALL show, at the top, a filter button, then a "Refresh" button to its right, then an update counter at the top right, and one panel per tracked repository below them. A gap of at least 8dp SHALL separate the Refresh button from the update counter, whether the updates filter is on or off.

#### Scenario: Screen elements
- **WHEN** the user opens the Apps screen with three tracked repositories
- **THEN** the filter button, the Refresh button and the counter are at the top in that order from left to right, and three panels are listed below

#### Scenario: Gap before the counter
- **WHEN** the user opens the Apps screen with the updates filter off
- **THEN** the counter's left edge is at least 8dp right of the Refresh button's right edge

#### Scenario: Gap before the active counter
- **WHEN** the updates filter is on and the counter shows its active style
- **THEN** the counter's left edge, including its ring, is at least 8dp right of the Refresh button's right edge

#### Scenario: Title fits at narrow width
- **WHEN** the Apps screen is shown at 320dp width, with the updates filter off or on
- **THEN** the "Apps" title stays on one line

### Requirement: Empty state
When there are no panels, the Apps screen SHALL show a message telling the user to add a source in Settings and an "Open Settings" button. Tapping "Open Settings" SHALL open the Settings → Sources screen with the first-level Settings screen beneath it on the back stack, so pressing Back returns to Settings and pressing Back again returns to Apps.

#### Scenario: No sources
- **WHEN** the Apps screen has no panels
- **THEN** it shows a message directing the user to Settings to add a source and an "Open Settings" button

#### Scenario: Open Settings from empty state jumps to Sources
- **WHEN** the user taps "Open Settings" on the empty Apps screen
- **THEN** the Sources screen under Settings is shown, pressing Back opens the first-level Settings screen, and pressing Back again returns to Apps

### Requirement: Refresh reconciles panels with Settings
Tapping "Refresh" SHALL make the set of panels match the Settings source list: a panel SHALL be added for every source without one, and every panel whose source is no longer in Settings SHALL be removed. Deleting a source in Settings SHALL also remove its panel immediately.

#### Scenario: New source gets a panel
- **WHEN** the user adds a source in Settings, returns to Apps and taps "Refresh"
- **THEN** a panel for that source appears

#### Scenario: Deleted source loses its panel
- **WHEN** the user deletes a source in Settings and returns to Apps
- **THEN** its panel is gone, and tapping "Refresh" does not bring it back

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
The counter SHALL show how many of the panels currently shown are marked "update available", including 0, and SHALL update whenever a panel's state or the tag filter changes. With "All" chosen, it counts every panel.

#### Scenario: Count after refresh
- **WHEN** a refresh finishes with two of four panels marked update available
- **THEN** the counter shows 2

#### Scenario: Count drops after download
- **WHEN** the user downloads the new version for one of those two panels
- **THEN** the counter shows 1

#### Scenario: Count follows the tag filter
- **WHEN** two panels have updates, only one of them is tagged "Sony", and the user chooses "Sony"
- **THEN** the counter shows 1

### Requirement: Refresh progress
While a refresh is running, the app SHALL show progress and SHALL ignore further Refresh taps until it finishes. Sources SHALL be checked independently so that a slow source does not hold back the others' results.

#### Scenario: Double tap
- **WHEN** the user taps "Refresh" twice quickly
- **THEN** only one refresh runs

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

### Requirement: Results persist between launches
Panels and their last known versions, signs and failure reasons SHALL be shown as they were after the last refresh when the app is reopened, before any new refresh.

#### Scenario: Reopen app
- **WHEN** the user refreshes, closes the app and reopens it
- **THEN** the Apps screen shows the same panels, signs and counter without refreshing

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

### Requirement: Tag filter menu
Tapping the filter button SHALL open a drop-down. Its first entry SHALL be "All", followed by every distinct tag of the panels on the Apps screen, listed once ignoring letter case and sorted alphabetically ignoring case. The current choice SHALL be marked in the drop-down. With no tags on any panel, the drop-down SHALL show only "All".

#### Scenario: Tags listed
- **WHEN** the panels' sources have tags "Sony", "psp" and "Nintendo, sony"
- **THEN** the drop-down shows "All", "Nintendo", "psp" and "Sony", with "All" marked when no tag is selected

#### Scenario: No tags anywhere
- **WHEN** no panel's source has tags and the user taps the filter button
- **THEN** the drop-down shows only "All"

#### Scenario: Source without a panel
- **WHEN** a source with tag "Sega" was added in Settings but Refresh has not created its panel yet
- **THEN** "Sega" is not listed in the drop-down

### Requirement: Filter by a tag
Choosing a tag SHALL close the drop-down and show only the panels whose source has that tag, matching ignoring letter case, in their usual order. Choosing "All" SHALL remove the tag filter and show every panel.

#### Scenario: Choose a tag
- **WHEN** three panels exist, two tagged "Sony", and the user chooses "Sony"
- **THEN** only the two "Sony" panels are listed

#### Scenario: Choose All
- **WHEN** a tag is selected and the user chooses "All"
- **THEN** every panel is listed again

### Requirement: Active tag filter is visible
While a tag is selected, the filter button SHALL show its active style and a line above the panels SHALL name the selected tag. The filter button's accessibility label SHALL say which tag is applied. With "All" chosen, neither SHALL appear.

#### Scenario: Tag selected
- **WHEN** the user chooses "Sony"
- **THEN** the filter button shows its active style, the line "Tag: Sony" is shown above the panels, and the button is announced as filtered by "Sony"

### Requirement: Selected tag disappears
If the selected tag no longer belongs to any panel, the filter SHALL fall back to "All".

#### Scenario: Last tagged source deleted
- **WHEN** "Sega" is selected and the user deletes the only source tagged "Sega"
- **THEN** the Apps screen shows every remaining panel with no tag selected

#### Scenario: Tag edited away
- **WHEN** "Sega" is selected and the user removes "Sega" from the only source that had it
- **THEN** the Apps screen shows every panel with no tag selected

### Requirement: No matching apps
When panels exist but none passes the active filter, the Apps screen SHALL show a message saying no apps match the filter, instead of the message directing the user to Settings.

#### Scenario: Filter hides everything
- **WHEN** panels exist and the active filter leaves none of them shown
- **THEN** the screen shows the no-match message and no "Open Settings" button

### Requirement: Tag filter lifetime
The selected tag SHALL be kept across configuration changes such as rotation or theme change. A fresh launch of the app SHALL start with "All".

#### Scenario: Rotate with a tag selected
- **WHEN** "Sony" is selected and the user rotates the device
- **THEN** "Sony" is still selected and the same panels are listed

#### Scenario: Relaunch
- **WHEN** "Sony" is selected, the user closes the app and launches it again from the launcher
- **THEN** the Apps screen shows every panel with "All" chosen

### Requirement: Updates-only filter
Tapping the update counter SHALL turn on the updates filter, which shows only the panels marked "update available", in their usual order. Tapping the counter again SHALL turn the filter off and show the panels again. The counter SHALL be tappable at any count, including 0.

#### Scenario: Turn on
- **WHEN** four panels exist, two marked update available, and the user taps the counter
- **THEN** only those two panels are listed

#### Scenario: Turn off
- **WHEN** the updates filter is on and the user taps the counter
- **THEN** every panel allowed by the tag filter is listed again

#### Scenario: Not-checked and up-to-date panels hidden
- **WHEN** the updates filter is on
- **THEN** panels showing "up to date" or "not checked" are not listed

### Requirement: Updates filter is independent of the tag filter
The updates filter and the tag filter SHALL keep separate state. When both are on, only panels that have the selected tag and are marked "update available" SHALL be shown. Choosing a tag or "All" SHALL NOT change the updates filter, and toggling the updates filter SHALL NOT change the selected tag.

#### Scenario: Both filters on
- **WHEN** "Sony" is selected, the updates filter is on, and of three "Sony" panels one has an update
- **THEN** only that one panel is listed

#### Scenario: All keeps the updates filter
- **WHEN** the updates filter is on and the user chooses "All" in the tag menu
- **THEN** every panel with an update is listed and the counter still shows its active style

#### Scenario: Counter keeps the tag
- **WHEN** "Sony" is selected and the user turns the updates filter off
- **THEN** "Sony" is still selected and only "Sony" panels are listed

### Requirement: Updates filter at zero
When the updates filter is on and no shown panel has an update, the filter SHALL stay on and the Apps screen SHALL show the no-match message until the user turns the filter off.

#### Scenario: Last update downloaded
- **WHEN** the updates filter is on, one panel has an update, and its download completes
- **THEN** the counter shows 0 in its active style and the screen shows the no-match message

### Requirement: Updates filter lifetime
The updates filter SHALL be kept across configuration changes such as rotation or theme change. A fresh launch of the app SHALL start with the updates filter off.

#### Scenario: Rotate with the filter on
- **WHEN** the updates filter is on and the user rotates the device
- **THEN** the filter is still on and the same panels are listed

#### Scenario: Relaunch
- **WHEN** the updates filter is on, the user closes the app and launches it again from the launcher
- **THEN** the Apps screen shows every panel and the counter is not in its active style

### Requirement: Counter announced as a toggle
The counter SHALL be exposed to accessibility services as a toggle whose state is on while the updates filter is on. Its description SHALL still state the number of updates available.

#### Scenario: Screen reader
- **WHEN** a screen reader focuses the counter showing 2 with the filter off
- **THEN** it announces "2 updates available" and that the toggle is off

#### Scenario: State after tap
- **WHEN** the user taps the counter
- **THEN** the counter's toggle state is reported as on

### Requirement: Panels sorted by name
The Apps screen SHALL list its panels alphabetically by their source's Name, ignoring letter case. Panels whose Names are equal ignoring case SHALL be listed in the order their sources were added. This order is the panels' usual order, which the tag filter and the updates filter keep. A panel SHALL move to its new place when its source is renamed.

#### Scenario: Sorted by Name
- **WHEN** sources named "PPSSPP", "Azahar" and "Dolphin" were added in that order and have panels
- **THEN** the Apps screen lists the panels "Azahar", "Dolphin" and "PPSSPP", in that order

#### Scenario: Letter case ignored
- **WHEN** panels exist for sources named "dolphin", "Citra" and "Eden"
- **THEN** the panels are listed as "Citra", "dolphin" and "Eden"

#### Scenario: Equal names keep add order
- **WHEN** panels exist for two sources named "Turnip" and "turnip", added in that order
- **THEN** the "Turnip" panel is listed directly above the "turnip" panel

#### Scenario: Filters keep the order
- **WHEN** panels "Azahar", "Dolphin" and "PPSSPP" are tagged "Nintendo", "Nintendo" and "Sony", and the user chooses "Nintendo"
- **THEN** the panels "Azahar" and "Dolphin" are listed, in that order

#### Scenario: Renamed source moves its panel
- **WHEN** panels "Azahar", "Dolphin" and "PPSSPP" exist and the user renames "Azahar" to "RetroArch" in Settings, then returns to Apps
- **THEN** the panels are listed as "Dolphin", "PPSSPP" and "RetroArch", without tapping "Refresh"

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

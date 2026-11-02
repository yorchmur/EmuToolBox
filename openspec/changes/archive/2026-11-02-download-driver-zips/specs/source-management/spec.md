# Spec Delta

## MODIFIED Requirements

### Requirement: Optional tags field
The add and edit screens SHALL show an optional "Tags" text field below "Source". It SHALL explain that tags are separated by commas and that the tag "Drivers" allows ZIP downloads. An empty Tags field SHALL be allowed, and the Tags value SHALL NOT affect whether "Accept" is enabled.

#### Scenario: Save without tags
- **WHEN** the user fills Name and Source with valid values, leaves Tags empty, and taps "Accept"
- **THEN** the source is saved with no tags

#### Scenario: Tags alone do not enable Accept
- **WHEN** Tags has text and Name is empty
- **THEN** "Accept" is disabled

#### Scenario: Drivers hint
- **WHEN** the user opens the add or edit screen
- **THEN** the Tags field's supporting text says tags are separated by commas and that "Drivers" allows ZIP downloads

### Requirement: Same repository keeps release information
An edit that leaves the source pointing at the same repository SHALL keep its release information unchanged. This covers a Name change, a Tags change, and a Source change of letter case, trailing `/` or `.git` only. Release information means the latest release, its APK and ZIP assets, the failure reason, the previous version and any pending download.

#### Scenario: Rename keeps versions
- **WHEN** a source with previous version "v1.18" and new version "v1.19" is renamed
- **THEN** its panel still shows previous version "v1.18", new version "v1.19" and the update-available sign

#### Scenario: Tag edit keeps versions
- **WHEN** a source with previous version "v1.18" and new version "v1.19" has its tags changed
- **THEN** its panel still shows previous version "v1.18", new version "v1.19" and the update-available sign

#### Scenario: Case-only source change
- **WHEN** the Source "https://github.com/hrydgard/ppsspp" is edited to "https://github.com/HRYDGARD/PPSSPP.git"
- **THEN** the source is saved as "https://github.com/HRYDGARD/PPSSPP" and its release information is unchanged

# Proposal

## Why

EmuToolBox calls the GitHub API without signing in. GitHub allows anonymous callers 60 requests an hour per IP address, and every device behind the same public IP (home Wi-Fi, a carrier's shared address) draws from that budget. Each Refresh costs one request per source, or two on the stable 404 path, so a user with 20 sources can refresh about three times an hour before every panel shows "GitHub limit reached". Repeating a Refresh a few seconds later also downloads every release again, because the client keeps no HTTP cache.

## What Changes

- **Optional GitHub sign-in on Settings.** A "GitHub account" section at the top of Settings shows whether the user is signed in.
  - **Sign in** uses GitHub's device flow: the app shows a short code, the user copies it and approves it on github.com in their browser, and the app picks up the token on its own. No password is typed into the app.
  - The token is requested with no scopes. It can read public data only, which is all the app needs.
  - Signed in, checks are authenticated and GitHub's limit becomes 5,000 requests an hour for that user.
  - **Sign out** forgets the token on the device.
  - Signing in stays optional. Signed out, the app works exactly as today.
- **The token stays private.** It is encrypted with a key held in the Android Keystore, is never backed up, and is sent only to `api.github.com`.
- **A revoked or expired token signs the user out.** When GitHub rejects the token, the app forgets it and retries the request anonymously, so the check still runs.
- **HTTP cache for GitHub API responses.** Responses are kept on disk and reused as GitHub's cache headers allow. A Refresh repeated within GitHub's freshness window (60 seconds) is answered from the cache. Later ones ask GitHub whether the release changed, and an unchanged answer (`304 Not Modified`) does not count against the limit when signed in.
- **Builds without a client ID hide sign-in.** The device flow needs a GitHub OAuth App's client ID, supplied at build time. Without one, the section says sign-in is not set up in this build.

## Capabilities

### New Capabilities

- `github-account`: signing in to GitHub from Settings with the device flow, signing out, how the token is stored and used, and what happens when GitHub rejects it.

### Modified Capabilities

- `update-checking`: checks reuse cached GitHub answers.

## Impact

- **Build:** `app/build.gradle.kts` reads `github.clientId` from `local.properties`, the `GITHUB_CLIENT_ID` environment variable or `gradle.properties`, and exposes it as `BuildConfig.GITHUB_CLIENT_ID`.
- **Network:** `GitHubApi` gains `GET user`. A new `GitHubDeviceFlowApi` talks to `github.com/login/...`. `GitHubApi.okHttpClient` gains an optional disk cache and an `Authorization` interceptor. `proguard-rules.pro` keeps the new Retrofit interface.
- **Account:** new `data/account` package with `TokenStore` / `KeystoreTokenStore`, `GitHubCredentials` and `GitHubAuth` (device flow polling).
- **DI:** `NetworkModule` wires the cache, credentials and device-flow API. A new `AccountModule` binds the token store, replaced by an in-memory store in instrumented tests.
- **UI:** `SettingsScreen` / `SettingsViewModel` gain the account section and the sign-in dialog. New strings in `strings.xml`.
- **Docs:** README explains signing in and how to register the OAuth App for a build.
- **Tests:** new `GitHubAuthTest`, `GitHubCredentialsTest`, `GitHubApiClientTest` (auth header, 401 fallback, cache) and `SettingsViewModelTest`; `SettingsAccountTest` covers the account section and dialog; `KeystoreTokenStoreTest` covers the real token store on a device.
- **Out of scope:** revoking the token on GitHub at sign-out (that needs the OAuth App's client secret; users can revoke it at github.com/settings/applications); suggesting sign-in in the rate-limit reason on Apps; GraphQL batching; private repositories.

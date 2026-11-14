# Design

## Context

- **Client:** `NetworkModule` builds one `GitHubApi` from `GitHubApi.okHttpClient(userAgent)`. The client sets `Accept`, `X-GitHub-Api-Version` and `User-Agent`, has no cache and never sends `Authorization`.
- **Requests per Refresh:** one per source, two on the stable 404 path. `RefreshUseCase` stops calling GitHub once a rate limit is reported and marks the remaining sources rate limited.
- **Storage:** sources and panels live in Room. Backups are off (`allowBackup="false"`, `fullBackupContent="false"`, `dataExtractionRules`).
- **Settings screen:** `SettingsContent` is a stateless composable taking the source list and callbacks, which `SettingsScreenTest` drives directly.

## Goals / Non-Goals

**Goals:**
- Raise the limit to GitHub's authenticated 5,000 requests an hour without the app ever seeing a password.
- Keep every request the same as today for users who do not sign in.
- Cut repeated requests for unchanged releases, signed in or not.

**Non-Goals:**
- Private repositories, scopes, or any write access.
- Revoking the token on GitHub (needs the client secret, which an app cannot keep).

## Decisions

### 1. Device flow with a GitHub OAuth App, no scopes
The device flow (`POST github.com/login/device/code`, then polling `POST github.com/login/oauth/access_token`) needs only the client ID, which is public, so the APK holds no secret and needs no redirect URI or browser callback. A token with no scopes reads public data with the authenticated limit. OAuth App tokens do not expire, so there is no refresh-token handling.

*Alternatives considered:*
- **A personal access token field.** Simpler to build, but users must create and paste a token by hand. Rejected as the primary path.
- **A GitHub App user token.** Expires after 8 hours and needs refresh handling. No benefit for read-only public data.
- **Authorization code flow with a redirect.** Needs the client secret. Rejected.

### 2. Client ID supplied at build time
`github.clientId` is read from `local.properties`, then the `GITHUB_CLIENT_ID` environment variable, then `gradle.properties`, and exposed as `BuildConfig.GITHUB_CLIENT_ID`. The value must match `[A-Za-z0-9._-]*` so it cannot break the generated Java string; anything else fails the build. A blank value hides the Sign in button. Each fork registers its own OAuth App, with "Enable Device Flow" ticked.

### 3. Polling rules
- Wait `interval` seconds (GitHub's value, at least 1) before each poll.
- `authorization_pending`: keep polling.
- `slow_down`: use the `interval` in the response, or add 5 seconds if it has none.
- `expired_token`, or the summed waits passing `expires_in`: fail with "code expired". Counting waits instead of reading a clock keeps the loop testable with virtual time.
- `access_denied`: fail with "cancelled on GitHub".
- `device_flow_disabled`: fail with "sign-in turned off for this app".
- Network errors while polling are retried at the next interval, so a short drop does not lose the sign-in. The code's expiry still ends the loop.
- Any other error or status: fail with "unknown", carrying the HTTP status.

GitHub returns these errors with HTTP 200, but non-2xx bodies are parsed for `error` too.

After a token arrives, one `GET user` with that token reads the login to show. If it fails, the token is still saved and Settings says "Signed in to GitHub" without a name. If the Keystore cannot store the token, sign-in fails with "couldn't store the sign-in securely" rather than keeping a token that would be lost at the next launch.

### 4. Credentials holder breaks the dependency cycle
`GitHubAuth` needs `GitHubApi` (for `GET user`), and `GitHubApi`'s client needs the token. `GitHubCredentials` sits underneath both: it owns the in-memory token and login, loads them lazily from `TokenStore`, and exposes `account: StateFlow<GitHubAccount?>`. The interceptor and `GitHubAuth` both depend on it; neither depends on the other.

Loading decrypts with the Keystore, so `SettingsViewModel` triggers it on the IO dispatcher. The interceptor loads it on OkHttp's thread if a request comes first. Loading is synchronized and happens once.

### 5. Token storage: Keystore AES-GCM in private SharedPreferences
`KeystoreTokenStore` keeps an AES-256-GCM key in the Android Keystore (non-exportable) and stores the IV and ciphertext, Base64-encoded, in the private `github_account` preferences, with the login next to them. `androidx.security:security-crypto` is deprecated, and the direct Keystore code is about 40 lines. Any failure to decrypt (for example a key lost after a device restore) clears the stored values and reads as signed out.

### 6. Authorization interceptor
An application interceptor on the API client:
- Adds `Authorization: Bearer <token>` only when a token is held, the request has no `Authorization` header already, and the host is the API host (`api.github.com`, or the test server's).
- On `401` to a request it authorized, calls `credentials.invalidate(token)`, which clears the token only if it is still the current one (so a fresh sign-in racing the failure is kept), and retries once without the header.

It runs before OkHttp's cache, which therefore sees the final headers.

### 7. HTTP cache
A 10 MB `okhttp3.Cache` in `cacheDir/github-http`. OkHttp follows GitHub's `Cache-Control: max-age=60` and revalidates afterwards with `If-None-Match`. `403`/`429` rate-limit answers are not cacheable, so they are never replayed. The device-flow client has no cache.

**The token stays out of the cache files.** OkHttp writes the request headers that `Vary` names into each cache entry, and GitHub sends `Vary: Accept, Authorization, …`, so relying on `Vary` would store the bearer token on disk in plain text. Instead:
- A network interceptor (`CachePrivacyInterceptor`) removes `Authorization` from `Vary` before the cache sees the response.
- `GitHubCredentials` notifies listeners on every sign-in, sign-out and invalidation, and the client empties the cache then, so signed-in and anonymous answers never mix.
- An answer to a request whose `Authorization` differs from the current account's (an explicit header such as the `GET user` check, or a sign-in or sign-out while the request was in flight) gets `Cache-Control: no-store`.

### 8. Settings UI
`SettingsContent` gains an `account: AccountUiState` (sign-in available, still loading, the signed-in login or signed out; while loading the section shows neither state nor button, so a signed-in user never sees "Not signed in" for a moment) and a `signIn: SignInUiState` (`Idle`, `RequestingCode`, `Waiting(userCode, verificationUri)`, `Failed(reason)`), plus callbacks. The account section sits above the Add row. The dialog shows the code in large monospace text and a button that copies it and opens the verification page through the existing `UrlLauncher`. The sign-in job runs in `viewModelScope`, so it survives rotation and the trip to the browser; Cancel or leaving Settings cancels it.

## Risks / Trade-offs

- **Cached answers can be up to 60 seconds old.** That is GitHub's own freshness window, and the API serves the same staleness from its CDN.
- **The token is readable by anyone with root on the device.** It only grants public read access at the authenticated rate limit.
- **A fork without its own OAuth App cannot sign in.** The section says so, and the README explains the setup.

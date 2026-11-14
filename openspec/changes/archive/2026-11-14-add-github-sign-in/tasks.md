# Tasks

## 1. Build configuration

- [x] 1.1 In `app/build.gradle.kts`, read `github.clientId` from `local.properties`, then `GITHUB_CLIENT_ID`, then the `github.clientId` Gradle property, fail the build if it has characters outside `[A-Za-z0-9._-]`, and add `buildConfigField("String", "GITHUB_CLIENT_ID", …)`. Verify that `:app:compileDebugKotlin` succeeds with and without a value.

## 2. Network client

- [x] 2.1 Add `GET user` (explicit `Authorization` header) and `UserDto` to `GitHubApi`. Add `GitHubDeviceFlowApi` (`POST login/device/code`, `POST login/oauth/access_token`, form-encoded, `Accept: application/json`) with its DTOs, and keep it in `proguard-rules.pro`.
- [x] 2.2 Add `AuthInterceptor`: bearer token only for the API host and only when no `Authorization` header is set; on `401` to a request it authorized, invalidate that token and retry once without it. Give `GitHubApi.okHttpClient` optional `cache`, `credentials` and `authHost` parameters. Verify with `GitHubApiClientTest` (MockWebServer): header present when signed in, absent when signed out, explicit header untouched, `401` clears the token and retries anonymously.
- [x] 2.3 Verify the cache in `GitHubApiClientTest`: a `max-age=60` answer is reused without a request, a stale one is revalidated with `If-None-Match` and a `304` returns the cached release, and a `403` rate-limit answer is not reused.

## 3. Account

- [x] 3.1 Add `TokenStore`, `KeystoreTokenStore` (AES-256-GCM key in the Android Keystore, ciphertext in private preferences, cleared on decrypt failure) and `GitHubCredentials` (lazy synchronized load, `account` flow, `token()`, `save`, `signOut`, `invalidate(token)`). Verify with `GitHubCredentialsTest` using an in-memory store.
- [x] 3.2 Add `GitHubAuth.requestCode()` and `awaitApproval(code)` following the polling rules in the design, then read the login with `GET user`. Verify with `GitHubAuthTest` (MockWebServer, virtual time): approval after pending, `slow_down` interval, expiry by summed waits, `expired_token`, `access_denied`, `device_flow_disabled`, network error while polling retried, offline code request, login lookup failure still signs in, blank client ID reports not configured.
- [x] 3.3 Wire `NetworkModule` (cache in `cacheDir/github-http`, credentials, device-flow API, client ID) and a new `AccountModule` binding `KeystoreTokenStore`. Replace `AccountModule` with an in-memory store in `testing/TestModules.kt`.

## 4. Settings UI

- [x] 4.1 Add `AccountUiState`, `SignInUiState` and `startSignIn()` / `closeSignIn()` / `signOut()` to `SettingsViewModel`, loading credentials on the IO dispatcher. Verify with `SettingsViewModelTest`.
- [x] 4.2 Add the account section and sign-in dialog to `SettingsContent`, with strings. Verify with `SettingsAccountTest` cases for signed out, signed in, not set up, the code dialog with copy-and-open, and a failure reason.

## 5. Docs and checks

- [x] 5.1 Update the README: signing in, the limits, and registering the OAuth App for a build.
- [x] 5.2 Run `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleRelease` (R8) and the instrumented suite on a device.

# ShipWing architecture

[Product behavior](PRODUCT.md) defines the user-visible rules. Use capability-first packages. Keep each screen and its contract together, with shared code in the capability that owns it. Reserve platform for cross-cutting infrastructure.

## Screen boundaries

- A stateless Compose Screen renders immutable UiState and sends typed Actions. Its Route obtains the ViewModel, collects with collectAsStateWithLifecycle, handles navigation and native effects, and returns typed results.
- Each ViewModel exposes one read-only StateFlow, optional effects and one synchronous onAction. Update state atomically. Keep feedback in state until acknowledged. Use SavedStateHandle for arguments, viewModelScope for screen work and explicit retry for failed observations.
- Keep Android UI, navigation, storage and transport out of ViewModels. Use repositories directly for simple reads or writes. A use case owns multi-step intentions and policy. Activities, receivers and workers forward platform events.
- Use UiText and English and Slovak resources for display copy. Keep diagnostic context separate. Render failures with the shared error UI and bind details to the originating error.

## Dependencies and failure handling

- Constructor-inject at the Koin composition root. Use interfaces for replaceable adapters and meaningful test boundaries. Keep in-process workflows concrete. Inject java.time.Clock, DispatchersProvider and the application scope. Cancel the scope when replacing the graph.
- Repositories return domain models via suspend AppResult or Flow of AppResult. Map vendor DTOs, Room entities and expected failures at the boundary. Keep serialization and mappings with their models. Normalize missing vendor arrays. Use kotlinx.serialization for application-owned JSON.
- Guard invalid inputs explicitly. Use stable AppError codes, preserve safe causes and rethrow cancellation. Keep one operation in each try block. Name complex conditions and limit non-Compose control flow to two nested levels.
- Import the AppLogger singleton as l. Write literal messages to the ShipWing Logcat tag and pass exceptions and objects separately for safe summaries. Use recordFailure to save redacted failure details. Allow verbose, debug, info, warning and error in debuggable builds. Release builds allow only warning and error. AppDiagnostics buffers and stores redacted handled failures. Ordinary logs stay out of diagnostic history. Map Java, SQLCipher, Koin and WorkManager to the same logger. Discard external message text and keep only the source, severity and safe exception details. Disable native database logs and HTTP body logging. Allow only known operations and reason codes in diagnostics. WorkManager 2.12 initializes logging before applying its configuration, so set its restricted logger at startup and recheck this on upgrades.
- Record each handled failure once. Report secondary cleanup and delivery failures independently of an already committed result. Persist only validated context, allowlisted Google codes, cause type and one source location. Never persist raw messages, server bodies, identifiers of people, secrets or traces.
- Use Retrofit and the authorized Play client, validate both grants and clear rejected tokens on HTTP 401. Keep retry user-driven. Handle missing successful bodies explicitly. Background jobs wait for the next scheduled run.

## Storage and privacy

- One SQLCipher Room database owns local state. Run blocking work off the main thread. Use transactions, uniqueness and conditional writes before process locks. Export only the current schema. During development increment its version and recreate on version changes or explicit Room identity mismatch. Other startup failures preserve storage and allow a fresh graph.
- DataStore holds only bootstrap data. Generate a random 256-bit passphrase only when both database and encrypted passphrase are absent. Decrypt per SQLCipher connection, clear temporary and shared password buffers after keying, and keep SQL, arguments and raw exceptions out of logs.
- AndroidEncryptionKeyProvider owns separate non-exportable keys. DataEncryption owns versioned AES-256-GCM payloads with fresh nonces. Fail closed if existing data loses a key. Encrypt service-account material and Google email before persistence. Replace older Google credentials conditionally to avoid overwriting a reconnect.
- StoredApkFileStore owns typed file keys, authenticated metadata, digests, atomic writes and cleanup. Stream authenticated APKs without plaintext files. Publish only complete encrypted sets to Room. Clean up orphaned files on failure or cancellation. Recheck ID, file IDs and expiry atomically before deleting expired files.
- PrivacySession serializes startup, lifecycle callbacks and authenticated changes with one mutex. Restore settings and consume the persisted background time once. Only a recent valid timestamp allows a locked profile to resume without authentication.
- Account removal revokes access and stops work before one transaction collects file keys and deletes account rows. Delete files after commit. Ignore late installation results for removed accounts inside the history transaction.
- Stop diagnostics before erase-all. Clear downloads, Room, passphrase, keys and buffered diagnostics. Restart recording on failure. Prune at startup, on write and periodically.

## App workflows

- Fetch metadata and device versions before the refresh transaction. Merge packages and builds, retain discovery and compatibility information, update the baseline and enqueue new notification deliveries together. Drain serially, recheck eligibility and acknowledge independently using stable notification IDs.
- The overview, details and notifications share lane selection. InstalledAppsRepository reconciles distinct packages for the overview and one package across accounts after a change. Icons come from PackageManager.
- ManageStoreAppUseCase owns per-app operations beyond screen lifetime. PrepareBuildForInstallationUseCase resolves compatible sets, prompts for cellular use and waits for committed downloads. Reuse requires matching build ID and selection policy. Never mix signing keys or protected and unprotected APKs.
- PackageInstallationQueue checks current versions and verification before package changes. Release the queue while waiting for downgrade consent. Recheck on approval and hold one slot through uninstall and install. Record outcomes and reconcile even after partial failure.
- Use an explicit non-exported installer receiver, random operation keys and foreground confirmation. Only the matching success broadcast or exact successful session completes installation. Unregister callbacks and abandon incomplete sessions on every exit.

## Checks

Keep [JVM tests](app/src/test/README.md) and [device tests](app/src/androidTest/README.md) deterministic. ArchUnit and Kotlin metadata inspect compiled contracts only in JVM tests. Use type and callable references for concrete symbols. Verify screen dependencies against the isolated Android graph. Keep live Play scenarios opt-in.

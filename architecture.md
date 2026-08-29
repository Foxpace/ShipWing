# ShipWing Architecture

ShipWing is a single-activity Android app using Kotlin, Jetpack Compose, AndroidX ViewModel, MVI, repositories, coroutines, `Flow`, Retrofit, Room, and SQLCipher.

## Dependency flow

```text
Compose UI -> ViewModel -> use case (when useful) -> repository
                                                       |
                                             local, remote, or platform adapter
```

- UI code may depend on its screen contract and feature-owned models.
- ViewModels own the response to user actions. They call focused use cases for multi-step intentions and repositories for direct reads and writes, then reduce the result into state or a native UI effect.
- Feature models, repository contracts, and use cases must not depend on Compose, Android UI, ViewModels, Retrofit, Room, or concrete adapters.
- Storage, vendor, transfer, delivery, and platform adapters may depend on network, database, and Android APIs.
- Repositories expose domain models, never DTOs, entities, Retrofit responses, or storage details.
- Feature behavior and adapters must never depend on screen UI.

ViewModels may call repositories directly for small operations. Add a use case when work combines repositories, contains reusable business policy, or would otherwise put domain logic in the ViewModel. Do not add pass-through use cases solely to satisfy a diagram.

### Workflow ownership

Repositories own data access and source-of-truth coordination. They must not become the home for an entire user or system workflow merely because the workflow reads or writes repository data.

- Put workflows that coordinate multiple domain owners, such as install/uninstall, notification processing, account connection, and account removal, in focused use cases. A repository may own an APK-set download when it is the single source-of-truth operation for downloaded APK sets.
- Name each use case after the goal it completes. A reader should be able to follow the workflow from the use-case names without opening a large repository implementation.
- Keep platform operations behind narrow injected interfaces. Use cases coordinate those operations and repositories without depending on Android callbacks or transport types.
- Model lifecycle and platform inputs as explicit typed events. Activities, workers, receivers, and notification entry points translate callbacks into those events and dispatch them to the owning use case.
- Keep small repository reads, writes, and settings updates direct. Do not replace them with pass-through use cases.

### Seam policy

Interfaces are reserved for meaningful replacement points. Keep an interface when production has different adapters, when it isolates a third-party or Android platform dependency, or when a local fake has meaningfully different execution behavior. Room and Retrofit declarations remain interfaces because their implementations are generated adapters.

- Do not create an interface solely to rename one concrete class or to expose the private steps of a workflow.
- Keep single in-process implementations concrete. Inject their actual class when construction still needs to be controlled.
- Put test-only variation behind an existing repository, platform port, or function parameter. A test fake alone does not justify a shallow workflow interface.
- Bind interfaces to production adapters at the composition root. Bind concrete use cases and internal collaborators by their concrete type.
- Run the deletion test before adding an interface. If deleting it only changes the injected type name, the seam has no useful depth.

### Controlled infrastructure seams

Android framework objects, Room, Retrofit, clocks, dispatchers, and application-lifetime coroutine scopes enter the code at the application composition root or a platform entry point.

- Inject `Clock` and `DispatchersProvider`; production code outside the composition root must not call `Clock.systemUTC()`, `System.currentTimeMillis()`, or global dispatchers directly.
- The `Application` owns the application-lifetime coroutine scope and cancels it when the dependency graph is replaced. A use case may receive that scope only when its work must outlive a screen.
- ViewModels own screen jobs through `viewModelScope`. Activities and routes own callback collection through their lifecycle scope.
- Room DAOs and Retrofit services are generated adapters. Keep them behind repositories or focused remote data sources instead of passing them into ViewModels or use cases.
- Android operations that business behavior must replace in a test use a narrow platform port. Android-only rendering and callback forwarding may remain in an Activity, route, worker, or receiver.

### ViewModel ownership

The ViewModel is the screen's orchestration owner. `onAction` translates a user action into repository or use-case calls and reduces their results into the screen's one state stream.

- Repositories do not interpret UI actions and do not emit navigation or confirmation decisions.
- Use cases are named after a user intention, such as installing a downloaded build. Their public methods use domain commands such as `install` and `installOlderBuild`, not queue implementation terms such as `enqueue`.
- Effects request navigation, a platform picker, authentication, or another native UI operation. The route executes those effects and returns the platform result as a typed action. User feedback is state, not an effect.
- A ViewModel may start a long-lived operation through a use case. Queueing, concurrency limits, and callback adaptation stay hidden behind that use case or its platform adapter.

## Package structure

Use capability-first packages under `com.tomasrepcik.shipwing`:

```text
app/
  navigation/
accounts/
  manage/
  onboarding/
  google/
  storage/
storeapps/
  browse/
  details/
  build/
  refresh/
  googleplay/
  storage/
downloads/
  transfer/
  verification/
  installation/
  storage/
history/
  storage/
notifications/
  storage/
settings/
  storage/
platform/
  database/
  design/
  network/
  security/
testing/              test source sets only
```

The top-level packages name ShipWing capabilities. Keep models, repository contracts, use cases, and a capability's only screen at that capability root. A capability with several screens uses screen names such as `accounts/manage`, `storeapps/browse`, `storeapps/details`, and `storeapps/build`. Named non-screen workflows may use their own package when they form a cohesive implementation cluster, such as `storeapps/refresh`.

Create a child package only for a named user capability, external system, persistence mechanism, or at least three closely related files. Do not create packages named `feature`, `data`, `domain`, `presentation`, `repository`, `usecase`, `model`, or `components`. Cross-feature use does not make a type platform-owned; keep it with the capability whose language and rules it represents. Reserve `platform` for code with no capability owner.

Treat more than 12 direct production Kotlin files in one package as a review trigger. Split only when the files already share a domain name and reason to change. A smaller package may still deserve a child package when it contains a clear capability cluster. Do not split a cohesive screen or capability merely to equalize file counts.

Files and packages follow one reason to change:

- Do not create catch-all files such as `Models.kt`, `Utils.kt`, or a feature file containing interfaces, models, policy, and implementation together.
- Group a small set of closely related models in one file. Separate account, appearance, notification, storage, and other cross-cutting concerns even when all are shared.
- Put every non-private state, result, DTO, entity update, or repository contract value in an independent model or contract file. Keep its factories, conversions, parsing, and serialization beside that model. Workflow, repository implementation, adapter, service, DAO, use-case, and ViewModel files must not declare these models.
- Keep tiny private values inside an implementation when they only carry callbacks or intermediate steps and no caller can name them. Do not widen their visibility solely to move them into another file.
- Put an interface and its implementation in separate files when callers can depend on the interface without the implementation.
- Extract code to a new file or module when it has its own vocabulary, policy, dependencies, or tests. File size alone is not the deciding factor.

## Unified result and error contract

All expected outcomes crossing adapter, repository, use-case, or ViewModel seams use the shared `AppResult<T>` from `platform`:

```kotlin
sealed class AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>()
    data class Failure(val error: AppError) : AppResult<Nothing>()
}

data class AppError(
    val code: AppErrorCode,
    val diagnosticMessage: String,
    val cause: Throwable? = null,
    val context: Map<String, String> = emptyMap(),
    val isRetryable: Boolean = false,
)

enum class AppErrorCode {
    NETWORK,
    TIMEOUT,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    VALIDATION,
    CONFLICT,
    STORAGE,
    UNKNOWN,
}
```

- Do not introduce feature-specific `Result`, `Resource`, `Outcome`, or error wrappers.
- Do not use Kotlin `Result` as an architectural boundary.
- Branch on stable `code` values rather than parsing messages.
- `diagnosticMessage`, `cause`, and `context` are diagnostic and must not be displayed directly.
- Diagnostic context must never contain credentials, tokens, personal data, or request/response bodies.
- Translate expected infrastructure failures at the data/repository boundary and preserve safe causes.
- Do not define custom exception classes merely to carry an expected failure between application methods. Return `AppResult.Failure` and retain the original platform or library exception as `AppError.cause` when safe.
- Validate input and persisted data with explicit guard statements that return `AppResult.Failure(AppError)`. Do not use `require` or `requireNotNull`.
- Limit `try` blocks to the smallest operation whose exception is being translated. Keep unrelated preparation and result handling outside the block so the mapped failure stays precise.
- Programming defects may throw. Always rethrow `CancellationException`.

## Screen MVI contract

Every stateful screen defines immutable state and typed actions. Add one-time effects only for navigation or native UI work that cannot be represented as state:

```kotlin
data class ExampleUiState(
    val isLoading: Boolean = false,
    val items: List<ItemUiModel> = emptyList(),
    val error: AppError? = null,
    val userMessage: UiText? = null,
    val notice: UiText? = null,
)

sealed interface ExampleAction {
    data object Started : ExampleAction
    data object RetryClicked : ExampleAction
    data object NoticeShown : ExampleAction
    data class ItemClicked(val id: String) : ExampleAction
}

sealed interface ExampleEffect {
    data class NavigateToDetail(val id: String) : ExampleEffect
}
```

- `UiState` contains all durable render state.
- `Action` describes user input or lifecycle facts. Prefer `RetryClicked` over `LoadData`.
- `Effect` is only for navigation and external system actions.
- Transient feedback is written to `UiState.notice`. The route displays it and sends `NoticeShown` so the ViewModel clears it. This keeps caller-visible feedback observable and restorable without using a side channel.
- Events that must survive recreation belong in state.
- Keep diagnostic errors separate from stable user-facing messages.
- Represent stable messages from ViewModels as `UiText` resource references and resolve them at the Compose or Android boundary. Do not inject `Context` into a ViewModel to read strings.
- Name actions after the exact input or fact, such as `ServiceAccountJsonChanged` or `GoogleAuthorizationSucceeded`. Avoid ambiguous names such as `JsonChanged`, `Content`, `Request`, or `LoadData`.
- Name effects after the system callback or destination they request, such as `OpenServiceAccountFilePicker` or `NavigateToDownloads`. The name must say which external system action the route performs.

## One state per ViewModel

Each ViewModel exposes exactly one immutable state stream and one optional effect stream:

```kotlin
private val _state = MutableStateFlow(ExampleUiState())
val state: StateFlow<ExampleUiState> = _state.asStateFlow()

private val _effects = Channel<ExampleEffect>(Channel.BUFFERED)
val effects: Flow<ExampleEffect> = _effects.receiveAsFlow()

fun onAction(action: ExampleAction) { /* handle all actions */ }
```

- `onAction` is the single public entry point for screen actions.
- Update immutable state atomically with `_state.update { it.copy(...) }`.
- Never expose mutable flows, mutable collections, or separate state flows for individual screen fields.
- Exhaustively handle `AppResult.Success` and `AppResult.Failure`.
- Start work in `viewModelScope` and handle duplicate work and cancellation intentionally.
- Do not hold `Context`, `Activity`, `View`, `NavController`, or Composable lambdas.
- Use `SavedStateHandle` for navigation arguments and small restorable UI state, not persistent application data.
- Do not introduce a generic base MVI ViewModel.

## Unidirectional data flow

```text
UiState -> Compose renders -> user/system Action -> ViewModel
    ^                                             |
    |                                             v
repository Flow/result <- feature work <- state update
```

Compose renders state and sends actions. ViewModels coordinate work and reduce results into new state. Repositories own data access and emit domain values back toward the ViewModel.

All static user-facing copy belongs in Android string resources. The default resources are English, `values-sk` contains Slovak, and `locales_config.xml` declares both supported locales. Protocol values, persistence keys, diagnostics, and remote metadata are not display copy and must not be moved into resources.

## Compose boundaries

Split each stateful destination into:

- `Route`: obtains the ViewModel, collects state/effects, and connects navigation.
- `Screen`: stateless UI accepting `UiState`, `(Action) -> Unit`, and plain navigation-independent parameters.

Use `collectAsStateWithLifecycle()`. Never pass ViewModels into reusable child Composables. Navigation callbacks stay at the route/app boundary. Use `remember` only for ephemeral UI details. Provide previews for meaningful loading, empty, content, and error states.

Keep screen functions readable without hiding meaning behind generic `Content` functions:

- Render failures with the shared `ErrorScreen`, passing `AppError` as its only error model. The screen maps the error code to safe user-facing text. Keep successful no-content states in `EmptyState`.
- Give loading, empty, error, and populated states their own named Composables when their layouts or behavior differ.
- Keep reusable or independently meaningful UI elements such as cards, filters, and form sections in the owning screen package.
- Keep tiny single-use layout fragments near the screen. Do not create a Composable solely to reduce line count.
- Remove parameters that a Composable does not use. Split route wiring, screen layout, and feature components before suppressing complexity or parameter-count rules.

## Repositories

Repository contracts live at the owning capability root. Put an implementation there unless it belongs to a named adapter package such as `storage`, `google`, `googleplay`, `transfer`, or `delivery`. A repository contract is an interface only when it passes the seam policy. A feature-private repository with one in-process implementation may be a concrete class.

```kotlin
interface ShipmentRepository {
    fun observeShipments(): Flow<AppResult<List<Shipment>>>
    suspend fun refreshShipments(): AppResult<Unit>
    suspend fun shipment(id: ShipmentId): AppResult<Shipment?>
}
```

- Repositories are the source of truth for their data area.
- Use `Flow<AppResult<T>>` for observable data and `suspend` functions returning `AppResult<T>` for one-shot work.
- Keep source-of-truth coordination inside implementations. Do not persist transient commands, queued work, or partially downloaded APK files as domain data.
- Make data provenance explicit whenever a method coordinates more than one source. Prefix persisted, file-system, DataStore, Room, or device reads with `local`; prefix API and transport values with `remote`; and suffix entities or update payloads immediately headed to persistence with `ToWrite`.
- Avoid unqualified boundary names such as `result`, `response`, `existing`, `stored`, `saved`, `data`, or `items` when the source or destination affects how the code is understood. Pure calculations and single-source methods do not need artificial `local` or `remote` prefixes.
- Map DTOs/entities to domain models at the data boundary.
- Keep mapping and creation helpers in the independent model file for the DTO or entity they convert. Use one cohesive DTO set for each remote API surface. Add a separate mapper or factory file only when it combines multiple representations and has independent rules or dependencies. Do not bury mapping in repository workflow methods.
- Expected operational Flow failures emit `AppResult.Failure` rather than terminating the stream.
- ViewModels must not access Retrofit services, DAOs, settings storage, or files directly.
- Inject dispatchers for blocking work and make functions main-safe.

## HTTP

Retrofit is required for all Google API communication.

- Define Retrofit services and DTOs in the owning external-system package, such as `accounts/google` or `storeapps/googleplay`. APK transfer code belongs in `downloads/transfer`.
- Use `suspend` service functions and map transport/HTTP/parsing failures in remote data sources or repositories.
- Keep account authorization in an injected authentication component or interceptor; never hard-code credentials or use global mutable tokens.
- Attach access tokens at the HTTP client or interceptor seam. Individual remote data-source methods must not repeat token lookup and `Bearer` header construction.
- Account-bound Google Play calls use the authorized client seam. The one-time Google user-info exchange accepts the freshly issued OAuth token at its Retrofit adapter because an `AccountId` does not exist yet.
- Configure timeouts and retry policy centrally. ShipWing disables OkHttp's transparent connection retry; a failed request becomes visible state and another attempt starts only from an explicit user action.
- Never log authorization headers, tokens, service-account keys, response bodies, or sensitive query data.
- Map failures into `AppError` while retaining safe status/cause information.
- Tests must use deterministic fakes and never call live Google APIs.

## Room, SQLCipher, and encryption

Room backed by SQLCipher is the required local database for accounts, app/release metadata, favorites, settings, notification state, downloads, and installation history.

- Define Room entities and DAOs in the owning capability's `storage` package; never expose entities outside its storage adapter.
- Initialize one application-scoped `RoomDatabase` at the composition root.
- Use DAO `suspend` functions, observable `Flow` queries, and `@Transaction` for atomic changes.
- Keep database work off the main thread and never enable main-thread queries.
- Export and commit only the current Room schema. Increase the schema version when it changes, remove the previous schema export, and let Room destructively recreate the database on upgrade or downgrade.
- Do not write migration objects, compatibility entities, legacy codecs, or migration-only tests. ShipWing does not preserve local data across schema versions during active development.
- Use current `net.zetetic:sqlcipher-android` Room integration through `SupportOpenHelperFactory`.
- Load SQLCipher before opening Room and disable sensitive SQLCipher logging.
- Do not introduce raw SQLite, ObjectBox, or another database without an explicit architecture decision.

### SQLCipher passphrase

- Generate a cryptographically random 256-bit database passphrase on first use.
- Ask the shared encryption-key provider for the database-passphrase key; feature and persistence code never creates or looks up Keystore aliases directly.
- Encrypt the passphrase through `DataEncryption` and store only its versioned encrypted payload outside the database.
- Decrypt it only while opening Room, pass mutable bytes to SQLCipher, and clear them afterward where practical.
- Never hard-code, derive from device identifiers, log, back up, or synchronize the passphrase.

### Credentials

Android Keystore stores cryptographic keys, not arbitrary passwords or credentials.

- Ask the shared encryption-key provider for the account-credential key.
- Encrypt OAuth tokens, service-account material, and other secrets through `DataEncryption` at the DAO/repository persistence boundary before saving ciphertext in SQLCipher.
- Do not add credential-specific ciphers, encrypted-store wrappers, envelope codecs, or key lookup logic.
- Keep decrypted secrets in memory only as long as needed and clear mutable buffers where practical.

### Shared encryption boundary

- `AndroidEncryptionKeyProvider` is the single production source for purpose-scoped, non-exportable AES-256 keys. Purpose separation does not permit a second key-management implementation.
- `DataEncryption` is the single implementation of AES-256-GCM encryption and decryption for database passphrases, account credentials, and stored APK files.
- Encryption requires an existing purpose-scoped key. The owning store may create that key only before its first encrypted value or file exists.
- All encrypted values and streams use the same versioned payload header, fresh random nonce, authenticated-data handling, and failure mapping.
- DataStore, Room repositories/DAOs, and file stores own only persistence and serialization. They delegate cryptography and key lifecycle to `platform/security`.
- Missing or invalidated keys fail closed with `AppErrorCode.STORAGE`; never silently recreate a key over existing encrypted data.

### Representation and serialization

- A model that is persisted or transported as JSON owns its schema and encode/decode behavior in the same file. Do not create a wrapper model solely to serialize one field of an existing DTO or entity.
- Use `kotlinx.serialization`; annotate application-owned JSON models with `@Serializable`. Do not hand-build or parse `JSONObject` payloads in repositories.
- Keep vendor DTO serialization in the owning external-system package and stored-record serialization in the owning `storage` package. Feature models must not depend on Retrofit, Room, or Android APIs.
- Use `copy` for straightforward immutable data-class updates. Add a named transformation only when it enforces a rule or derives more than a field replacement.

### Stored APK files

- Encrypt cached APKs and other binaries through `DataEncryption` in app-private storage.
- Use the shared encrypted-payload format and a fresh nonce per file.
- Authenticate account ID, package name, version code, and expected digest as associated data.
- Stream decryption directly into verification and PackageInstaller without plaintext temporary files.
- Treat tag, digest, or metadata mismatch as corruption and delete the stored APK file.
- Address stored APK files through a typed stable key, not a caller-supplied file name. The storage module derives the file location and authenticated metadata from the key.
- Use `StoredApkFileKey` and its UUID-backed ID. Return `StoredApkFile` metadata from key-based writes and keep decrypted stream lifetime inside a key-based read operation.
- `StoredApkFileStore` owns file addressing, atomic writes, digests, and cleanup. It does not implement encryption, payload headers, or key wrapping.

### Download state

Room stores only downloaded APK sets whose complete encrypted APK files exist. It never stores queued, downloading, or failed placeholder rows.

- Derive `Downloaded` from a downloaded APK set row whose stored APK file IDs point to a complete encrypted APK set.
- Derive `Available` and remote compatibility from refreshed store app metadata.
- Keep `Queued`, `Downloading`, progress, and transient failure state in the application-scoped download operation while the process is alive.
- Publish one merged download stream to the Downloads ViewModel. The stream combines active in-memory operations with downloaded APK set rows from Room.
- Write the downloaded APK set row only after every APK file has downloaded and encrypted storage has committed successfully.
- On cancellation or failure, delete partial encrypted APK files and leave no download row behind.
- Process death may cancel transient downloads. A later user action starts a new download from stored build metadata.

Account removal deletes its records and files. Erase-all closes/deletes Room, encrypted files, the encrypted passphrase, and all purpose-scoped Keystore keys through the shared provider.

### Notification settings

- Represent every track rule as `NotificationStatus.ENABLED` or `NotificationStatus.DISABLED`; do not carry notification policy as unlabelled booleans through model, repository, or action boundaries.
- Represent application behavior as `NotificationOverride.INHERIT_GLOBAL` or `NotificationOverride.CUSTOM`.
- Compose switches may translate their platform Boolean at the UI boundary, but persistence stores enum names and notification policy consumes enum values.
- Testing-track rules default to enabled and production defaults to disabled. Do not retain a combined testing flag or fallback migration path.

## Dependency injection and models

- Constructor-inject ViewModels, repositories, data sources, use cases, dispatchers, HTTP authentication, and the shared encryption boundary.
- Apply the seam policy instead of introducing an interface for every injected class. Wire interfaces and concrete collaborators at the application composition root.
- Do not use service locators or static singleton access.
- Keep DTOs in external-system packages, entities in capability `storage` packages, feature models at their capability root, and display-specific models with their screen.

## Loading, errors, and concurrency

- Represent loading, empty, content, and recoverable errors explicitly in `UiState`.
- Preserve useful content during refresh when possible.
- Preserve `AppError` only when needed for diagnostics or retry decisions and keep user text separate.
- Map `AppError.code` to stable user-facing messages; never show raw exceptions.
- Ensure repeated actions cannot start unintended duplicate jobs.
- Prefer database uniqueness, transactions, queue ownership, and idempotent operations over process-local mutexes. Add a mutex only when the invariant cannot be enforced by the owning persistence or queue module, and document that invariant beside the lock.
- Let structured concurrency propagate cancellation and collect long-lived repository streams once per lifecycle.
- A completed or failed observation job must be restartable through an explicit retry action. The ViewModel cancels any previous job before starting the replacement.

### Ownership and user control

- The module that starts concurrent work owns its jobs, limits, and cleanup. Callers see domain actions and state, not coroutine jobs, channels, semaphores, or queue commands.
- User cancellation stops the selected operation and removes its transient state and partial files. Lifecycle cancellation stops screen work. Application-lifetime work continues only when the product requires it.
- Download concurrency is capped inside the download module. The UI does not maintain a download queue and Room does not persist one.
- Android permits one package installation at a time, so the installation use case owns its in-memory ordering. Public methods remain direct user actions such as `install` and `installOlderBuild`.
- HTTP calls are not retried automatically. ShipWing surfaces the failure, preserves safe diagnostic context, and waits for the user to repeat the relevant action.
- Periodic metadata refresh also completes without asking WorkManager for an immediate retry. Its next scheduled run is the only automatic later attempt.

### Atomic workflows and secondary failures

- A workflow must not publish partially committed domain state. Group related Room writes in one transaction and expose the result only after the transaction commits.
- For files plus Room, write temporary APK files, finalize the complete APK set, then commit the downloaded APK set row. On failure or cancellation, remove every partial or unreferenced APK file.
- Operations spanning Android or a remote system cannot share a Room transaction. Define the order, recovery behavior, and safe retry rule in the owning use case. Do not imply rollback where the platform cannot provide it.
- Treat notification publication, diagnostic recording, and cleanup after a committed primary operation as explicit secondary operations. Return a failure when the user can retry the whole action safely. Otherwise record a redacted diagnostic issue and schedule or permit cleanup without reversing the committed primary result.
- `AppDiagnostics` keeps a bounded in-memory list of redacted issues that the app can inspect. It never stores credentials, tokens, personal data, response bodies, or raw exception messages.
- Account removal revokes Google authorization, cancels active account downloads, and deletes every account-owned Room row in one transaction. Encrypted APK file deletion runs after the transaction and records any cleanup failure as a secondary diagnostic issue.
- Google revocation and active-download cancellation are idempotent prerequisites to the local removal transaction. A failure stops the remaining steps, leaves the local account available for an explicit retry, and never publishes a partially deleted Room account.

## APK-set installation checks

ShipWing must prove that a downloaded APK set is safe and installable before it asks Android to mutate installed packages. Name each check after the fact it establishes.

- The package identity check establishes that every APK belongs to the requested package and version and supports the device Android version.
- The split completeness check establishes that there is one base APK, required splits exist, duplicate splits are absent, the selected ABI is supported, and excluded delivery models are absent.
- The signing compatibility check establishes that all APKs share signers, match Google's expected certificate when supplied, and can update the installed package.
- `DownloadedApkSetVerifier.verifyInstallable` inspects encrypted APK files, builds `ApkSetVerificationInput` with the expected downloaded set and inspected APK metadata, runs the checks in the documented order, and returns the first `AppError`.
- The checks are private variation inside the verifier unless another caller needs to supply a meaningfully different check set. Do not expose a strategy interface only for isolated tests.

## Android entry points

`Activity`, `Application`, `Worker`, and `BroadcastReceiver` classes are platform adapters and composition entry points. They may inject the dependencies needed to receive biometric, notification, lifecycle, and work callbacks, but they do not implement those workflows.

- Keep `MainActivity` responsible for window/Compose hosting and forwarding platform events. Move startup, privacy-session state, and lifecycle decisions into an activity-owned state holder or ViewModel.
- Put biometric policy, privacy-lock coordination, notification target parsing, and background-work scheduling in focused collaborators or use cases.
- Entry points translate Android callback data into typed application events, invoke the collaborator, and render or forward the returned state.
- Do not keep business state machines, persistence coordination, or notification/install implementations in an Activity or receiver.

### Application privacy session

`PrivacySession` is an application-scoped Koin singleton backed by the application coroutine scope. It owns privacy-lock startup restoration, the persisted background timestamp, the ten-minute timeout, lifecycle event ordering, lock transitions, settings observation, and failure handling.

`MainActivity` forwards lifecycle and authentication facts through `MainViewModel` without reading the clock. `MainViewModel` maps the shared session state into `MainUiState`. `SettingsViewModel` requests authentication and submits the authenticated setting change to the same session. Recreating either ViewModel must not restart or reset the session.

## Bootstrap data outside Room

Room remains the source of truth for application settings and feature data. Use DataStore for the small bootstrap records that must live outside the encrypted database, such as the encrypted SQLCipher passphrase. Keep these records typed and expose them through an injected store. Never use DataStore as a second source of truth for settings already owned by Room.

## Testing requirements

- ViewModel tests cover actions, state transitions, effects, success, and representative error codes.
- Repository tests cover mapping, source-of-truth behavior, refresh, Retrofit errors, and failure mapping.
- Use-case tests cover business rules.
- Persistence/security tests cover encrypted database creation/opening, wrong-key rejection, destructive schema reset, credential/binary round-trips, tamper detection, key invalidation, cleanup, account deletion, and erase-all.
- Prefer hand-written fakes and coroutine test dispatchers.
- Add Compose UI tests for important flows and semantics.
- Never use production sleeps or timing assumptions.
- Test through the same caller-visible interface used by production. Assert returned results, state, effects, persisted records, files, or platform requests.
- Do not make internal call order the only assertion. A fake may expose recorded input when that input is an observable platform or repository request, but tests must still assert the caller-visible outcome.
- A test must replace clocks, dispatchers, Android ports, repositories, and remote adapters without reconstructing production internals.

## Naming and files

For a screen named `Shipments`, use:

- `ShipmentsContract.kt`: `ShipmentsUiState`, `ShipmentsAction`, `ShipmentsEffect`
- `ShipmentsViewModel.kt`: state ownership and action handling
- `ShipmentsRoute.kt`: lifecycle, effects, and navigation integration
- `ShipmentsScreen.kt`: stateless UI and previews

Name repository implementations by behavior, such as `OfflineFirstShipmentRepository`. Avoid vague names such as `Manager`, `Helper`, `Utils`, and `Impl`.

Names must state the domain action or constraint they represent. Avoid generic members such as `request`, `process`, `content`, `safeFile`, or `dataSource` when a more specific name can say what is requested, processed, rendered, validated, or loaded. Prefer explicit local values over dense chained boolean expressions when they expose the rule being applied.

Function names must contain a verb unless the function is a getter. Use action verbs such as `load`, `fetch`, `create`, `map`, `parse`, or `find` for work, construction, conversion, and validation. A noun-only name is reserved for a side-effect-free lookup of an existing value.

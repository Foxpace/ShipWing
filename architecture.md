# ShipWing Architecture

ShipWing is a single-activity Android app using Kotlin, Jetpack Compose, AndroidX ViewModel, MVI, repositories, coroutines, `Flow`, Retrofit, Room, and SQLCipher.

## Dependency flow

```text
Compose UI -> ViewModel -> use case (when useful) -> repository interface
                                                       ^
                                                       |
                                             repository implementation
                                                       |
                                           local and remote data sources
```

- UI code may depend on presentation models and domain models.
- ViewModels may depend on repository interfaces or focused use cases.
- Domain code must not depend on Compose, Android UI, ViewModels, Retrofit, Room, or concrete data sources.
- Data implementations may depend on network, database, and Android platform APIs.
- Repositories expose domain models, never DTOs, entities, Retrofit responses, or storage details.
- Data and domain layers must never depend on presentation.

ViewModels may call repositories directly for small operations. Add a use case when work combines repositories, contains reusable business policy, or would otherwise put domain logic in the ViewModel. Do not add pass-through use cases solely to satisfy a diagram.

### Workflow ownership

Repositories own data access and source-of-truth coordination. They must not become the home for an entire user or system workflow merely because the workflow reads or writes repository data.

- Put multi-step flows such as download, verification, install/uninstall, notification processing, and account connection in focused use cases.
- Name each use case after the goal it completes. A reader should be able to follow the workflow from the use-case names without opening a large repository implementation.
- Keep platform operations behind narrow injected interfaces. Use cases coordinate those operations and repositories without depending on Android callbacks or transport types.
- Model lifecycle and platform inputs as explicit typed events. Activities, workers, receivers, and notification entry points translate callbacks into those events and dispatch them to the owning use case.
- Keep small repository reads, writes, and settings updates direct. Do not replace them with pass-through use cases.

## Package structure

Use feature-first packages under `com.tomasrepcik.shipwing`:

```text
app/
  navigation/
core/
  common/             shared results, errors, and coroutine utilities
  designsystem/       shared theme and UI components
  model/              genuinely shared models
  network/            Retrofit and shared HTTP concerns
  database/           Room, SQLCipher, and encryption setup
feature/
  <feature>/
    data/
      local/
      remote/
      repository/
      mapper/
    domain/
      model/
      repository/
      usecase/
    presentation/
      <screen>/
        <Screen>Contract.kt
        <Screen>ViewModel.kt
        <Screen>Route.kt
        <Screen>Screen.kt
```

Only create directories containing code. Keep feature-private models in the feature. Move code to `core` only when it has a real cross-feature consumer.

Files and packages follow one reason to change:

- Do not create catch-all files such as `Models.kt`, `Utils.kt`, or a feature file containing interfaces, models, policy, and implementation together.
- Group a small set of closely related models in one file. Separate account, appearance, notification, storage, and other cross-cutting concerns even when all are shared.
- Put an interface and its implementation in separate files when callers can depend on the interface without the implementation.
- Extract code to a new file or module when it has its own vocabulary, policy, dependencies, or tests. File size alone is not the deciding factor.

## Unified result and error contract

All expected outcomes crossing data, repository, use-case, or ViewModel boundaries use the shared `AppResult<T>` from `core/common`:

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
- Limit `try` blocks to the smallest operation whose exception is being translated. Keep unrelated preparation and result handling outside the block so the mapped failure stays precise.
- Programming defects may throw. Always rethrow `CancellationException`.

## Screen MVI contract

Every stateful screen defines immutable state, typed actions, and one-time effects:

```kotlin
data class ExampleUiState(
    val isLoading: Boolean = false,
    val items: List<ItemUiModel> = emptyList(),
    val error: AppError? = null,
    val userMessage: UiText? = null,
)

sealed interface ExampleAction {
    data object Started : ExampleAction
    data object RetryClicked : ExampleAction
    data class ItemClicked(val id: String) : ExampleAction
}

sealed interface ExampleEffect {
    data class NavigateToDetail(val id: String) : ExampleEffect
    data class ShowMessage(val message: UiText) : ExampleEffect
}
```

- `UiState` contains all durable render state.
- `Action` describes user input or lifecycle facts. Prefer `RetryClicked` over `LoadData`.
- `Effect` is only for navigation, external actions, and transient messages.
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
repository Flow/result <- data/domain work <- state update
```

Compose renders state and sends actions. ViewModels coordinate work and reduce results into new state. Repositories own data access and emit domain values back toward the ViewModel.

All static user-facing copy belongs in Android string resources. The default resources are English, `values-sk` contains Slovak, and `locales_config.xml` declares both supported locales. Protocol values, persistence keys, diagnostics, and remote metadata are not display copy and must not be moved into resources.

## Compose boundaries

Split each stateful destination into:

- `Route`: obtains the ViewModel, collects state/effects, and connects navigation.
- `Screen`: stateless UI accepting `UiState`, `(Action) -> Unit`, and plain navigation-independent parameters.

Use `collectAsStateWithLifecycle()`. Never pass ViewModels into reusable child Composables. Navigation callbacks stay at the route/app boundary. Use `remember` only for ephemeral UI details. Provide previews for meaningful loading, empty, content, and error states.

Keep screen functions readable without hiding meaning behind generic `Content` functions:

- Give loading, empty, error, and populated states their own named Composables when their layouts or behavior differ.
- Extract reusable or independently meaningful UI elements such as cards, filters, and form sections into a feature-local `components` package.
- Keep tiny single-use layout fragments near the screen. Do not create a Composable solely to reduce line count.
- Remove parameters that a Composable does not use. Split route wiring, screen layout, and feature components before suppressing complexity or parameter-count rules.

## Repositories

Repository interfaces live in `domain/repository`; implementations live in `data/repository`.

```kotlin
interface ShipmentRepository {
    fun observeShipments(): Flow<AppResult<List<Shipment>>>
    suspend fun refreshShipments(): AppResult<Unit>
    suspend fun shipment(id: ShipmentId): AppResult<Shipment?>
}
```

- Repositories are the source of truth for their data area.
- Use `Flow<AppResult<T>>` for observable data and `suspend` functions returning `AppResult<T>` for one-shot work.
- Keep caching and local/remote coordination inside implementations.
- Map DTOs/entities to domain models at the data boundary.
- Keep mapping beside the representation it converts. A DTO/entity may expose a focused conversion, or a named mapper may live beside those models when the conversion needs dependencies or combines several inputs. Do not bury mapping in repository workflow methods.
- Expected operational Flow failures emit `AppResult.Failure` rather than terminating the stream.
- ViewModels must not access Retrofit services, DAOs, preferences, or files directly.
- Inject dispatchers for blocking work and make functions main-safe.

## HTTP

Retrofit is required for all Google API communication.

- Define Retrofit services and DTOs in `data/remote`.
- Use `suspend` service functions and map transport/HTTP/parsing failures in remote data sources or repositories.
- Keep account authorization in an injected authentication component or interceptor; never hard-code credentials or use global mutable tokens.
- Attach access tokens at the HTTP client or interceptor seam. Individual remote data-source methods must not repeat token lookup and `Bearer` header construction.
- Configure timeouts and retry policy centrally. Retry only idempotent requests and respect cancellation and server backoff.
- Never log authorization headers, tokens, service-account keys, response bodies, or sensitive query data.
- Map failures into `AppError` while retaining safe status/cause information.
- Tests must use deterministic fakes and never call live Google APIs.

## Room, SQLCipher, and encryption

Room backed by SQLCipher is the required local database for accounts, app/release metadata, favorites, settings, notification state, downloads, and installation history.

- Define Room entities and DAOs in `data/local`; never expose entities outside data.
- Initialize one application-scoped `RoomDatabase` at the composition root.
- Use DAO `suspend` functions, observable `Flow` queries, and `@Transaction` for atomic changes.
- Keep database work off the main thread and never enable main-thread queries.
- Export and commit Room schemas. Every schema change requires a tested migration; `fallbackToDestructiveMigration` is forbidden in production.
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
- `DataEncryption` is the single implementation of AES-256-GCM encryption and decryption for database passphrases, account credentials, and artifact files.
- All encrypted values and streams use the same versioned payload header, fresh random nonce, authenticated-data handling, and failure mapping.
- DataStore, Room repositories/DAOs, and file stores own only persistence and serialization. They delegate cryptography and key lifecycle to the shared core boundary.
- Missing or invalidated keys fail closed with `AppErrorCode.STORAGE`; never silently recreate a key over existing encrypted data.

### Representation and serialization

- A model that is persisted or transported as JSON owns its schema and encode/decode behavior, either in the model file or in a dedicated codec beside it.
- Use `kotlinx.serialization` and `@Serializable` data classes for application-owned JSON. Do not hand-build or parse `JSONObject` payloads in repositories.
- Keep vendor DTO serialization in the remote data package and stored-record serialization in the local data package. Domain models must not depend on Retrofit, Room, or Android APIs.
- Use `copy` for straightforward immutable data-class updates. Add a named transformation only when it enforces a rule or derives more than a field replacement.

### Binary artifacts

- Encrypt cached APKs and other binaries through `DataEncryption` in app-private storage.
- Use the shared encrypted-payload format and a fresh nonce per file.
- Authenticate account ID, package name, version code, and expected digest as associated data.
- Stream decryption directly into verification and PackageInstaller without plaintext temporary files.
- Treat tag, digest, or metadata mismatch as corruption and delete the artifact.
- Address artifacts through a typed stable key, not a caller-supplied file name. The storage module derives the file location and authenticated metadata from the key.
- Use a domain key for singleton artifacts and a UUID-backed key for collections of artifacts. Return `StoredArtifact` metadata from key-based lookup, write, and open operations.
- `ArtifactFileStore` owns file addressing, atomic writes, digests, and cleanup. It does not implement encryption, payload headers, or key wrapping.

Account removal deletes its records and files. Erase-all closes/deletes Room, encrypted files, the encrypted passphrase, and all purpose-scoped Keystore keys through the shared provider.

### Notification settings

- Represent every track rule as `NotificationStatus.ENABLED` or `NotificationStatus.DISABLED`; do not carry notification policy as unlabelled booleans through model, repository, or action boundaries.
- Represent application behavior as `NotificationOverride.INHERIT_GLOBAL` or `NotificationOverride.CUSTOM`.
- Compose switches may translate their platform Boolean at the UI boundary, but persistence stores enum names and notification policy consumes enum values.
- Testing-track rules default to enabled and production defaults to disabled. Do not retain a combined testing flag or fallback migration path.

## Dependency injection and models

- Constructor-inject ViewModels, repositories, data sources, use cases, dispatchers, HTTP authentication, and the shared encryption boundary.
- Depend on interfaces and wire implementations at the application composition root.
- Do not use service locators or static singleton access.
- Keep DTOs in `data/remote`, entities in `data/local`, domain models in `domain/model`, and display-specific models in presentation.

## Loading, errors, and concurrency

- Represent loading, empty, content, and recoverable errors explicitly in `UiState`.
- Preserve useful content during refresh when possible.
- Preserve `AppError` only when needed for diagnostics or retry decisions and keep user text separate.
- Map `AppError.code` to stable user-facing messages; never show raw exceptions.
- Ensure repeated actions cannot start unintended duplicate jobs.
- Prefer database uniqueness, transactions, queue ownership, and idempotent operations over process-local mutexes. Add a mutex only when the invariant cannot be enforced by the owning persistence or queue module, and document that invariant beside the lock.
- Let structured concurrency propagate cancellation and collect long-lived repository streams once per lifecycle.

## Policy strategies

When a policy consists of independent checks that can vary or grow, model each check as a focused strategy and keep ordering and aggregation in one coordinator. APK verification follows this rule: package identity, version, required splits, device compatibility, digest, and signing checks are separate verifier strategies applied by the APK-set verification use case. Each strategy returns the shared `AppResult` contract and must be testable without running the full installation flow.

## Android entry points

`Activity`, `Application`, `Worker`, and `BroadcastReceiver` classes are platform adapters and composition entry points. They may inject the dependencies needed to receive biometric, notification, lifecycle, and work callbacks, but they do not implement those workflows.

- Keep `MainActivity` responsible for window/Compose hosting and forwarding platform events.
- Put biometric policy, privacy-lock coordination, notification target parsing, and background-work scheduling in focused collaborators or use cases.
- Entry points translate Android callback data into typed application events, invoke the collaborator, and render or forward the returned state.
- Do not keep business state machines, persistence coordination, or notification/install implementations in an Activity or receiver.

## Preferences outside Room

Room remains the source of truth for application settings and feature data. Use Preferences DataStore instead of `SharedPreferences` for the small bootstrapping records that must live outside the encrypted database, such as the versioned SQLCipher passphrase envelope. Keep these records typed and expose them through an injected store. Never use DataStore as a second source of truth for settings already owned by Room.

## Testing requirements

- ViewModel tests cover actions, state transitions, effects, success, and representative error codes.
- Repository tests cover mapping, source-of-truth, refresh, caching, Retrofit errors, and failure mapping.
- Use-case tests cover business rules.
- Persistence/security tests cover encrypted database creation/opening, wrong-key rejection, migrations, credential/binary round-trips, tamper detection, key invalidation, cleanup, account deletion, and erase-all.
- Prefer hand-written fakes and coroutine test dispatchers.
- Add Compose UI tests for important flows and semantics.
- Never use production sleeps or timing assumptions.

## Naming and files

For a screen named `Shipments`, use:

- `ShipmentsContract.kt`: `ShipmentsUiState`, `ShipmentsAction`, `ShipmentsEffect`
- `ShipmentsViewModel.kt`: state ownership and action handling
- `ShipmentsRoute.kt`: lifecycle, effects, and navigation integration
- `ShipmentsScreen.kt`: stateless UI and previews

Name repository implementations by behavior, such as `OfflineFirstShipmentRepository`. Avoid vague names such as `Manager`, `Helper`, `Utils`, and `Impl`.

Names must state the domain action or constraint they represent. Avoid generic members such as `request`, `process`, `content`, `safeFile`, or `dataSource` when a more specific name can say what is requested, processed, rendered, validated, or loaded. Prefer explicit local values over dense chained boolean expressions when they expose the rule being applied.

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
- Programming defects may throw. Always rethrow `CancellationException`.

## Screen MVI contract

Every stateful screen defines immutable state, typed actions, and one-time effects:

```kotlin
data class ExampleUiState(
    val isLoading: Boolean = false,
    val items: List<ItemUiModel> = emptyList(),
    val error: AppError? = null,
    val userMessage: String? = null,
)

sealed interface ExampleAction {
    data object Started : ExampleAction
    data object RetryClicked : ExampleAction
    data class ItemClicked(val id: String) : ExampleAction
}

sealed interface ExampleEffect {
    data class NavigateToDetail(val id: String) : ExampleEffect
    data class ShowMessage(val message: String) : ExampleEffect
}
```

- `UiState` contains all durable render state.
- `Action` describes user input or lifecycle facts. Prefer `RetryClicked` over `LoadData`.
- `Effect` is only for navigation, external actions, and transient messages.
- Events that must survive recreation belong in state.
- Keep diagnostic errors separate from stable user-facing messages.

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

## Compose boundaries

Split each stateful destination into:

- `Route`: obtains the ViewModel, collects state/effects, and connects navigation.
- `Screen`: stateless UI accepting `UiState`, `(Action) -> Unit`, and plain navigation-independent parameters.

Use `collectAsStateWithLifecycle()`. Never pass ViewModels into reusable child Composables. Navigation callbacks stay at the route/app boundary. Use `remember` only for ephemeral UI details. Provide previews for meaningful loading, empty, content, and error states.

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
- Expected operational Flow failures emit `AppResult.Failure` rather than terminating the stream.
- ViewModels must not access Retrofit services, DAOs, preferences, or files directly.
- Inject dispatchers for blocking work and make functions main-safe.

## HTTP

Retrofit is required for all Google API communication.

- Define Retrofit services and DTOs in `data/remote`.
- Use `suspend` service functions and map transport/HTTP/parsing failures in remote data sources or repositories.
- Keep account authorization in an injected authentication component or interceptor; never hard-code credentials or use global mutable tokens.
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
- Generate a separate non-exportable AES-256 wrapping key in Android Keystore.
- Encrypt the passphrase with AES-GCM and store only a versioned ciphertext envelope outside the database.
- Decrypt it only while opening Room, pass mutable bytes to SQLCipher, and clear them afterward where practical.
- Never hard-code, derive from device identifiers, log, back up, or synchronize the passphrase.

### Credentials

Android Keystore stores cryptographic keys, not arbitrary passwords or credentials.

- Store a non-exportable AES-256 credential key in Keystore.
- Encrypt OAuth tokens, service-account material, and other secrets with AES-GCM before saving ciphertext in SQLCipher.
- Use a fresh random nonce and versioned envelope for every encryption.
- Keep decrypted secrets in memory only as long as needed and clear mutable buffers where practical.

### Binary artifacts

- Encrypt cached APKs and other binaries with AES-256-GCM in app-private storage.
- Use a fresh nonce per file and a versioned header.
- Authenticate account ID, package name, version code, and expected digest as associated data.
- Stream decryption directly into verification and PackageInstaller without plaintext temporary files.
- Treat tag, digest, or metadata mismatch as corruption and delete the artifact.

Missing or invalidated Keystore keys fail closed with `AppErrorCode.STORAGE`; never silently recreate them over existing encrypted data. Account removal deletes its records and files. Erase-all closes/deletes Room, encrypted files, the wrapped passphrase, and Keystore keys.

## Dependency injection and models

- Constructor-inject ViewModels, repositories, data sources, use cases, dispatchers, HTTP authentication, and encryption components.
- Depend on interfaces and wire implementations at the application composition root.
- Do not use service locators or static singleton access.
- Keep DTOs in `data/remote`, entities in `data/local`, domain models in `domain/model`, and display-specific models in presentation.

## Loading, errors, and concurrency

- Represent loading, empty, content, and recoverable errors explicitly in `UiState`.
- Preserve useful content during refresh when possible.
- Preserve `AppError` only when needed for diagnostics or retry decisions and keep user text separate.
- Map `AppError.code` to stable user-facing messages; never show raw exceptions.
- Ensure repeated actions cannot start unintended duplicate jobs.
- Let structured concurrency propagate cancellation and collect long-lived repository streams once per lifecycle.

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

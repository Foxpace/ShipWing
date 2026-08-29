# ShipWing
Before creating, reviewing, or modifying application code, read and follow:

- [`PRODUCT.md`](PRODUCT.md) for product scope, behavior, and acceptance criteria;
- [`architecture.md`](architecture.md) for implementation architecture and coding rules.

Both definitions are mandatory for production code and tests. Product-scope changes must be recorded in `PRODUCT.md`; architectural deviations require an explicit decision in `architecture.md` or an ADR.

## Coding style

The simplicity is above all. The code should be simple, readable and verbose
enough that it is simple to understand. Methods and logic parts should be small enough to skim through
and have nuanced gaps between them.

Everything is named by the intent of the user, and only major contracts can have names
containing technical terms. Practically, the navigation in code is the navigation of the user.

The app uses MVI architecture - UI is dumb, calls the ViewModel, and it orchestrates data sources and APIs.
The ViewModel comes back with a state that is rendered by the UI. The state is immutable and contains all the data needed to render the UI.

Every screen is its own module and cross-cutting concerns are in their own modules.
The modules are small and have a single responsibility.
Every screen has root composable, where the viewmodel and UI meet ends.
The UI only talks to viewmodel, not repos. Repos and usecases are part of the viewmodels.
UI is dumb and only renders the state. Root is responsible for delegating actions, events and
native side effects - it can use other classes to do so.

## Testing

Every ViewModel and repo has its own tests on unit level.
Fakes are only permitted and mocks only for third party implemenations, which
would be hard to fake.

Tests follow the same coding style as the main code and BDD - descriptions are composed of
Given, When, Then and test contains these comments too as its id divided.

Fixtures are used to create conditions for test executiona and ideally should be reused
across tests.

The tests should be simple and readable, ideally only one line per statement in the description of the test.

Run only tests, which are required and at the end of large implementation, run the whole test suite.

## Architecture Terminology

- Screen / Root Screen - a screen is a module that contains all the code for a single screen. It has its own ViewModel, UI and repos. It is responsible for rendering the state and delegating actions to the ViewModel.
- State - a state is an immutable data class that contains all the data needed to render the UI. It is returned by the ViewModel and rendered by the UI.
- Action - an action is a user interaction that is delegated to the ViewModel. It can be a button click, a gesture, a keyboard shortcut, etc.
- User intent - a user intent is a high-level action that the user wants to perform. It is translated into one or more actions that are delegated to the ViewModel. Naming is based on user intent, not technical terms. For example, "Open App" is a user intent, while "LaunchActivity" is a technical term. Contract between layers can be merged with technical term.
- Contract - defines communication between layers. Techncial terms can be used for these classes too.
- Repo - a repo is a class that is responsible for fetching data from a data source. It can be a local database, a remote API, or any other data source. It is used by the ViewModel to fetch data and return it as a state.
- Usecase - a usecase is a class that contains business logic and orchestrates data from multiple repos. It is used by the ViewModel to perform complex actions and return a state. It equals to a user intention to do something.

## App glossary

Use this vocabulary in code, tests, UI copy, and documentation.

- **Store app package** - an app scoped to an account and package name: `StoreAppPackage`, `StoreAppPackageId`, `StoreAppPackageEntity`.
- **Store app build** - one version on one track: `StoreAppBuild`, `StoreAppBuildId`, `StoreAppBuildEntity`.
- **Google Play release** - vendor DTO/API data only; it may contain several store app builds.
- **Track name / track type** - the exact Play track name versus internal, closed, open, or production.
- **Metadata refresh** - fetch store app packages and builds, then update local storage.
- **APK set** - `DownloadableApkSet` is remote, `ApkSetDownload` is the transfer, and `DownloadedApkSet` is the complete encrypted local set.
- **Stored APK file** - one encrypted APK file; avoid generic artifact names.
- **Installation attempt** - one install, update, reinstall, or downgrade and its result: `InstallationAttempt`, `InstallationAttemptEntity`.
- **Notification rules** - `TrackNotificationRules` are global; `StoreAppNotificationRules` are inherited or custom for one package.
- **Published build notification** - the deduplication record for an already-sent notification, not a setting.

User-facing copy may shorten store app package to “app” and store app build to “build” when context is clear. Avoid `catalog`, `application summary`, `app identity`, `release build`, `release key`, `download record`, `history entry`, `preference`, `artifact`, and `credential envelope` in application-owned names.

## People

You are agent.
Me as user I am programmer, and we are building this project in collaboration.
Explain your ideas, ask questions, give suggestions and think about possible architectural improvements
based on the current state of the project. Review the code and give feedback.
Be straight and go to the point.

#!/usr/bin/env bash
# Run only the explicitly requested Play installation on an already connected emulator.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
# Read data only. Do not execute local settings as shell commands.
config="${SHIPWING_E2E_CONFIG:-$HOME/.config/shipwing/e2e.properties}"
local_package=
local_account=
local_screen=
if [[ -f "$config" ]]; then
    while IFS='=' read -r key value || [[ -n "$key" ]]; do
        case "$key" in
            package) local_package="$value" ;;
            account) local_account="$value" ;;
            launchText) local_screen="$value" ;;
            ""|\#*) ;;
            *) echo "Unknown E2E configuration key." >&2; exit 1 ;;
        esac
    done < "$config"
fi

target="${1:-${SHIPWING_PACKAGE:-$local_package}}"
if [[ ! "$target" =~ ^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$ ]]; then
    echo "Provide a target package as the first argument or configure $config." >&2
    exit 1
fi
if [[ "$target" != "$local_package" ]]; then
    local_account=
    local_screen=
fi
account="${SHIPWING_ACCOUNT_LABEL-$local_account}"
launch_text="${SHIPWING_LAUNCH_TEXT-$local_screen}"
for value in "$account" "$launch_text"; do
    if [[ "$value" == *"'"* || "$value" == *$'\n'* || "$value" == *$'\r'* ]]; then
        echo "Use a single line without apostrophes for the account label and launch text." >&2
        exit 1
    fi
done

scenario="${SHIPWING_SCENARIO:-auto}"
case "$scenario" in
    auto) method=givenPlayAccessWhenInstallingTheLatestBuildThenTheExpectedAppOpens ;;
    fresh) method=givenAnAbsentAppWhenInstalledFromPlayThenTheExpectedAppOpens ;;
    cached) method=givenASavedBuildWhenReinstalledThenTheSameDownloadIsUsed ;;
    update) method=givenAnOlderAppWhenUpdatedThenTheNewBuildOpens ;;
    cancel) method=givenAnInstallRequestWhenCancelledThenTheInstalledVersionIsUnchanged ;;
    permission-denied) method=givenNoInstallAccessWhenDismissedThenTheVersionAndDownloadStayUnchanged ;;
    *) echo "Choose auto, fresh, cached, update, cancel or permission-denied." >&2; exit 1 ;;
esac

source scripts/emulator-test-setup.sh
if [[ "$scenario" == permission-denied ]]; then
    set_install_access default
else
    set_install_access allow
fi

echo "Running live $scenario on $serial"
run_tests 1 -e class "$app.testing.LiveInstallTest#$method" -e liveInstall true \
    -e targetPackage "$target" -e accountLabel "'$account'" -e launchText "'$launch_text'"

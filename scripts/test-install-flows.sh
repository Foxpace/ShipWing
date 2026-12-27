#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
source scripts/emulator-test-setup.sh

# Android stops the app process when install-source access is revoked.
set_install_access default
run_tests 1 -e class "$app.testing.InstallSourceAccessTest"
set_install_access allow
run_tests 8 -e class "$app.testing.InstallStoreAppEndToEndTest,$app.testing.ScreenNavigationTest"

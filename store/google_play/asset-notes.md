# Graphics and upload order

The icon and feature graphic are shared across both languages. The phone screenshots use the English interface in `assets/phone` and Slovak in `assets/phone-sk`. Supply sorts the filenames. Use the descriptions below for accessibility fields where Play Console offers them. The image upload API has no alt text field.

| Order | File | English alt text | Slovak alt text |
| --- | --- | --- | --- |
| Icon | `app-icon-512.png` | A blue and green package with white wings on a dark blue background. | Modro-zelený balík s bielymi krídlami na tmavomodrom pozadí. |
| Feature | `feature-graphic-1024x500.png` | A winged package between blue and green bands. | Balík s krídlami medzi modrými a zelenými pásmi. |
| 1 | `01-apps.png` | The QA team app list shows a search field and actions to update, install or reinstall builds. | Zoznam aplikácií tímu QA s vyhľadávaním a možnosťami aktualizácie, inštalácie a preinštalovania. |
| 2 | `02-builds.png` | Aurora Notes shows installed build 126, a saved update to build 128 and an older build 120. | Aurora Notes zobrazuje nainštalovanú zostavu 126, uloženú aktualizáciu na zostavu 128 a staršiu zostavu 120. |
| 3 | `03-access.png` | Add account explains the required Play Console permission and offers Google sign-in or service account import. | Obrazovka Pridať účet vysvetľuje potrebné povolenie v Play Console a ponúka prihlásenie cez Google alebo import servisného účtu. |
| 4 | `04-settings.png` | Dark settings show the biometric privacy lock, mobile data controls and the privacy policy link. | Tmavé nastavenia zobrazujú biometrický zámok, voľbu používania mobilných dát a odkaz na zásady ochrany osobných údajov. |

## Sources and rights

The ShipWing mark comes from [the repository artwork](../../artwork/shipwing-app-icon.svg) and matches the Android launcher. The icon uses the full square gradient so Play can apply its mask. The feature graphic uses the same paths and colors with two bands on each side. Both are text-free. Confirm [publisher authorization to use the ShipWing artwork and name].

The original 1080 × 2424 captures are in `source/en-US` and `source/sk`. The app's Compose screens ran on a Pixel 10 emulator with the offline test graph. [ReadmeScreenshotTest](../../app/src/androidTest/java/com/tomasrepcik/shipwing/testing/ReadmeScreenshotTest.kt) renders Apps, App details and Settings. [StoreScreenshotTest](../../app/src/androidTest/java/com/tomasrepcik/shipwing/testing/StoreScreenshotTest.kt) renders Add account.

The QA team label, Aurora Notes, Atlas Wallet, Northstar, Pulse Mobile, sample version numbers and release names come from [ReadmeFixtures](../../app/src/androidTest/java/com/tomasrepcik/shipwing/testing/ReadmeFixtures.kt). These are sample records with `com.example` package names and ShipWing's generic placeholders. No customer accounts, third-party logos, keys or downloaded APKs are pictured. Confirm [rights to the sample names and UI assets]. If a name conflicts with a third-party brand, change it in the fixture and capture both locales again. The UI uses Android system fonts and bundled Material icons. No additional fonts are embedded.

Regenerate after changes to app artwork, these screens, translations or fixtures. Review the bottom of each 9:16 crop. Phone screenshots cover the required listing. Add separately captured tablet or foldable layouts if needed.

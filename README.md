# UK Vehicle Checker

A free Android app for researching a UK used car before you buy it, and keeping its details afterwards.

## What it does

- Looks up a registration with the DVSA MOT history service: MOT tests, mileage, advisories and failures.
- Shows patterns in the car's own MOT history, such as the same item coming up in several tests, and mileage that drops.
- Keeps tax and MOT dates, with reminders. With a DVLA key it fills in tax status and tax due date; otherwise tax dates are entered by hand.
- A buying checklist, from the documents to ask for through to paying and registering the car.
- Service records and notes, stored on the phone.
- Links to paid history checks. The app buys nothing.
- Reads a registration from a picture or the camera, on the phone.

## Privacy

- No account, adverts or analytics.
- Your DVSA details and DVLA key are encrypted on the phone and sent only to DVSA and DVLA.
- Registrations you search are sent to DVSA, and to DVLA if you saved a DVLA key, together with your own key, so they can link searches to you.
- Pictures used to read a registration are processed on the phone and not kept.
- The app is not backed up. Uninstalling it deletes everything.

## What you need

A DVSA MOT history API key of your own for MOT history, and optionally a DVLA Vehicle Enquiry Service key for tax status.
Each service has its own free registration. Registration is open to individuals and approval can take several working days to receive the details, which can then be entered in to the app.
* DVSA (MOT history): https://documentation.history.mot.api.gov.uk/mot-history-api/register
* DVLA (tax status): https://register-for-ves.driver-vehicle-licensing.api.gov.uk/

NOTE: 
Keys are personal and must not be shared.
DVSA revokes a key that goes unused for 90 days.

The links are also included within the app after it has been installed.

<img width="360" height="981" alt="image" src="https://github.com/user-attachments/assets/4e0da889-326d-4297-a868-0492e51c8599" />

## Install

Download the APK from the Releases page, open it on your phone and allow installs from that source when asked. Updates install over the top and keep your data, as long as they are signed with the same key.

## Build from source

1. Open the project in Android Studio. Use Java 17 to 21 (Android Studio's own Java is fine).
2. The English recognition data, `app/src/main/assets/tessdata/eng.traineddata`, is included unmodified from the tesseract-ocr/tessdata_fast repository (Apache 2.0; see `app/src/main/assets/tessdata/NOTICE.txt`). Without it the app cannot read pictures.
3. Build with Android Studio, or run `build-and-install.ps1` on Windows to build and install on a connected phone.

## Licence

Free software under the GNU Affero General Public License, version 3 or later (see `LICENSE` and `NOTICE`). Anyone may use, change and share it, including commercially, but a changed version must be shared under the same licence with its source code. Additional terms in `NOTICE` reserve the name "UK Vehicle Checker" and the icon: a modified version must use a different name and icon and be marked as modified. For other arrangements, contact the author.

Vehicle data comes from DVSA under the Open Government Licence v3.0. Third-party libraries (Tesseract, Leptonica, CameraX, AndroidX, Kotlin and others) keep their own licences, mostly Apache 2.0; see `THIRD_PARTY.md`.

## Disclaimer

Not affiliated with or endorsed by DVSA, DVLA or GOV.UK, or by any provider the app links to. The app gives general guidance, not advice about a particular car and does not say whether a car is safe to buy. A missing record is not a clean result.



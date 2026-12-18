# Ai올해앨범

갤러리 사진을 연도별로 모아, 폰 안에서 좋은 컷을 고르고, 1월부터 12월까지 포토북으로 묶는 온디바이스 Android 앱입니다. 미소·눈 뜸 점수, 흔들림·스크린샷·중복 필터, 국내 포토북 판형과 템플릿, 페이지 넘김 미리보기, 테스트용 주문 흐름을 제공합니다. 사진 파일은 서버로 올리지 않습니다.

**Ai올해앨범 (AI Year Album)** is an on-device Android photobook app. It groups the gallery by year, scores and filters photos on the phone, and lays the keepers out as a January–December book. Photo bytes never leave the device. Scanning, ranking, and print-oriented enhancement all run locally.

The release build is an arm64 APK signed with the debug keystore and shrunk with R8 so it stays under 24 MB. Payment is a test mode, and the print-producer handoff is not connected yet.

## Features

- **Year scan.** Counts photos per calendar year from MediaStore (capture date), for example `2026 · 570 photos`. You can also pick photos yourself.
- **On-device scoring.** ML Kit face detection (via Google Play services) scores smiles and whether eyes are open. Image labeling adds scene tags. Models may download once; the photo files are not uploaded.
- **Local filters.** Drops screenshots, document-like images, blur (Laplacian variance), and near-duplicates shot within 36 hours. Dense days get more space in the book. Automatic print enhancement can be toggled and compared before/after.
- **Korean photobook sizes and templates.**
  - Sizes: 8×8 (20×20 cm, default), 10×10 (25×25 cm), A4 (21×29.7 cm), 6×6 (15×15 cm)
  - Cover: hardcover or softcover
  - Binding: standard PUR or 180° layflat
  - Templates: Simple White, Growth Diary, Travel Magazine, Classic Yearbook
- **Page-flip preview.** Cover and monthly spreads use the chosen aspect ratio. A 3D rotation preview stands in for a paper simulation. The editor can remove, swap, or add photos and switch a page between 1/2/3/4-up layouts.
- **Stubbed order flow.** Print spec, sticker sheets (birthday / graduation / anniversary), a mock payment, and an order-complete screen. Nothing is charged and nothing is sent to a producer. The card number `0000-0000-0000-4242` is display-only.

## Six steps

1. **Year** — photo counts by capture year, or a manual selection.
2. **Scan** — downscaled pass that filters and ranks the year. Days with many photos are laid out larger.
3. **Spec** — size, cover, binding, and template.
4. **Compose** — a book already filled January through December. Manual edit reorders pages, adds a caption per month, and can turn enhancement off.
5. **Proof** — flip through the cover and monthly spreads, then edit slots and layouts.
6. **Order** — spec summary, sticker sheet, test payment, and a completion screen.

## Tech stack

| Piece | Choice |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Vision | ML Kit face detection and image labeling (`play-services-mlkit-*`), on device |
| Media | MediaStore, ExifInterface |
| Async | Kotlin coroutines |
| Tests | JUnit, Robolectric, Compose UI test |
| Build | Gradle 9.9.4, Android Gradle Plugin 9.5.3, Kotlin 2.4.21, Compose BOM 2026.12.00 |
| SDK | minSdk 26 (Android 8.0), targetSdk 37, compileSdk 37.1, JDK 17 |
| ABI | `arm64-v8a` only (Galaxy S8 and later 64-bit phones). 32-bit phones and x86 emulators are not supported. |

Package id: `kr.aialbum.app`. Font: [Pretendard](https://github.com/orioncactus/pretendard) (SIL Open Font License 1.1); see `third_party/pretendard/OFL.txt`.

## Install on a Galaxy

1. Copy the APK to the phone (USB, email, or Drive).
2. Open it in the Files app.
3. If this is the first sideload, allow **Install unknown apps** for the app that opened the APK (the install screen’s Settings link, or Settings → Security and privacy → Install unknown apps).
4. After install, grant **Photos** access and choose **Allow all**. On Android 14 and later, **Select photos** only counts the photos you picked. A full year needs full access.
5. If the gallery is empty, tap **Add sample photos** on the first screen. Samples are written under `DCIM/AiAlbum`, `Pictures/Screenshots`, and `Documents/AiAlbum`. They stay on the device.

The release APK is `app/build/outputs/apk/release/app-release.apk` after a local build. It is not committed to this repository.

## Build

Requires JDK 17 or newer and an Android SDK with compileSdk 37.1 and build-tools 37.

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

`local.properties` is gitignored. Do not commit it, API keys, `.env` files, or `*.apk` / `*.aab` outputs.

Unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

## What is stubbed

Photo bytes are not part of the order interface. `INTERNET` exists so Play services can download the face and label models once.

| Seam | Now | Later |
| --- | --- | --- |
| `PhotobookProducer` | `SweetbookProducerStub` — returns a draft id and `TEST_ACCEPTED` | A domestic photobook B2B API (for example Sweetbook). Upload belongs in a build that is allowed to use the network. |
| `PaymentGateway` | `MockPgGateway` — test approval or a limit decline | A domestic payment gateway. |

Both are wired in `AlbumGraph`.

## Limits

- Face and label models are not bundled. On a Galaxy with Play services they download once, then work offline. Without them the app still filters on blur, brightness, documents, and screenshots, and says so on screen.
- Sample photos are drawings. They have no faces, so the smile score does not rise. ML Kit runs on real gallery portraits.
- Near-duplicates are grouped only when capture times are within 36 hours. A similar composition months later is kept.
- The enhancement comparison includes sharpness. The book preview applies brightness, color, and contrast as GPU filters only.
- Page turns are a 3D rotation preview, not a paper-physics simulation.
- The installable binary is arm64 only.

## Project layout

```
app/src/main/java/kr/aialbum/app/
  ai/            On-device ML Kit analyzer and enhancement
  data/          Gallery, bitmaps, sample seeder
  domain/        Formats, ranking, composition, pricing
  order/         Producer and payment ports, plus stubs
  ui/            Compose screens, book preview, theme
app/src/test/    Domain unit tests and step screenshots
third_party/     Pretendard license
```

# Açık Namaz — Design System

> Source of truth for UI tokens. Material 3 roles with a warm paper light palette and neutral graphite dark palette. Code uses `ui/theme` tokens only; no hardcoded colors or sizes in screens.

## Direction

Calm daily companion, not a dashboard. Warm paper ground with quiet white cards, near-black ink for primary actions and countdown, single orange accent reserved for "prayed" progress (calendar dots, checkmarks, active row), blue link only for external/source links. Material 3 structure, no default purple, no gradients, no glass, no decorative shadows beyond tonal surface separation.

Physical scene: used in daylight and at night, often glanced at for two seconds. Light theme is warm off-white paper; dark theme is neutral graphite with slightly lifted cards, not pure black.

## Color tokens

| Token | Light | Dark | Role |
|---|---|---|---|
| background | `#F5F3F1` | `#18191C` | App scaffold ground |
| surface | `#FFFFFF` | `#222327` | Cards, sheets, bars |
| surfaceVariant | `#F3F0EC` | `#2D2F34` | Secondary containers, chips, inputs |
| foreground | `#1C1917` | `#E4E4E7` | Primary text |
| primary | `#1C1917` | `#E4E4E7` | Primary buttons, active controls, countdown |
| onPrimary | `#FFFFFF` | `#18191C` | Text on primary |
| mutedForeground | `#78716C` | `#9A9CA3` | Secondary text, hints |
| outline | `#E7E3DE` | `#34363C` | Borders, dividers, empty calendar dots |
| link | `#1D4ED8` | `#8FB8C0` | Source links, text actions |
| accent (prayed) | `#EA580C` | `#FB923C` | Checkmarks, filled calendar dots, active highlight |
| onAccent | `#FFFFFF` | `#18191C` | Icon/text on accent fill |
| accentContainer | `#FFF1E8` | `#3A2417` | Soft accent tint for active/answered rows |
| error | `#DC2626` | `#F87171` | Destructive/errors |
| onError | `#FFFFFF` | `#18191C` | Text on error |

Contrast notes: light muted `#78716C` on `#FFFFFF` ≈ 4.8:1; dark muted `#9A9CA3` on `#222327` ≈ 5.6:1. Accent used as fill/icon with `onAccent` or as large dot; accent text on surfaces uses `#C2410C` light / `#FB923C` dark if needed. Never rely on color alone — pair with check icon/label.

## Typography

System sans (Roboto) via Material 3 type scale; sp only.

- `displaySmall` (36sp, w600, tabular figures): countdown `SS:DD:SS`.
- `headlineMedium` (28sp, w600): screen titles (month header, onboarding title).
- `titleLarge` (22sp, w600): next-prayer name, section hero.
- `titleMedium` (16sp, w600): card titles, prayer row name.
- `bodyLarge` (16sp, line 24sp): body, verse translation.
- `bodyMedium` (14sp, line 20sp): secondary copy, summaries.
- `labelLarge` (14sp, w500): buttons, chips.
- `labelMedium` (12sp, w500): captions, metadata.
- `arabic` (26sp, line 46sp, RTL, bundled Noto Naskh Arabic): verse Arabic text. Font at `res/font/noto_naskh_arabic.ttf` (variable weight) with SIL OFL 1.1 license text in `app/src/main/assets/licenses/OFL-NotoNaskhArabic.txt` and attribution in `THIRD_PARTY_NOTICES.md`.

Numbers: `fontFeatureSettings = "tnum"` for countdown, clock times, calendar numbers.

## Spacing, shape, elevation

- Spacing scale (dp): 4, 8, 12, 16, 20, 24, 32, 40. Screen gutter 16 dp (20 dp on wide). Card padding 16–20 dp. Section gap 20–24 dp; tighter inside a card (8–12 dp).
- Shapes: cards/sheets `RoundedCornerShape(20.dp)`, inner rows `12.dp`, chips pill, buttons `12.dp` (full-round for FAB-less tonal actions not needed).
- Elevation: tonal only. Cards are surface over background with 1 dp outline where needed; no drop shadows. Top app bar/surface background blends with scaffold; bottom nav uses surface with top outline.

## Components

- **Top app bar:** title "Açık Namaz" + location chip (surfaceVariant pill, location icon + "İstanbul, Kadıköy"); compact, no elevation.
- **App icon:** two-leaf sprout mark on `#1C1917` ground: paper left leaf, accent right leaf, no stem; monochrome layer for themed icons. Notification small icon uses the same two-leaf silhouette.
- **Hero countdown card:** surface card, 20 dp radius; overline "Sıradaki vakit" muted, prayer name titleLarge (+ "Yarın" when tomorrow), countdown displaySmall tabular; no clock time on home; "Kılındı" accent check when marked.
- **Prayer check row ("Bugünün namazları"):** horizontal row of 5 circular toggles (54 dp) with custom prayer glyphs and labels; prayed = accent fill + check badge + counter "N / 5" accent; next/current prayer = accent outline + `accentContainer`; unprayed = `surfaceVariant` + outline. Long-press/tap toggles with Snackbar "Geri al". No times and no Güneş row on home.
- **Verse card:** accent "Günün ayeti" label, reference (sure/ayet) immediately below, Turkish translation only (no Arabic on home), attribution "Meal: … • Kaynak: Açık Kuran (acikkuran.com)" above accent-colored "Başka ayet" text button.
- **Calendar grid:** 7 columns Pzt–Paz, 44 dp day cells with 40 dp touch; today outlined primary 1.5 dp; future days muted and disabled; each cell shows 5 dots (4.5 dp) filled accent or outline; accessible content description. Below it, **Haftalık vakitler** card: 7-day table (day column + 6 time columns), active time column header accent and today's active cell accent pill; horizontally scrollable for large font.
- **Qibla dial:** modern fixed dial with static ticks, fixed Kaaba badge on the top edge (turns accent when aligned), heading arrow rotating toward it, center hub, and live turn instruction below ("X° sağa/sola dön" or "Kâbe yönündesin" with haptic); low-accuracy calibration hint card.
- **Settings rows:** 56 dp min height, title + supporting summary, chevron/trailing control; grouped in surface cards with 16 dp radius.
- **Permission/status card:** surface card with icon, title, one-line explanation, action button ("Aç", "İzin ver", "Değiştir"); used for missing notification/exact-alarm/battery/location states.
- **Notifications editor:** per-time screen with switches, minute stepper + shortcut chips (5/10/15/20/30/45/60), sound picker dialog with preview, vibration switch, test button. Disabled options when master switch off. Warn when enabled but both timings off.
- **Onboarding:** 3 steps (welcome → required location picker → notification permission explanation with "İste"/"Şimdilik atla"); skip is explicit; finish persists `onboardingDone`.
- **Bottom navigation:** 4 items (Ana Sayfa, Takvim, Kıble, Ayarlar), Material 3 NavigationBar, active indicator surfaceVariant with primary icon, labels always shown.
- **Dialogs/sheets:** Material 3 AlertDialog for confirmations (import overwrite, location search), ModalBottomSheet for day detail; rounded 20 dp top corners.

## Motion

Purposeful and brief: 150–200 ms ease-out for check toggles, row state color, calendar day selection; countdown updates without animation; screen transitions standard Navigation Compose fade; respect system animator duration scale (if 0, instant states). No looping motion, no confetti, no pulsing.

## States

Every data surface has loading (subtle linear indicator or skeleton text), error (card with plain-language reason + "Tekrar dene"), empty (e.g. no records yet → calendar dots unfilled, no separate empty screen needed; location not selected → prompt), and offline (calm inline note "Çevrimdışı — son güncelleme …", never blocking cached content). Touch targets ≥48 dp; disabled future calendar days and Güneş row are visibly muted and non-interactive. Edge-to-edge via `enableEdgeToEdge` and `WindowInsets` padding; IME insets pad forms.

# dugcanlift-kit-android

Shared Kotlin core for LIFT Android and Coach Android.

## What's in `liftcore`

`liftcore` is a pure-JVM Kotlin module (no Android Gradle plugin, no
`android.*` imports, no Google Play Services, no runtime network dependency)
holding domain logic shared between the two apps:

- **`ShareLinkCodec`** (`ShareLink.kt`) — the SHARE-FORMAT link codec: a
  lifter's training/nutrition data, encoded by LIFT (Android, iOS, or the
  web app) and decoded by Coach. `ShareClient`/`ShareGoal`/`ShareDay`/
  `ShareExercise`/`ShareFood`/`SharePayload`/`ShareDecodeResult` are the
  typed payload shapes, plus the optional outdoor parts `ShareOutdoor` (a
  day's `o`), `ShareOutdoorBest` (`ob`) and `ShareLastRoute` (`lr`).
- **`ShareSide`** (`ShareLink.kt`, 1.5.0) — which limb a set was performed
  with, as SHARE-FORMAT's set tuple carries it: **flags bits 1-2**, `0` both,
  `1` left, `2` right, beside bit 0's warmup flag. `ShareSet.side` is optional
  and trailing, and null means both — which is what every set written before
  per-limb tracking means, so nothing has to be guessed at. No new tuple
  position, so a decoder that knows nothing of sides still reads the weight,
  the reps and the volume; a both-sided set still encodes 0 flags and still has
  them trimmed away, so a log with no per-limb sets is byte for byte the link
  this codec wrote at 1.4.0. Bits 1-2 holding `3` — a value this format does
  not define — decodes as both rather than as an invented side.
- **`OutdoorShare`** (`OutdoorShare.kt`) — builds those outdoor parts from
  `OutdoorShareActivity` values: day tuples, all-time bests, the trimmed and
  thinned last route, and the encoded polyline. Pinned to fixtures LIFT web's
  `outdoor.js` wrote; never regenerate them from this code.
- **`NutrientDetails`** / **`ShareNutrients`** (`NutrientDetails.kt`, 1.4.0) —
  saturated fat, sugar and sodium: tracked and shown, never targeted.
  `ShareFood.details` is a food's `fe` entry and `ShareDay.nutrientTotals`
  (`ShareNutrientTotals`) is the day's `fx`, both optional trailing parameters
  so older call sites compile and older payloads round-trip unchanged.
  `ShareNutrients.dayTotals` builds `fx` from a day's foods (per serving ×
  servings, totals only over known values, with counts) and `itemRow` builds
  an `fe` entry with trailing nulls trimmed. Grams to one decimal, sodium to
  whole mg, half-up (`Math.round`). A malformed `fx`/`fe` decodes as null
  without failing the payload; an `fe` whose length disagrees with `f` is
  ignored rather than misaligned. `PlanRecipe.nutrientDetailsPerServing` is a
  plan recipe's `ux`, and `RecipeNutrition` carries the same three as
  optional fields, read from schema.org JSON-LD by `RecipeJsonLd` (sodium
  published in grams becomes milligrams).
- **`PlanLinkCodec`** (`PlanLink.kt`) — the PLAN-FORMAT link codec for
  workout plans (`PlanSet`, `PlanWorkoutExercise`, …).
  PLAN-FORMAT "Sides" (1.6.0): `PlanWorkoutExercise.eachSide` is an
  exercise's `b: 1` (every set done on both sides; anything but `1` is
  false), and `PlanSet.side` is a set's sixth tuple position, SHARE-FORMAT's
  flags byte read as `ShareLinkCodec` reads it — bits 1-2 masked, `3` both,
  bit 0 ignored, missing or junk both. Both optional and trailing, so every
  call site and every plan written before them is unchanged. Decode only:
  the Coach apps own their encoders. `PlanSidesTest` reads
  `fixtures/web-plan-per-side.txt`, a link Coach web's encoder wrote.
- **`CompactEncoding`** — the one envelope both codecs above sit on: raw
  DEFLATE (no zlib wrapper) plus base64url. If you need a third wire codec,
  it goes on this envelope too rather than inventing another one.
- **`DayKey`** — local `yyyy-MM-dd` day keys and arithmetic through
  `LocalDate`, never raw seconds (seconds repeat a day across a DST
  fall-back).
- **`DclPalette`** — the DUGCANLIFT palette as ARGB constants, the one
  source every app's theme colors wrap rather than resampling screenshots.
  `DclPaletteTest` checks it against `palette.json`, a byte-for-byte copy of
  the iOS kit's fixture, so a token that drifts from `LiftCore.Theme` fails
  the build. Rust text uses `ACCENT_TEXT`, not `ACCENT`; sage text uses
  `ACCENT2_TEXT` (`879585` dark, `56664F` light), not `ACCENT2`, whose dark
  `7C8B7A` is 4.40:1 on `SURFACE`. `ACCENT`/`ACCENT2` stay for fills and
  lines. The KDoc has the Material role map.
- **`IngredientParser`** / **`RecipeIngredient`** / **`RecipeNutrition`** —
  recipe/ingredient parsing and macro types, mirrored against the iOS kit's
  parser and both web builds' (Coach web's `coach/parser.js`, LIFT web's
  `app.js`): all four must agree on the same input line. Spelled-out units
  (1.9.0): a unit word written out — "1.5 pounds ground beef", "2 Tablespoons",
  "1 litre" — is read wherever its abbreviation is, in any case and with
  `.`/`,` trimmed as before, and stored as the abbreviation (`lb`, `tbsp`,
  `l`, and so on), so grouping and the count sentinel follow unchanged and no
  line that parsed before parses differently. Not read: `fl oz`, a bare `t`
  or `T`, `c.`, `pt`, `qt`, `stick`. This kit has no per-unit costing; its
  `grams` is set for `g` alone, spelled out or not. Whitespace (1.9.1): every
  whitespace character in a line becomes a plain space before parsing, from
  one set written out in the code — U+0009–U+000D, U+0020, U+00A0, U+1680,
  U+2000–U+200A, U+2028, U+2029, U+202F, U+205F, U+3000, U+FEFF, JavaScript's
  `\s` — rather than `Char.isWhitespace`, so a non-breaking space between the
  unit and the item splits them, and U+001C–U+001F are no longer trimmed as
  whitespace. `rawText` keeps the line exactly as given; the item comes out
  with plain spaces. Fiber (1.10.0): `RecipeNutrition.fiberG` is a `Double?`,
  null for "not known" and never 0, as the iOS kit's `NutritionFacts.fiberG`
  is. `RecipeJsonLd` leaves it null when a page states no `fiberContent` (it
  wrote 0 before), it stays null through `scaled`, and `PlanLinkCodec` reads
  `u`'s fifth number as sent -- every sender writes a number there, so a 0
  stays 0 -- and anything that is not a number as null. A consumer writing `u`
  must still send a number, 0 for unknown: the iOS decoders reject a null in
  `u` and would drop the whole plan.
  One answer for every line (1.10.0): vulgar fractions are
  read ("½ cup", "1½ cups", "1 ½ cups"; the eighteen Unicode names a fraction
  with, and U+2044 as `/`); a quantity must end where its number ends, so
  "1,5 kg", "1,000 g", "1-2 cups", "1 2 eggs" and "2² cups" are not read
  rather than read as their first number; a fraction is whole numbers, every
  number finite; and a trailing run of `.` `,` `:` `;` is trimmed from the
  unit word, nothing from its front, so "2 tbsp: oil" reads `tbsp` and
  ".tbsp" is no longer a unit. All four parsers run dugcanlift-kit's
  `data/ingredient-lines.json`, copied byte for byte with its `.sha256` to
  `liftcore/src/test/resources/fixtures/`; never edit either here, or
  regenerate them from this parser.
- **`Format`** — `Double.trimZeros()`, the one shared numeric-display rule.
- **`DoughFormula`** / **`DoughStyles`** (`Dough.kt`, 1.12.0) — the Dough
  tool's baker's-percentage maths, style table, yeast types, fermentations,
  and every string it shows, shares or saves. Flour is
  `T / (1 + sum of the other percents / 100)` with `T` = pieces x piece
  grams, so `T` stays fixed when the yeast changes; yeast is
  `(style yeast x type factor) x fermentation factor`, in that order.
  Rounding is half-up on the shortest decimal string
  (`BigDecimal.valueOf(v).setScale(n, HALF_UP)`), once, last; shown digits
  group with "," in every locale; saved recipe lines are grams with no
  grouping, and a row that rounds to 0 is left out. A blank, NaN or negative
  percent reads as 0.
- **`RecipeText`** / **`ShoppingListText`** (`CookText.kt`, 1.12.0) — a
  recipe's and a shopping list's Share/Print text. Aisles are given to
  `ShoppingListText`, never matched; there is no `Recipe` overload and no
  list aggregator, which each Android app keeps for itself.
  **`ShoppingAmountFormat`** is the list's amount formatter (two decimals
  half-up, a count bare, units sorted, " + " between), ported from LIFT
  Android's `cookDisplay`. All three are checked against dugcanlift-kit's
  `data/dough-cases.json`, `recipe-text-cases.json` and
  `shopping-text-cases.json`, copied byte for byte with their `.sha256` to
  `liftcore/src/test/resources/fixtures/`; never edit them here, or
  regenerate them from this code.
- **`PlanDayTotals`** (`PlanDayTotals.kt`, 1.13.0) — a planned day's
  calories, protein, carbs and fat for Cook → Plan:
  `lines(meals: List<Figures?>, goal: Figures?)` gives "1640 of 1748 kcal ·
  from 3 of 4 meals" and "Protein 120 of 160 g · Carbs 150 of 167 g · Fat 55
  of 49 g", or nothing when no meal has nutrition. A meal with no nutrition,
  or the all-zero "macros not set" shape (`hasNutrition`; fiber does not
  count), is left out of the sums, never counted as zero; a missing goal or
  one with 0 calories reads totals only. Each number is rounded once, last,
  half-up on the shortest decimal string (`DecimalText`, as Dough), with no
  grouping. `Figures(nutrition, scale)` builds a meal's figures from a
  `RecipeNutrition` times its servings. Checked against dugcanlift-kit's
  `data/plan-day-totals-cases.json`, copied byte for byte with its `.sha256`
  to `liftcore/src/test/resources/fixtures/`; never edit either here, or
  regenerate them from this code. Spec: LIFT superproject
  `docs/superpowers/specs/2026-11-30-plan-day-totals-design.md`.

  **1.12.1:** unparsed text equal to the line's name (trimmed, any case) is
  not printed again, so a line that never parsed reads "[ ] salt to taste",
  not "[ ] salt to taste, salt to taste" (fixture case
  `unparsed-line-reads-once`); and `ShoppingAmountFormat.label` prints an
  empty unit bare, as a count, matching LiftKit 1.19.1, whose SwiftData
  store reads the count sentinel back as "".

- **`ShoppingAisle`** (`ShoppingAisle.kt`, 1.14.0) — the shopping list's
  aisle, the twin of the iOS kit's `ShoppingAisle` and `cook/web/aisles.js`:
  ten aisles in display order with their ids and headings; `of(name, unit)`
  (a can/jar/tin unit is Canned & jarred first; then NFC, lowercase, words,
  the longest table phrase, ties to the latest start, plural s/es dropped; no
  match is Other); `forKey(key, ingredients)` for a derived line;
  `addedItem` / `ofAddedText` for an added line (the parser, then the
  "Name, amounts" shape); `grouped`. `TABLE` is `aisles.js`'s table entry for
  entry. Checked against dugcanlift-kit's `data/aisles-cases.json`, copied
  byte for byte with its `.sha256`; never edit either here.
- **`CookMode`** (`CookMode.kt`, 1.14.0) — Cook mode's paging and scaling,
  the twin of the iOS kit's `CookMode` and `cook/web/cook-mode.js`. A value:
  `next()`, `back()`, `goTo(i)` and `stepServings(delta)` return the new
  state. Blank steps dropped; Next stops at the last step (no wrap); servings
  start at the recipe's own, 0, negative, missing or below 0.001 (the iOS
  kit's blank-servings sentinel) reading as 1, and step by
  1 with a floor of 1; `ingredientLines` is each `RecipeIngredient`'s
  `displayText` with its quantity times `factor`, an unparsed line its raw
  text. Numbers in step text never scale. `IngredientLine` is a typealias of
  `RecipeIngredient`.
- **`RecipeTags`** (`RecipeTags.kt`, 1.14.0) — the tag rule every Cook build
  shares: trimmed, blank dropped, first-typed case kept, one tag per spelling
  ignoring case (locale-free `lowercase()`), order as entered; `lenient` reads
  a backup's `tags` (not an array is none, non-strings dropped); `union` is a
  restore (local first, nothing removed); `chips` is most-used first, ties and
  spellings by code point; `selection(after:)` falls back to All (null) when a
  chip vanishes; `suggestions` for the editor. The rule never cuts; the
  editor stops at `EDITOR_MAX_LENGTH` (40). Storage is each app's own.

- **`PhotoRecipeText`** / **`PhotoPreparation`** (1.14.0) — photo import's
  shared rules. `PhotoRecipeText.join` turns pictures (blocks of lines) into
  the caption box's text: lines trimmed, empties dropped, blocks and pictures a
  blank line apart, at most `MAX_PICTURES` (4); `joinStrips` keeps a line seen
  twice across a strip seam once; `wordAccuracy` is the 0.90 quality bar.
  `PhotoPreparation` is the written recipe Android and the web share
  (dugcanlift-kit `ocr/PREPARATION.md`, numbers in `ocr/preparation.json`):
  Rec. 601 gray, invert below a mean of 127.5, short side at least 1200 px and
  long side at most 3000 px (the cap wins), a picture taller than 2.5 : 1 read
  in 3000 px strips overlapping 100 px, then a 1st-99th percentile stretch.
  Checked against the kit's `ocr/preparation.json` and hand-worked
  `preparation-cases.json`, copied to `fixtures/ocr/` with `ocr-files.sha256`.

- **`FillWeek`** (`FillWeek.kt`, 1.15.0) — Cook's "Fill my week": a plain,
  greedy, one-pass search over the person's own recipes toward a day's goal,
  the twin of the iOS kit's `FillWeek` and `cook/web/fill-week.js`.
  `suggest(Request)` takes today, the plan's days, the chosen slots, the goal
  (`PlanDayTotals.Figures`), the selected tag chip, the library and the week's
  planned meals, and returns the picks (day, slot, recipe id, servings 0.5, 1,
  1.5 or 2) and the counts; `summary(Result)` is the review's opening lines;
  `mealTags` reads the meal-word tags that steer a slot. A recipe without
  macros (or the all-zero shape) is counted, never picked. Once a day, twice a
  week, planned meals included; days before today skipped; ties broken by
  uses, servings nearer 1, fewer servings, name, then id, both lowercased in
  code-point order. Nothing here says "best" or grades a day.
- **`CopyName`** (`CopyName.kt`, 1.15.0) — a duplicate's name: "Chili copy",
  "Chili copy 2", the Finder's rule, compared trimmed and ignoring case; a
  trailing " copy" or " copy N" is dropped first, so a copy of a copy is never
  "copy copy"; a blank name is "Untitled".

  Both are checked against dugcanlift-kit's `data/fill-week-cases.json` and
  `copy-name-cases.json`, copied byte for byte with their `.sha256`; never
  edit either here. Spec: LIFT superproject
  `docs/superpowers/specs/2026-12-02-cook-fill-week-drag-collections-duplicate-design.md`.

### Train (1.15.0)

Spec: LIFT superproject
`docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`.
Number text is trimmed (at most two decimals); volume is whole and grouped
with "," in every locale. Each is checked against its dugcanlift-kit fixture,
copied byte for byte with its `.sha256` to
`liftcore/src/test/resources/fixtures/`: `warmup-cases`, `deload-cases`,
`personal-bests-cases`, `effort-cases`, `split-picks-cases` (over the kit's
`splits.json`, copied the same way) and `tape-sites`. Never edit them here, or
regenerate them from this code.

- **`WarmupRamp`** — the bar for 10, then 40% x 5, 60% x 3, 80% x 2, each
  through the app's own "heaviest load at or under" (plates, dumbbells owned,
  or whole steps); a step is kept only above 0, above the last kept, and below
  the working weight. `line` is "Warmups for 225 lb: 45 x 10 · 95 x 5 · ...".
- **`DeloadRule`** — a lighter week: suggested when at least two eligible
  lifts (4+ sessions, one in the 14 days ending today) have not beaten their
  best in 3 sessions and are at least half the eligible ones, not while
  snoozed, and only when today is at least 28 days after the last one ended. `weight` is
  `floor(top x 0.9 / step) x step`, `sets` half the straight sets rounded up,
  and `line` the next-weight line during one.
- **`PersonalBests`** — heaviest, most reps at a weight already lifted, and
  most volume, each against every earlier day; warm-ups
  (`LoggedSet.isWarmup`) and sets under 1 rep are not read; weights compared
  at 0.25, volume as a whole number; a first session and a tie say nothing.
  Never stored.
- **`Effort`** / **`EffortScale`** — RPE or RIR (10 - RPE) text, labels and
  the RPE to store for a typed value. Storage stays RPE.
- **`StarterSplitPicker`** — the strength splits in `splits.json` (its
  `splits` list), needs derived from the exercises' equipment, and the ones
  that fit a day count and what a gym lacks.
- **`TapeSite`** — the 13 tape sites with their wire codes and backup names;
  inches, always, rounded to 0.01. `ShareDay.tape` is a day's `tm` in
  `ShareLink.kt`: written in site order, read leniently (not an object, an
  unknown code or a value that is not a finite number above 0 is dropped,
  never the day), and a day holding only `tm` is still a day.

Everything here stays boring and is covered by its own tests in
`liftcore/src/test/` — a change reaches every consumer app with no way for
any one of them to opt out.

### Muscle figure and stretch finder (1.18.0)

`MuscleFigure` (`MuscleFigure.kt`) is the same drawn front and back body the Swift kit and the web
apps carry: `liftcore/src/main/resources/muscle-figure.json`, byte for byte, with its `.sha256`
under `src/test/resources`; never edit either here. `MuscleRegion` names the 17 regions as the
exercise dictionary names primary muscles and `resolve`s a name forgivingly. `MuscleShading.ofWorked`
and `ofSets` give each region a tint from 0 to 1 (sets use count over the largest, floor 0.25), and
`describeWorked` / `describePrimary` give the text equivalent ("Worked: glutes, quadriceps"), with
the words passed in as `MuscleFigureWords` like every other kit sentence. `StretchFinder.stretches`
lists the `stretching` category, optionally for one region. The kit draws nothing itself; the apps
render the path strings with Compose. A stretch is an ordinary exercise, so no wire or backup format
changes. Shaded, never graded.

### Words (another language)

`liftcore` writes English. Every function that puts words on screen (cook mode's step label,
a shared recipe or shopping list, the Dough tool, fill my week, day totals, the lighter week,
new bests, warm-ups) takes an optional `words` argument (`Words.kt`), which an app fills from its
own `strings.xml`; the defaults are the English the shared fixtures pin. A saved dough's ingredient
lines, `CopyName`'s "copy", unit symbols and every wire value stay English.

## What's in `liftmap` (1.11.0)

`liftmap` is an **Android library** (AGP, Compose, MapLibre
`android-sdk-opengl` 13.7.1), the Kotlin twin of the Swift kit's
`LiftMapCore` / `LiftMap`: the same names, numbers, SQL schema and on-screen
words. It draws a run over streets the person downloaded, and nothing else.

- **`StreetTiles` / `StreetAreaPlan`** -- tile maths and what a download
  covers: a wide layer (zoom 0-10, 100 km) and a detail layer (zoom 11-14,
  10, 25 or 50 km; `forRoute` grows a route's bounds by 2 km).
- **`StreetStore`** -- every area in one MBTiles file,
  `filesDir/liftmap/streets.mbtiles`, on `androidx.sqlite`'s bundled driver,
  journal mode DELETE (MapLibre opens it read-only). Deleting an area keeps
  tiles another area owns; an unfinished download is not an area; `revision`
  goes up when an area finishes or is deleted. Each app excludes the file from
  Android backup in its own `data_extraction_rules.xml`.
- **`MapStyle`** -- the shared styles filled with `mbtiles://` and
  `asset://` glyph URLs. No server is named; a map is only ever built with
  `Style.Builder().fromJson`.
- **`MapDownload`** -- **the one request**: OpenFreeMap's TileJSON and tiles,
  https on `tiles.openfreemap.org` only (redirects included), four at a time,
  `User-Agent: LIFT-maps/1`, no cookies, and only when the person starts it.
- **`MapNetworkGuard`** -- tells MapLibre it is offline and hands it an HTTP
  client that refuses every call.
- **`RouteMap`**, **`MapsCard`**, **`StreetsSheet`** -- the route over the
  streets (or the app's own canvas, passed as `fallback`, when no area covers
  it), the Maps settings card, and the download sheet. Their words are in
  `liftmap`'s own string table (`res/values/strings.xml`, every name
  `liftmap_*`), so they follow the app's language, a per-app language
  included; `values-es` is a first pass not yet reviewed by LIFT's testers.
  `MapsText` keeps the English as plain strings, and `MapsResourcesTest`
  fails if the table and `MapsText` drift apart.

**Writes pause maps, by handshake.** Every write to the store goes through
a writer -- `MapDownload.download` / `resume`, the download sheet, and
`StreetStore.removeArea` -- which raises the store's gate (`writing`) first,
then waits for every open map to close (`awaitMapsClosed`: `mapsOpen` back to
0, or 2 s), and only then writes; the gate comes down in a `finally`, however
the write ends. While the gate is up a map cannot even open: the store refuses
it under the same lock, so it draws the line and tries again when the gate
comes down. After the 2 s timeout nothing keeps a stuck map and the writer
apart (`busy_timeout` cannot: the two use different SQLite libraries), which
is why the timeout is only for a map that never closes, and why the on-device
check below matters.
A delete and a cancelled download's cleanup run on the store's own
long-lived scope, so leaving the screen while they wait never drops them. While
the gate is up every `RouteMap` draws the plain line, which disposes its
MapView, and a map counts itself closed only after that MapView's
`onDestroy`. When the write ends the map is made again from the file as it now
is. The writing calls (`put`, `beginArea`, `finishArea`, the synchronous
`deleteArea`, the constructor) are internal, so nothing outside the module
can write past the gate, and `StreetStore.standard(ctx)` is the only way an
app gets a store (one per file). Disposing a MapView stops MapLibre's reads;
MapLibre may still keep an idle connection to the file open, which reads
nothing.

On Android the handshake is load-bearing: the store writes through
androidx's bundled SQLite and MapLibre reads through its own native SQLite,
two different libraries in one process, and POSIX file locks do not exclude
each other within a process, so SQLite itself keeps nothing apart.
Not yet checked on a device: open a run's map, start an Update from the Maps
card, and watch for crashes or blank tiles while it runs and after it
finishes.

`liftmap/src/main/assets/map/` holds dugcanlift-kit's styles and fonts from
its `map/`, with the matching lines of its `map-files.sha256` (the kit's
manifest also lists web files this module does not carry). All 256 glyph
ranges ship: the five that hold glyphs, and an empty file for each of the
rest, because MapLibre never draws a tile still waiting on a range whose file
is missing. `SharedMapFilesTest` pins the files to those lines, so copy files
and lines over together and never edit them here. `NoNetworkTest` fails the
build if network code or an `http` literal appears outside `MapDownload.kt`,
OkHttp outside `MapNetworkGuard.kt`, or a style is loaded from anything but a
`Style.Builder` of local JSON.

## What's in `liftocr` (1.14.0)

`liftocr` is an **Android library**: "Import from a photo" on Android. Apps
only, and it adds about 7.5 MB (arm64-v8a) / 5.5 MB (armeabi-v7a) of native
code plus 2 MB of language data to an APK (`liftocr/VENDOR.md`).

- **`TesseractRecipeReader`** -- `text(uris)` decodes up to four Photo Picker
  pictures, prepares each with `PhotoPreparation`, reads it with Tesseract
  (Tesseract4Android 4.9.0, LSTM only, `PSM_AUTO`, `eng` from `tessdata_fast`
  bundled here) strip by strip, and joins with `PhotoRecipeText`. Nothing is
  stored or sent; the language data is copied once to
  `noBackupFilesDir/liftocr/tessdata/` and checked by size and hash. `close()`
  frees Tesseract.
- **`PhotoDecoding`** -- upright decoding: `ImageDecoder` on API 28+, EXIF
  rotation by hand on 26-27, sampled so neither side exceeds 6000 px.

No permission and no network code (`NoNetworkTest`). It depends on `liftcore`
at compile time only, as `liftmap` does, so an app links `liftcore` itself.
`ReadingQualityTest` runs on an emulator in CI: the kit's three synthetic
pictures at 0.90 word accuracy, a rotated photo, a tall screenshot in strips.
Tesseract4Android is on JitPack, not Maven Central; see `liftocr/VENDOR.md`.

## Coordinates

Through 1.10.0 this repo published one module, and consumers depended on it as

```kotlin
implementation("com.github.dougray:dugcanlift-kit-android:<tag>")
```

-- the **repository's** name, which is how JitPack serves a single-module
build whatever the module calls itself (`liftcore`).

From 1.11.0 there are **two** published modules, `liftcore` (pure JVM) and
`liftmap` (an Android library that brings MapLibre, about 11 MB per ABI).
JitPack serves a multi-module build per module, as far as is known in the form

```kotlin
implementation("com.github.dougray.dugcanlift-kit-android:liftcore:<tag>")
implementation("com.github.dougray.dugcanlift-kit-android:liftmap:<tag>")
implementation("com.github.dougray.dugcanlift-kit-android:liftocr:<tag>")   // 1.14.0+
```

Confirm the exact coordinates at tag time with a throwaway tag (build it on
JitPack and resolve both from a consumer) before any app pins them. The
repo-level coordinate above may now aggregate both modules, which would pull
MapLibre into anything that depends on it; depend on each module by its own
coordinate rather than relying on that.

## Versioning: pin exact, always

Both LIFT Android and Coach Android pin an **exact** release tag of this
repo — never a branch, never `SNAPSHOT`, never a version range. Bump
deliberately in each consumer's `build.gradle.kts` when picking up a new
release; never let Gradle pick a version for you. A range or branch
dependency means a consumer's behavior can change on a rebuild with no
commit in that consumer's own history to point at — exactly the failure
mode an exact pin exists to rule out.

`liftcore/build.gradle.kts`'s `version` is read from the `KIT_VERSION`
Gradle property (or environment variable), defaulting to `0.1.0-SNAPSHOT`
when neither is set — that default is for a local, unpublished build only
and should never appear in a consumer's dependency line.

## Cutting a release

1. Land the change on `main` and confirm `./gradlew test` is green.
2. Tag it with the version consumers will pin — semver, no `v` prefix, e.g.:
   ```bash
   git tag 1.1.0
   git push origin 1.1.0
   ```
3. JitPack builds on first request, not on push: either visit
   `https://jitpack.io/#dougray/dugcanlift-kit-android/1.1.0` once to trigger
   and confirm the build succeeds, or just let a consumer's Gradle sync be
   the first request — but check the JitPack build log if that sync fails,
   rather than assuming the consumer's own config is wrong.
4. Bump the pin in each consumer (`coach-android/app/build.gradle.kts`,
   `LIFT/android/app/build.gradle.kts`) to the new tag, deliberately, in its
   own commit.

There is no `main`-branch "latest" consumers should ever depend on — a tag
is the only thing that is safe to pin.

## Local development against a checkout

Working on the kit and a consumer at the same time without publishing a tag
for every iteration: in the consumer repo's `local.properties` (gitignored,
not committed), add

```
kitPath=../dugcanlift-kit-android
```

(path relative to that consumer's Gradle root — `coach-android`'s is one
level up; `LIFT/android`'s needs an extra `../`). The consumer's
`settings.gradle.kts` turns that into an `includeBuild` with a dependency
substitution for **each** module the consumer uses, so the local projects win
over the JitPack artifacts with no network resolution and no tag needed:

```kotlin
includeBuild(kitPath) {
    dependencySubstitution {
        substitute(module("com.github.dougray.dugcanlift-kit-android:liftcore")).using(project(":liftcore"))
        substitute(module("com.github.dougray.dugcanlift-kit-android:liftmap")).using(project(":liftmap"))
    }
}
```

(use whichever coordinates the consumer actually pins -- see Coordinates; a
consumer still on the repo-level coordinate maps that one to `:liftcore`).
`:liftmap` is an Android library, so the included build needs the Android
SDK. Remove the line (or delete the file)
to go back to building against the pinned tag. This only works if the local
`dugcanlift-kit-android` checkout is a sibling directory at the path given;
it does not fetch or clone anything itself.

## Local commands

```bash
./gradlew test                              # run tests (both modules; :liftmap needs the Android SDK)
./gradlew :liftcore:publishToMavenLocal :liftmap:publishToMavenLocal   # publish to ~/.m2
```

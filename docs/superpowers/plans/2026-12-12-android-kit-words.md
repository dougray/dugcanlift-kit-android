# The Android kit's words

The open follow-up of build plan item 14 (LIFT superproject,
`plans/2026-10-28-build-plan.md`): `liftcore` is pure JVM and its words are
pinned by the shared fixtures, so Spanish users of LIFT Android and Coach
Android read its text in English. Spanish rules:
`specs/2026-12-05-languages-design.md` and the glossary beside it.

## Seam

Each function that writes words takes an optional `words` argument
(`Words.kt`). Every default is the English the fixtures pin, so output without
it is unchanged. A sentence with a count is a function, so the app uses its
platform's plural rules. Each app fills the classes from `strings.xml`
(`KitWords.kt`), with `values-es` marked for the testers' review as the rest of
that file is. Spanish wording is the Swift kit's String Catalog.

| Words class | Writes |
|---|---|
| `CookModeWords` | "Step 3 of 8" |
| `RecipeTextWords`, `ShoppingTextWords` | a shared or printed recipe and shopping list |
| `DoughWords` | the Dough table, summary, shared text, a saved dough's title and steps |
| `FillWeekWords` | the review's opening lines |
| `PlanDayTotalsWords` | a planned day's two lines |
| `DeloadWords`, `PersonalBestsWords`, `WarmupWords` | LIFT's lighter week, new bests and warm-ups |

Plain enum names (`ShoppingAisle.title`, `TapeSite.label`) and fixed sentences
(`CookMode.NO_STEPS`, `DeloadRule.TITLE`) need no seam: the apps map them.

## Left English

- A saved dough's ingredient lines ("1545 g bread flour"): `IngredientParser`
  reads them back, and the aisle table and food search match their words. The
  iPhone and web builds do the same.
- `CopyName`'s "copy" and "Untitled": they are stored names, the suffix is
  parsed again, and the iPhone and web builds keep them English.
- Unit symbols, "RPE", "RIR", and every wire and backup value, including the
  share link's "A LIFT user" and "Unnamed client" fallbacks.
- `liftocr` puts no words on screen. `liftmap` already has a string table.

## CI/CD checks

Where: GitHub Actions on each pull request (all three repos are public).
Green means every job below passes; a CodeQL alert on a changed line counts as
new even when it is on main already, and dismissing one is Doug's call.

| Repo | `ci.yml` | `security.yml` and dependencies |
|---|---|---|
| dugcanlift-kit-android | "Test and publish dry run" (`./gradlew test --rerun`, then `publishToMavenLocal` for the three modules) and "liftocr on an emulator" | gitleaks, homelab and personal identifiers, osv-scanner, CodeQL (java-kotlin, actions); `dependency-review.yml` |
| dugcanlift-lift | "Test, lint, assemble", with the `MissingTranslation` lint | the same |
| dugcanlift-coach-android | "Test, lint, assemble", with the `MissingTranslation` lint | the same |

Also required: every fixture and `.sha256` in the kit stays byte for byte, and
in each app `KitWordsTest` holds the English words equal to the kit's own.

## Order

1. Merge the kit PR and tag a release (Doug).
2. Re-pin both app PRs from the commit hash to that tag, let CI run again, then
   merge. An app PR is not merged while it names a commit.

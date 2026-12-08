# e-Baiboly « Ancien » — instructions pour Claude Code

Native Java copy of the e-Baiboly React Native app for Android 1.6–6.0
(`com.ebaiboly.ancien`, minSdk 4). Full guide, status and next lots:
`android-legacy/GUIDE-LOCAL.md` (French). Checklist: `docs/legacy-parity.md`.
Visual spec: `docs/legacy-ui-spec.md`.

## Rules from the maintainer
- Work only on branch `claude/android-legacy-support-9i50t3`. Never commit,
  merge or push to `main`, never run workflows on `main`, no pull request
  unless asked. Don't touch the `ios-build` / `ios-testflight` workflows.
- One small lot at a time: finish, build, test, update
  `docs/legacy-parity.md` and section 6 of the guide, commit, push, summarize
  in French. Then stop and wait, unless the maintainer told you to chain the
  lots. Split a big lot (9a, 9b, ...). Roadmap: section 8 of the guide.
- The site release workflow runs on `main`: never merge or launch it without
  the maintainer's explicit go-ahead.
- Same features and same look as the RN app, nothing left out. Read the RN
  screen in `src/` first and cite it in the Java class comment. Released
  only when every row of `docs/legacy-parity.md` is ✔.
- No network below Android 4.1.
- Talk to the maintainer in French.
- Two Claude sessions (local VS Code and cloud) take turns on this branch.
  Follow `android-legacy/RELAIS.md`: pull before starting, push after every
  step that compiles, and update its « État du relais » before handing over.

## Code
- Pure Java, framework APIs only: no AndroidX, no native code. Guard newer
  APIs with `Build.VERSION.SDK_INT`. No `View.setAlpha` (use AlphaAnimation
  with fillAfter), no `AbstractMap.SimpleEntry`, no `JSONArray.remove`.
- User data in SharedPreferences "ancien" under the RN app's own keys and
  JSON (`Store.java`, `Notes.java`, `Marks.java`).
- Logic that must match RN exactly gets a fixture script running the real
  RN code (`scripts/*Fixtures.mjs`, `node --experimental-strip-types`) and a
  JUnit test in `app/src/test`.

## Commands (from the repo root)
```
yarn install --frozen-lockfile
yarn build:legacy-db
cd android-legacy && ./gradlew assembleDebug testDebugUnitTest
```
yarn only, never npm.

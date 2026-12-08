# Continuer e-Baiboly « Ancien » sur ton ordinateur (Claude Code dans VS Code)

Ce guide permet de reprendre le chantier « e-Baiboly sur toutes les versions
d'Android » sur ton ordinateur, avec Claude Code dans VS Code, au point exact
où la session cloud l'a laissé (8 décembre 2026, lot 8c terminé).

Tout ce qui concerne e-Baiboly tient dans **un seul dossier `e-Baiboly`** :
le dépôt Git, avec l'appli React Native, la version Ancien
(`android-legacy/`), la documentation (`docs/`) et les scripts (`scripts/`).

---

## 1. Récupérer le travail dans un dossier `e-Baiboly`

Le travail est sur la branche **`claude/android-legacy-support-9i50t3`** de
`arotiana137-51/e-baiboly`. La branche `main` n'a pas été touchée.

Dans un terminal (PowerShell, Terminal macOS ou Linux), place-toi là où tu
veux le dossier (par exemple tes Documents), puis :

```
git clone -b claude/android-legacy-support-9i50t3 https://github.com/arotiana137-51/e-baiboly.git e-Baiboly
cd e-Baiboly
code .
```

`code .` ouvre le dossier dans VS Code. Si tu as déjà un clone de
`e-baiboly`, tu peux au lieu de ça faire, dans ce clone :

```
git fetch origin claude/android-legacy-support-9i50t3
git switch claude/android-legacy-support-9i50t3
```

Avant de travailler, vérifie toujours la branche (`git branch --show-current`).
Elle doit afficher `claude/android-legacy-support-9i50t3`, pas `main`.

## 2. Outils à installer

| Outil | Version | Pour |
|---|---|---|
| Git | récente | cloner et pousser |
| Node.js | 20 | scripts (`yarn build:legacy-db`, fixtures) ; les scripts de fixtures veulent Node 22.6+ (`--experimental-strip-types`, `node:sqlite`) |
| Yarn | 1.x (`npm i -g yarn` une seule fois, puis plus jamais npm dans le projet) | dépendances : le projet est **yarn uniquement** |
| JDK | 17 (Temurin) | Gradle |
| Android Studio ou Android SDK en ligne de commande | SDK 35, build-tools récents ; variable `ANDROID_HOME` | compiler l'APK, émulateurs |
| VS Code + extension **Claude Code** | | continuer avec Claude |

Les vieux émulateurs (API 19, 23) se créent dans Android Studio
(Device Manager), en image x86. Un vrai vieux téléphone reste le meilleur
test : active le « débogage USB », puis `adb install`.

## 3. Compiler, tester, essayer

Depuis le dossier `e-Baiboly` :

```
yarn install --frozen-lockfile
yarn build:legacy-db
cd android-legacy
./gradlew assembleDebug          # Windows : gradlew.bat assembleDebug
./gradlew testDebugUnitTest      # tests de parité avec l'appli RN
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

- `yarn build:legacy-db` construit `dist/legacy-db/` (bases Bible et
  cantiques lisibles par le SQLite d'Android 1.6) à partir des bases de
  développement versionnées. Sans ça, Gradle s'arrête avec « Missing
  dist/legacy-db ».
- Les tests JVM (`SearchParityTest`, `ReaderTextTest`) comparent le Java avec
  ce que le code RN lui-même produit. Les résultats attendus sont dans
  `android-legacy/app/src/test/resources/`. Ils se régénèrent avec :

```
node --experimental-strip-types scripts/searchParityFixtures.mjs
node --experimental-strip-types scripts/readerTextFixtures.mjs
```

  Régénère-les quand le code RN correspondant change, puis relance les tests.
- La CI GitHub (workflow « Android Ancien build ») fait la même chose à
  chaque push sur la branche. Elle fait aussi des captures d'écran sur API
  19, 23 et 34 (l'émulateur API 19 ne démarre jamais en CI : c'est un
  problème d'émulateur, pas de l'appli).

## 4. Règles du projet (à respecter, et que Claude doit respecter)

Ce sont les règles fixées par le mainteneur pendant le chantier :

1. **Ne jamais toucher `main`.** `main` contient l'appli React Native avec
   toutes ses fonctions et corrections. Tout se fait sur
   `claude/android-legacy-support-9i50t3`. Pas de fusion vers `main`, pas de
   workflow lancé sur `main`, pas de pull request, sauf demande explicite.
2. Ne pas modifier les workflows `ios-build` et `ios-testflight`.
3. **Petits lots** : un lot à la fois, terminé, testé, committé, poussé,
   puis on s'arrête et on attend le feu vert (« tu vas pas bouffer tout le
   token tout d'un coup »). Un lot trop gros se découpe (7a/7b, 8a/8b/8c).
4. **Même fonctions, même aspect** que l'appli RN, « sans en enlever un ».
   La version Ancien n'est publiée qu'une fois **toutes** les lignes de
   `docs/legacy-parity.md` à ✔.
5. Pas de réseau sous Android 4.1 (corrections de texte par nouvel APK,
   signalement par SMS ou e-mail).
6. Les tests se font en CI (choix du mainteneur, « option 2 ») ; en local,
   tu peux aussi lancer `./gradlew testDebugUnitTest`.
7. Le texte biblique reste MG1865 : voir la section « Bible text
   corrections » du `CLAUDE.md` à la racine.

## 5. Comment est faite la version Ancien

- **Java pur**, API du framework seulement : pas d'AndroidX, pas de code
  natif, `minSdk 4` (Android 1.6). Applicationid `com.ebaiboly.ancien`.
- Toute API récente passe par un test `Build.VERSION.SDK_INT` (par ex.
  `setJustificationMode` ≥ 26, `setStatusBarColor` ≥ 21,
  `setFitsSystemWindows` ≥ 14). Opacité : `AlphaAnimation` avec
  `fillAfter` (pas `View.setAlpha`, API 11). Pas de
  `AbstractMap.SimpleEntry` (API 9), pas de `JSONArray.remove` (API 19).
  Utiliser `setBackgroundDrawable`, `commit()`, `FILL_PARENT`.
- Les tailles et couleurs viennent de `docs/legacy-ui-spec.md` (tiré du
  code RN). Chaque écran Java cite dans son commentaire le fichier RN qu'il
  reproduit.
- Les données utilisateur sont dans les SharedPreferences `"ancien"`, sous
  **les mêmes clés et le même JSON que l'appli RN** :
  `favorites_verses`, `favorites_hymns`, `bible_history`, `hymn_history`,
  `notes_v1`, `chapterMarks:<livre>:<chapitre>`, `hymnMarks:<id>`.
- Quand une logique RN doit être reproduite à l'identique (recherche, texte
  du lecteur, surlignage), on ajoute un script qui fait tourner **le vrai code
  RN** et écrit des résultats attendus, et un test JUnit qui compare.

### Carte des fichiers (`android-legacy/app/src/main/java/com/ebaiboly/ancien/`)

| Fichier | Rôle | Équivalent RN |
|---|---|---|
| `MainActivity.java` | Accueil : lecteurs Bible et cantiques, barre du haut, pilule du bas, notes et marques dans le lecteur | `MainScreen.tsx`, `BibleReaderView`, `HymnReaderView` |
| `BibleSelectActivity`, `HymnSelectActivity` | Sélection livre / chapitre / verset, clavier des cantiques | sélections |
| `GlobalSearchActivity`, `VerseListActivity`, `Search.java`, `Background.java` | Recherche | `GlobalSearchScreen`, `useBibleSearch`, `useHymnSearch` |
| `FavoritesActivity`, `HistoryActivity`, `Store.java` | Favoris, historique | `FavoritesScreen`, `HistoryScreen` |
| `Notes.java`, `NoteBubble.java`, `NotesActivity.java`, `UndoBar.java` | Notes | `NotesContext`, `NoteBubble`, `NotesScreen`, `UndoBar` |
| `VerseText.java`, `ReaderText.java`, `Marks.java`, `Highlighter.java` | Texte du lecteur, sélection, surlignage | `bibleTextUtils.tsx`, `chapterMarks.ts`, `HighlightBubble.tsx` |
| `ActionSheet.java` | Feuille d'actions d'un verset ou d'une strophe | `VerseActionPopover`, `HymnActionPopover` |
| `Menu.java`, `MenuIcons.java`, `Icons.java`, `SegmentedToggle.java`, `BottomNav.java` | Menu, icônes dessinées, contrôles | composants |
| `Palette.java`, `Ui.java` | Couleurs, tailles, petits outils d'interface | thème, `Typography.ts` |
| `Db.java`, `BookNames.java`, `Hymnals.java` | Bases, noms de livres, recueils | services |

Autres fichiers utiles :
- `docs/legacy-parity.md` : la liste d'égalité, une ligne par écran ou
  fonction, avec son lot et son état (☐ / ◐ / ✔). **C'est le tableau de bord
  du chantier.**
- `docs/legacy-ui-spec.md` : la spécification visuelle.
- `scripts/buildLegacyDatabases.js`, `scripts/searchParityFixtures.mjs`,
  `scripts/readerTextFixtures.mjs`.
- `.github/workflows/android-legacy.yml` : la CI de la version Ancien.
- Côté Android 7+ (même appli RN, en APK sur le site) : saveur
  `-Pdistribution=direct`, `yarn build:direct`, `yarn build:download-page`,
  `docs/download/`, workflow manuel `android-site-release.yml` (voir la
  section « Distribution outside Google Play » du `CLAUDE.md` racine).

## 6. Où en est le chantier (8 décembre 2026)

Fait et poussé (CI : compilation et tests OK, pas de plantage au démarrage
sur API 23 et 34) :

| Lot | Contenu | Dernier commit |
|---|---|---|
| 1–4 | APK « direct » Android 7+, mise à jour depuis le site, page de téléchargement, workflow de publication (jamais lancé : il faut les secrets `ANDROID_KEYSTORE_*`) | |
| 5 | `docs/legacy-parity.md`, `yarn build:legacy-db` | |
| 6 | Accueil, lecteurs, sélection, menu, mode sombre, glisser entre modes, animations | ba9c0a4 |
| 7a / 7b | Recherche (mêmes résultats que RN sur 84 recherches), écran de recherche, liste de versets | 367bc84 |
| 8a | Favoris, historique, feuille d'actions | 58d2e18 |
| 8b | Notes : bulle, marques dans le lecteur, écran Naoty, annulation | 1fc5203 |
| 8c | Texte du lecteur identique au RN, surlignage (appui long, couleurs, B / I / U, Fafao) | a385d3b |

Restes connus (aussi listés dans `docs/legacy-parity.md`) :
- Lot 6 : interrupteurs Jesosy/Jesoa et soleil/lune animés, mode
  « téléphone lent », captures côte à côte à valider par le mainteneur.
- Lot 8 : poignées pour ajuster une sélection ; le verset qui remonte
  au-dessus de la feuille d'actions ; toucher la barre de marge d'une note ;
  vérifier sur un vrai téléphone le clavier dans la bulle de note.
- À valider par le mainteneur : le mot « Adika » (copier) dans la bulle, le
  format de date de l'historique (`7 Des 2026 14:03`), les abréviations de
  mois, le message « Ho avy tsy ho ela amin'ity version ity. ».
- Les captures CI ne montrent que l'accueil : les autres écrans n'ont pas
  encore été vus en image.
- QR codes sur la page de téléchargement.

Lots suivants : **9** mode culte ; **10** dictionnaire et références
croisées (et références cliquables dans le texte) ; **11** Teny ho anao,
situations de vie, divers ; **12** rappel de lecture ; **13** widget verset
du jour ; **14** personnalisation, partage en image, signalement, tutoriels,
à propos ; **15** mise à jour depuis le site et correctifs de texte par
Internet (Android 4.1+).

## 7. Démarrer Claude Code dans VS Code

1. Ouvre le dossier `e-Baiboly` dans VS Code, puis le panneau Claude Code.
2. Claude lit automatiquement `CLAUDE.md` (racine) et
   `android-legacy/CLAUDE.md` (règles de la version Ancien).
3. Premier message conseillé :

> Lis android-legacy/GUIDE-LOCAL.md et docs/legacy-parity.md. On continue
> la version Ancien sur la branche claude/android-legacy-support-9i50t3,
> sans toucher main. Fais le lot 9 (mode culte) en petits morceaux, compile
> avec ./gradlew assembleDebug et lance les tests, puis commit, push et
> arrête-toi.

4. Pour chaque lot : Claude lit d'abord le code RN de l'écran (dans `src/`),
   le reproduit en Java, met à jour `docs/legacy-parity.md`, compile, teste,
   commit et pousse sur la branche, puis s'arrête.

La mémoire cloud de Claude Code (les notes de la session cloud) n'est pas
lue par Claude Code sur ton ordinateur : ce guide et `docs/legacy-parity.md`
en tiennent lieu. Mets-les à jour à la fin de chaque lot.

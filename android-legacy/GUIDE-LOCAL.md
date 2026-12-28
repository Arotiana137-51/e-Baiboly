# Continuer e-Baiboly « Ancien » sur ton ordinateur (Claude Code dans VS Code)

Ce guide permet de reprendre le chantier « e-Baiboly sur toutes les versions
d'Android » sur ton ordinateur, avec Claude Code dans VS Code, au point exact
où la session cloud l'a laissé (8 décembre 2026, lot 8c terminé).

Tout ce qui concerne e-Baiboly tient dans **un seul dossier `e-Baiboly`** :
le dépôt Git, avec l'appli React Native, la version Ancien
(`android-legacy/`), la documentation (`docs/`) et les scripts (`scripts/`).

## 0. Tout-en-un : Claude clone et continue tout seul

Le prompt le plus complet, avec tout le contexte du chantier, est dans
`android-legacy/PROMPT-CLAUDE-LOCAL.md`. Le message court ci-dessous suffit
aussi, puisqu'il fait lire ce guide.

1. Crée un dossier vide **`e-Baiboly`** et ouvre-le dans VS Code
   (Fichier → Ouvrir le dossier).
2. Ouvre le panneau **Claude Code** et colle ce message :

> Dans ce dossier vide, clone le projet avec
> `git clone -b claude/android-legacy-support-9i50t3 https://github.com/arotiana137-51/e-baiboly.git .`
> puis lis `android-legacy/GUIDE-LOCAL.md`, `android-legacy/CLAUDE.md`,
> `CLAUDE.md` et `docs/legacy-parity.md`. Vérifie les outils de la section 2
> du guide et dis-moi ce qui manque. Ensuite `yarn install --frozen-lockfile`,
> `yarn build:legacy-db`, puis dans `android-legacy` :
> `./gradlew assembleDebug testDebugUnitTest`. Si tout passe, continue le
> chantier en suivant la feuille de route de la section 8 du guide, lot par
> lot, sur la branche `claude/android-legacy-support-9i50t3` uniquement, sans
> jamais toucher `main`. À la fin de chaque lot : compile, teste, mets à jour
> `docs/legacy-parity.md` et la section 6 du guide, commit, push, puis fais-moi
> un résumé en français. Enchaîne le lot suivant seulement si je réponds
> « continue ».

   Si tu veux qu'il enchaîne tous les lots sans s'arrêter, remplace la
   dernière phrase par : « Enchaîne les lots jusqu'à la fin, sans attendre ma
   réponse entre deux lots ; arrête-toi seulement sur une question que toi
   seul ne peux pas trancher. »
3. Laisse Claude exécuter les commandes. Il demandera la permission ; tu
   peux répondre « Oui, toujours » pour `git`, `yarn`, `./gradlew`, `node`,
   `adb`.

Les sections suivantes expliquent ce que Claude fera, pour que tu puisses le
suivre ou le faire toi-même.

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
  Les autres scripts du même genre : `scripts/dictionaryFixtures.mjs` et
  `scripts/tenyHoAnaoFixtures.mjs` (ce dernier écrit aussi les plans dans
  `android-legacy/app/src/main/assets/life-situations.txt`).
- Sous Windows (Git Bash) : les scripts de fixtures marchent depuis le lot 8d.
  Pour `adb shell` avec un chemin `/sdcard/...`, préfixe la commande avec
  `MSYS_NO_PATHCONV=1`, sinon Git Bash réécrit le chemin.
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

## 6. Où en est le chantier (10 décembre 2026)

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
| 8d | Poignées de sélection, toucher la barre de marge d'une note, verset ou strophe qui remonte au-dessus de la feuille d'actions ; corrigés en route : feuille d'actions vide, clavier de la bulle de note, scripts de fixtures sous Windows | ddfe656 |
| Correctif | Texte justifié coupé à droite sur Android 8+ (`Ui.justify`, découpage simple) | e33c741 |
| 9a | Mode culte : `CultMode` (règles + stockage RN, `CultModeTest`), écran de la liste `CultModeActivity` (menu « Fotoam-pivavahana »), `SwipeRow` partagé, icône Bible | d74309b |
| 9b | Lecture dans le lecteur : entrée courante → lecteur (plage même d'un verset, titre « :16 »), barre de progression, ⏮ ■ ⏭ (`CultPlayer`), `ColorMath` (accentShade testé contre RN). Essayé sur émulateur API 34 | f7e7e2b |
| 10a | Références croisées (« Jereo ny concordance ») dans `SheetDialog`, port réutilisable de `SheetModal` | 45ca944 |
| 10b | Dictionnaire : logique identique au RN (`Dictionary.java`, `BibleRefs.java`, `DictionaryParityTest`, `scripts/dictionaryFixtures.mjs`), écran de liste et écran d'entrée | 5a5fe77 |
| 10c | Références « (Isaia 7:14) » cliquables dans le texte du lecteur (`BibleRefs.parseInline`, `VerseView.refAt`) | bdf5629 |
| 11a | Fanekem-pinoana (`MiscActivity`), ouvert par la ligne du menu | 3242c77 |
| 11b-1 | Teny ho anao, la logique : `LifeSituations.java`, `assets/life-situations.txt` et `LifeSituationsTest` (générés par `scripts/tenyHoAnaoFixtures.mjs`) ; calendrier des versets du jour (`DailyVerses.java`, `DailyVersesTest`) | fdecee5 |
| 11b-2 | Écran Teny ho anao (`TenyHoAnaoActivity`, `TenyStore`), ligne « Widget » du menu, images des sentiments ; `Flow` prend la largeur de son contenu quand il n'a pas toute la ligne. Essayé sur émulateur API 34 | 4c98de9 |
| 12 | Rappel de lecture : `Reminders` (rappels sous la clé RN, alarmes inexactes remises après chaque envoi, au lancement, au redémarrage ; notification du verset du jour qui ouvre le lecteur ; `RemindersTest`), écran `ReadingReminderActivity`, `Toggle` partagé. Essayé sur émulateur API 34 | 66f96be |
| 13a | Widget verset du jour (`Widget`, `Widget.Heart`, `Db.ready`) : posé, cœur et appui essayés sur émulateur API 34 | ad2f251 |
| 13b | « Lokon'ny widget » et « Inona ilay widget? », `WidgetLook` (parité : `WidgetLookTest`), thème sable partagé `Earth`, étape « mettre le widget ». Widget, rappel à l'heure et après redémarrage essayés sur émulateur API 23 | eebb3d3 |
| 14a | Loko manokana, À propos, confidentialité, écran allumé ; écran de première utilisation `OnboardingActivity` écrit mais pas encore branché | 94bae86 |
| 14b | Partage en image : `ShareActivity`, `ShareCard`, `SharedPicture`, `ShareCardTest` | e813fee |
| 14c | Signalement : `ReportActivity`, `Reports`, `Net`, `App` (plantages), `ReportsTest` ; première permission INTERNET | 33ccf4d |
| 14d | Tutoriels (`Tour`), aide, première utilisation ; corrigés en route : « Tahirizo » ferme la note, « retour » ferme la note avant l'appli, pas de clavier automatique dans le choix du livre | e040cac |
| 15 | Mise à jour (`Updates`) et correctifs de texte (`Patches`, `PatchesTest`) ; `Net` apporte les racines Let's Encrypt, mauvais certificats toujours refusés (essayé) | bf2bc46 |
| 16a | APK de 13 Mo au lieu de 35 (bases compressées, décompressées en arrière-plan), barre d'état, curseurs animés, menu | 858e2b7 |
| 16b | Sélecteur d'heure coloré ; CI verte sur Android 4.1, 4.4, 6 et 14 (captures vides sur 4.1 : l'émulateur n'y dessine rien) | 3290fe0 |
| 16c | Captures côte à côte avec l'appli du Play Store (25 écrans), 7 écrans corrigés | 18ee3af, d828603 |
| 16d | Comparaison complétée (34 écrans) : culte (choix sans onglets, boutons pendant une séance), notes, « Annuler », partage, signalement ; style « heading » commun | 8cd0cd7 |
| 17a | Signature release avec la clé d'envoi de l'appli RN (même clé partout, choix du mainteneur le 11 déc. 2026 ; v1 + v2, vérifiée pour Android 1.6) ; `yarn build:direct --ancien`, `e-Baiboly-<version>-finday-taloha.apk` sur la page et clé `ancien` de `latest.json` ; case « ancien » du workflow, décochée par défaut | acd2dc2 |
| 17b | « Havaozina » télécharge la mise à jour dans l'appli (Worker `GET /apk/...`, SHA-256 de `latest.json`, installateur d'Android) : le navigateur de ces téléphones refuse les certificats ; route du Worker déployée le 14 déc. (version 3cabca18) | b132f05 |

Restes connus (aussi listés dans `docs/legacy-parity.md`) :
- Lot 6 : interrupteurs Jesosy/Jesoa et soleil/lune animés, mode
  « téléphone lent », captures côte à côte à valider par le mainteneur.
- Lot 8 : terminé au 8d. « Zarao » et « Misy diso? » des feuilles d'actions
  passent au lot 14 (ils ouvrent la carte de partage et le signalement). À
  refaire sur un vrai téléphone : le clavier dans la bulle de note (corrigé
  et essayé sur émulateur).
- Texte coupé à droite sur Android 8+ : corrigé (e33c741), voir
  `docs/legacy-parity.md`, « Reste du lot 6 ».
- À valider par le mainteneur : le mot « Adika » (copier) dans la bulle, le
  format de date de l'historique (`7 Des 2026 14:03`), les abréviations de
  mois, le message « Ho avy tsy ho ela amin'ity version ity. ».
- Les captures CI ne montrent que l'accueil. Le 8 décembre 2026, la session
  locale a vu sur émulateur (API 23 et 34) le lecteur Bible et cantiques, la
  sélection et ses poignées, la feuille d'actions et la bulle de note
  (captures non versionnées). Le 11 décembre 2026 : captures côte à côte avec
  l'appli du Play Store 1.4.5 sur émulateur Android 14, 25 écrans, 7 corrigés
  (18ee3af, d828603), page de comparaison pour le mainteneur :
  https://claude.ai/artifact/Hzwph4Yeq2M2yevTMk8HY4 (privée).
- QR codes sur la page de téléchargement.
- 28 décembre 2026 : notes de sens dans les cantiques. `HymnNotes.java` sort les
  `[*Dikany: …]` de la fin des strophes (même règle que `src/utils/hymnNotes.ts`,
  fixture `scripts/hymnNotesFixtures.mjs`, test `HymnNotesTest`), le lecteur les
  écrit sous la strophe. Le texte gardé est la strophe d'avant : les surlignages
  ne bougent pas. Notes, recherche et partage reçoivent la strophe sans notes.

Lots suivants : **9** mode culte ; **10** dictionnaire et références
croisées (et références cliquables dans le texte) ; **11** Teny ho anao,
situations de vie, divers ; **12** rappel de lecture ; **13** widget verset
du jour ; **14** personnalisation, partage en image, signalement, tutoriels,
à propos ; **15** mise à jour depuis le site et correctifs de texte par
Internet (Android 4.1+).

## 7. Android 7 et plus : la même appli RN, en APK sur le site

Les téléphones Android 7.0+ reçoivent **l'appli React Native elle-même**
(même code que Play), en APK sur le site officiel. C'est fait (lots 1 à 4),
il reste à le publier :

1. Signature : `android/keystore.properties` (clé d'envoi Play, jamais
   commitée) avec `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
2. `yarn build:direct` → `dist/site/` : un APK par processeur (`armv7`,
   `arm64`, `x86`, `x86_64`) + `universel`, et `SHA256SUMS.txt`.
3. `yarn build:download-page` → `docs/download/` (page + `latest.json`, que
   la copie du site lit pour proposer les mises à jour).
4. Publication automatique : workflow manuel « Android site release »
   (`.github/workflows/android-site-release.yml`). Il faut d'abord ajouter
   dans GitHub (Settings → Secrets → Actions) : `ANDROID_KEYSTORE_BASE64`
   (`base64 -w0 upload.keystore`), `ANDROID_KEYSTORE_PASSWORD`,
   `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
   **Ce workflow est prévu pour tourner sur `main` : c'est au mainteneur de
   décider quand fusionner et le lancer. Claude ne le fait pas sans ton
   accord explicite.**
5. Ne jamais envoyer un APK `direct` sur Play (Gradle refuse de toute façon
   d'en faire un AAB).

Restes pour cette partie : QR codes sur la page de téléchargement ; premier
lancement réel du workflow.

## 8. Feuille de route jusqu'à la fin

Pour chaque lot : lire les fichiers RN cités (dans `src/`), les reproduire
en Java dans `android-legacy/`, ajouter un test de parité si une logique doit
donner exactement les mêmes résultats, mettre la ligne de
`docs/legacy-parity.md` à ◐ puis ✔ une fois vérifiée (captures et vrai
téléphone), compiler, tester, commit, push.

| Lot | À porter | Fichiers RN |
|---|---|---|
| 8 (restes) | fait au lot 8d ; « Zarao » et « Misy diso? » passent au lot 14 | `useSelectionBubble.ts`, `BibleReaderView.tsx`, `useSheetRoom.ts` |
| 9 | Mode culte (lectures enchaînées, barre de progression) | `CultIntroScreen.tsx`, `CultModeScreen.tsx`, `CultModeContext`, `CultProgressBar`, `docs/cult-mode-linked-list.md` |
| 10 | Dictionnaire, références croisées (« Jereo ny concordance »), références cliquables dans le texte | `DictionaryScreen.tsx`, `DictionaryEntryScreen.tsx`, `useDictionary`, `SheetModal` de `MainScreen`, `bibleRefs.ts` |
| 11 | Teny ho anao, situations de vie, Divers / Fanekem-pinoana | `TenyHoAnaoScreen.tsx`, `useTenyHoAnao`, `lifeSituations`, `useSituationVerse`, `EarthSteps`, `MiscScreen.tsx`, `FanekemDetailsScreen.tsx`, `VavolombelonaContent` |
| 12 | Rappel de lecture (AlarmManager, notification) | `ReadingReminderScreen.tsx`, `src/services/reminders/*`, `PickerThemeModule.kt` |
| 13 | Widget verset du jour (AppWidget, présent depuis Android 1.5) | `WidgetLookScreen.tsx`, `WidgetGuideScreen.tsx`, `DailyVerseWidget*.kt`, `WidgetHeartReceiver.kt` |
| 14 | Personnalisation des couleurs, partage en image (Canvas, et « Zarao » des feuilles d'actions), signalement d'erreur (SMS / e-mail sous 4.1, et « Misy diso? » des feuilles d'actions), tutoriels, à propos / aide / confidentialité, écran allumé, nom de Jésus en couleur | `PersonalizationScreen.tsx`, `ThemeContext`, `personalizationPalette.ts`, `ShareCard`, `ShareCardModal`, `ReportIssueModal`, `issueReportQueue.ts`, `OnboardingGateScreen.tsx`, `TutorialContext`, `AboutScreen.tsx`, `HelpScreen.tsx`, `PrivacyPolicyScreen.tsx`, `KeepAwakeModule.kt`, `JesusNameContext` |
| 15 | Mise à jour depuis le site ; correctifs de texte par Internet sur 4.1+ (TLS 1.2 activé à la main sur 4.1–4.4), même format que `docs/patches/` | `appUpdate.ts`, `PatchManager.ts`, `patchSchema.ts` |
| 16 | Aspect visuel final (section « Aspect visuel » de la liste), restes du lot 6, captures côte à côte RN / Ancien validées par le mainteneur, taille de l'APK et de la base (section « Points à surveiller ») | `docs/legacy-ui-spec.md` |
| 17 | Publication Ancien : signature release, `e-Baiboly-<version>-finday-taloha.apk` sur la page de téléchargement (`scripts/buildDownloadPage.js`, la page propose déjà « bientôt disponible » sous Android 7), test sur de vrais vieux téléphones avec le mainteneur | `docs/download/`, `android-site-release.yml` |

La version Ancien n'est publiée qu'au lot 17, quand **toutes** les lignes de
`docs/legacy-parity.md` sont à ✔.

## 9. Démarrer Claude Code dans VS Code (si le dossier est déjà cloné)

1. Ouvre le dossier `e-Baiboly` dans VS Code, puis le panneau Claude Code.
2. Claude lit automatiquement `CLAUDE.md` (racine) et
   `android-legacy/CLAUDE.md` (règles de la version Ancien).
3. Premier message conseillé (ou celui de la section 0) :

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

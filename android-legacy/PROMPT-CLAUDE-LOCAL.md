# Prompt de reprise pour Claude Code (local, VS Code)

À coller tel quel dans Claude Code, ouvert sur un dossier `e-Baiboly`
(vide ou déjà cloné). Il contient tout le contexte du chantier au
8 décembre 2026.

---

Tu reprends un chantier commencé dans des sessions Claude Code cloud. Voici
tout le contexte. Lis-le en entier avant d'agir, et parle-moi en français.

## 1. Le projet et le but

e-Baiboly est une appli React Native (Android + iOS), hors ligne, pour lire
la Bible malgache (MG1865) et les cantiques (FFPM, Fanampiny, Antema). Dépôt
GitHub : `arotiana137-51/e-baiboly`. Je suis le mainteneur.

But du chantier : **e-Baiboly sur toutes les versions d'Android**, en
complément de Google Play (qui reste tel quel). Beaucoup de Malgaches ont de
vieux téléphones : Play ne s'ouvre plus dessus, et depuis 2026 Google Play
services demande Android 7.0. L'appli ne doit pas être « pour les riches ».

Deux volets :
- **Android 7.0 et plus** : la même appli React Native (minSdk 24, React
  Native 0.83), proposée aussi en APK sur le site officiel (GitHub Pages
  `docs/` + GitHub Releases).
- **Android 1.6 à 6.0** : une appli **native Java « e-Baiboly Ancien »**
  (`com.ebaiboly.ancien`, minSdk 4), dans `android-legacy/`. React Native ne
  descend pas sous Android 7, et le NDK actuel ne compile pas sous 5.0. Elle
  doit avoir **les mêmes fonctions (« sans en enlever un ») et le même aspect**
  que l'appli RN, écran par écran. Elle n'est publiée **qu'à parité
  complète** : toutes les lignes de `docs/legacy-parity.md` à ✔.

## 2. Mes règles (obligatoires)

1. **Ne jamais toucher `main`.** `main` contient l'appli RN avec toutes ses
   fonctions et corrections. Tu travailles uniquement sur la branche
   `claude/android-legacy-support-9i50t3`. Pas de commit, de fusion ni de
   push sur `main` ; pas de workflow lancé sur `main` ; pas de pull request,
   sauf si je le demande explicitement. Ne me conseille pas de fusionner sans
   que je le demande.
2. Ne modifie pas les workflows `ios-build` et `ios-testflight`.
3. **Petits lots.** Un lot à la fin : compilé, testé, `docs/legacy-parity.md`
   et la section 6 de `android-legacy/GUIDE-LOCAL.md` mis à jour, commit,
   push, résumé en français. Puis tu t'arrêtes et tu attends « continue »,
   sauf si je t'ai dit d'enchaîner. Un lot trop gros se découpe (9a, 9b...).
4. Pas de réseau sous Android 4.1 : corrections de texte par nouvel APK,
   signalement d'erreur par SMS ou e-mail.
5. Projet **yarn uniquement**, jamais `npm install` ni `npm run`.
6. Texte biblique : MG1865 ; voir « Bible text corrections » dans le
   `CLAUDE.md` racine (ne jamais recopier la NIV, me soumettre les cas
   douteux).
7. Pour les messages de commit : terminer par une ligne
   `Co-Authored-By: Claude <noreply@anthropic.com>`. Ne jamais mettre de nom de
   modèle ni de données personnelles dans le dépôt.

## 3. Démarrage

Si le dossier est vide :
`git clone -b claude/android-legacy-support-9i50t3 https://github.com/arotiana137-51/e-baiboly.git .`
Sinon : `git fetch origin claude/android-legacy-support-9i50t3 && git switch claude/android-legacy-support-9i50t3`.
Vérifie `git branch --show-current`.

Puis lis : `CLAUDE.md`, `android-legacy/CLAUDE.md`,
`android-legacy/GUIDE-LOCAL.md`, `docs/legacy-parity.md`,
`docs/legacy-ui-spec.md`.

Outils nécessaires : Git, Node 20 (22.6+ pour les scripts de fixtures, qui
utilisent `--experimental-strip-types` et `node:sqlite`), Yarn 1, JDK 17,
SDK Android (`ANDROID_HOME`, SDK 35, build-tools), `adb`. Dis-moi ce qui
manque.

Compilation et tests :
```
yarn install --frozen-lockfile
yarn build:legacy-db              # dist/legacy-db/ (git-ignoré), requis par Gradle
cd android-legacy
./gradlew assembleDebug testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
Dans les sessions cloud, le SDK Android ne pouvait pas être téléchargé et les
tests JVM locaux étaient refusés : tout passait par la CI GitHub. Ici, en
local, tu peux compiler et tester toi-même. La CI tourne quand même à chaque
push.

CI : workflow « Android Ancien build » (`.github/workflows/android-legacy.yml`).
Il se lance sur les changements de `android-legacy/**`,
`scripts/buildLegacyDatabases.js`, `scripts/searchParityFixtures.mjs` et
`scripts/readerTextFixtures.mjs`. Étapes : `yarn build:legacy-db`,
`assembleDebug`, `testDebugUnitTest`, puis un contrôle de minSdk et de
taille, et l'APK en artefact. Il fait ensuite des captures sur émulateurs
API 19, 23 et 34.
- L'émulateur API 19 ne démarre jamais en CI : c'est un problème
  d'émulateur, pas de l'appli.
- Les captures ne montrent que l'accueil.
- Pour suivre un run : `gh api "repos/arotiana137-51/e-baiboly/actions/runs?head_sha=<sha>"`
  puis `.../runs/<id>/jobs` et `.../jobs/<id>/logs`.

## 4. Ce qui est fait (tout est poussé sur la branche)

### Volet Android 7+ (lots 1 à 4)
- Lot 1 : `-Pdistribution=play|direct` dans `android/app/build.gradle`
  (`play` par défaut).
  - `direct` produit un APK par processeur plus un universel, avec le même
    applicationId et le même versionCode.
  - Les APK sont signés avec la clé d'envoi (`android/keystore.properties`,
    jamais commitée ; Google détient la clé Play).
  - Gradle refuse de faire un AAB en `direct`.
  - `yarn build:direct` (`scripts/buildDirectApks.js`) écrit `dist/site/`
    (`e-Baiboly-<v>-armv7|arm64|x86|x86_64|universel.apk` et
    `SHA256SUMS.txt`).
- Lot 2 : en saveur `direct`, `src/utils/appUpdate.ts` lit
  `docs/download/latest.json` au lieu de Play.
  - Il réutilise `shouldOffer()` et `ASK_AGAIN_DAYS`.
  - « Mettre à jour » ouvre la page du site.
  - `appReview.ts` ne fait rien en `direct`.
  - Même UI et UX que la copie Play (règle du mainteneur) ; texte neutre
    « Misy fanavaozana ny e-Baiboly. ».
- Lot 3 : `docs/download/` (page en malgache puis français, JavaScript
  ancien, détection de la version d'Android, SHA-256, guide « sources
  inconnues » et partage hors ligne), généré par `yarn build:download-page`.
  Sous Android 7, la page affiche « bientôt disponible ».
- Lot 4 : workflow manuel `.github/workflows/android-site-release.yml`.
  - Il construit les APK, publie la GitHub Release `v<version>` et commite
    `docs/download/`.
  - Secrets requis : `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
    `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
  - **Jamais lancé.** Il est prévu sur `main` : c'est ma décision, ne le
    lance pas sans mon accord.
- Il reste : les QR codes sur la page de téléchargement.

### Volet Ancien (lots 5 à 8c)
- Lot 5 : `docs/legacy-parity.md`, la liste d'égalité (une ligne par écran
  ou fonction : fichier RN, équivalent Java, lot, état ☐ / ◐ / ✔).
  - `yarn build:legacy-db` (`scripts/buildLegacyDatabases.js`) produit
    `dist/legacy-db/BibleMG65.db` et `Hymns.db`, lisibles par le SQLite
    d'Android 1.6 : tables `*Plain` à la place de FTS5, même `user_version`.
  - Les bases sont stockées non compressées dans l'APK (33 Mo).
- Lot 6 (dernier commit du lot : ba9c0a4) : accueil, lecteur Bible, lecteur
  cantiques, sélection Bible (onglets Boky / Toko / Andininy, bandeau
  « Asehoy ny toko manontolo »), pavé des cantiques, barre du haut, pilule
  Baiboly / Fihirana, et le menu complet :
  - icônes dessinées, tuiles Ankafizina / Tsiahy / Naoty / Loko ;
  - Jesosy / Jesoa, soleil / lune, pastille A+ / % / A− ;
  - voile du mode sombre ;
  - glissement horizontal entre modes, animations.
  - Les valeurs viennent de `docs/legacy-ui-spec.md`.
- Lot 7a : `Search.java` porte `useBibleSearch` et `useHymnSearch` (LIKE
  sur les tables `*Plain`, bm25 recalculé en Java). Le test
  `SearchParityTest` compare 84 recherches avec les résultats attendus
  produits par `scripts/searchParityFixtures.mjs`, qui fait tourner le vrai
  code RN avec FTS5. Tout est identique.
- Lot 7b (367bc84) :
  - `GlobalSearchActivity` (loupe de la barre du haut) ;
  - `VerseListActivity` ;
  - recherche dans le texte de la sélection Bible ;
  - `Background.java` (un fil de travail, attente de 300 ms) ;
  - surlignage des résultats `Search.highlightRanges`, vérifié sur 79 textes.
- Lot 8a (58d2e18) :
  - `Store.java` : favoris et historique, sous les mêmes clés et dans le
    même JSON que l'appli RN ;
  - `FavoritesActivity` et `HistoryActivity` (`SegmentedToggle`) ;
  - `ActionSheet.java` : double-tap (280 ms) sur un verset ou une strophe ;
  - cadre et cœur des versets favoris.
- Lot 8b (1fc5203) : les notes.
  - `Notes.java` : clé `notes_v1`, même JSON que RN.
  - `NoteBubble.java` : bulle au-dessus du verset ou de la strophe,
    « Tahirizo » / « Ovay », choix de la plage de versets, partage,
    corbeille.
  - Marques dans le lecteur : numéro blanc sur fond accent, barre de marge,
    aperçu « ✎ », pastilles de strophe et de refrain.
  - `UndoBar.java` (« Voafafa ny naoty » / « Averina », 5 s).
  - `NotesActivity` : filtre, recherche, corbeille, glisser pour « Esory »,
    « Zarao daholo ».
  - Tuile Naoty du menu.
- Lot 8c (f6bc82a, a385d3b) :
  - `VerseText.java` porte `buildVerseDisplay` et les passes de
    `bibleTextUtils.tsx`. Avant, le lecteur affichait le texte brut avec les
    `[*…]` au milieu des phrases (un écart du lot 6) ; maintenant, les notes
    de bas de verset sont sur leur propre ligne, en italique gris.
  - `Marks.java` : clés `chapterMarks:<livre>:<chapitre>` et
    `hymnMarks:<id>`, et les fonctions `applyMarkToRange`,
    `eraseMarksInRange` et `rangeStyles`.
  - `ReaderText.java` et `Highlighter.java` : un appui long sélectionne un
    mot, glisser étend la sélection (d'un verset à l'autre dans la Bible).
    La bulle propose « Adika », 6 couleurs, B / I / U et « Fafao ».
  - `scripts/readerTextFixtures.mjs` copie les passes de texte du `.tsx`
    dans un module temporaire et fait tourner le vrai code RN.
    `ReaderTextTest` vérifie 703 versets et 2400 modifications de marques
    tirées au hasard : tout est identique.
- Guides : `android-legacy/GUIDE-LOCAL.md`, `android-legacy/CLAUDE.md`, et
  ce fichier.

À chaque lot : CI verte (compilation et tests), pas de plantage au démarrage
sur API 23 et 34. **Aucun écran autre que l'accueil n'a encore été vu en
image**, donc les lignes restent ◐ jusqu'à validation par captures et sur un
vrai téléphone.

## 5. Comment le code Ancien est fait (à respecter)

- **Java pur**, API du framework seulement : pas d'AndroidX, pas de code
  natif.
- **Gardes de version :** `setJustificationMode` ≥ 26, `setStatusBarColor` ≥
  21 (avec FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS), `setIndeterminateTintList` ≥ 21,
  `setFitsSystemWindows` ≥ 14.
- **Opacité :** `AlphaAnimation` avec `fillAfter`, jamais `View.setAlpha`
  (API 11).
- **Interdit :** `AbstractMap.SimpleEntry` (API 9) et `JSONArray.remove`
  (API 19).
- **API anciennes à utiliser :** `setBackgroundDrawable`, `commit()`,
  `FILL_PARENT`.
- Chaque classe cite dans son commentaire le fichier RN qu'elle reproduit.
  Tailles et couleurs : `docs/legacy-ui-spec.md`.
- **Helpers dans `Ui.java` :** `dp`, `rounded`, `text`, `centered`,
  `lineHeight`, `stackHeader` (en-tête de pile : navBackground, 56 dp,
  flèche retour, titre 18 gras blanc), `pressable`, `highlight`, `inset`,
  `dimWhenPressed`, `confirm`, `jesusName`.
- **Autres helpers :** `Palette.java` (couleurs, `alpha`, `readableAccent`,
  `tertiary`), `MenuIcons.java` (icônes dessinées, `MenuIcons.button`),
  `Store.list`.
- **Conventions RN reproduites :**
  - couleur au toucher : accent à alpha 0x1A ;
  - bleu de sélection : 0x290A84FF ;
  - double-tap : 280 ms ;
  - cadre des favoris : trait 1.5, accent à 55 %, rayon 10.
- **Données :** SharedPreferences `"ancien"`, sous les clés RN
  `favorites_verses`, `favorites_hymns`, `bible_history`, `hymn_history`,
  `notes_v1`, `chapterMarks:*`, `hymnMarks:*`.
- **Logique identique à RN :** quand une logique doit donner exactement le
  même résultat que l'appli RN, on écrit un script de fixtures qui fait
  tourner **le vrai code RN** (`node --experimental-strip-types`) et un test
  JUnit qui compare (`app/src/test`, sqlite-jdbc pour les bases). Régénérer
  les fixtures quand le code RN change.
- **Carte des fichiers :** `android-legacy/GUIDE-LOCAL.md`, section 5.

## 6. Restes connus et questions ouvertes

- Lot 6 : interrupteurs Jesosy/Jesoa et soleil/lune animés (180 ms), mode
  « téléphone lent » sans animation, captures côte à côte RN / Ancien que je
  dois valider.
- Lot 8 :
  - poignées pour ajuster une sélection après avoir levé le doigt ;
  - le verset qui remonte au-dessus de la feuille d'actions ;
  - toucher la barre de marge d'une note (le numéro et l'aperçu l'ouvrent
    déjà) ;
  - vérifier sur un vrai téléphone le clavier dans la bulle de note
    (EditText dans une ListView) ;
  - partage, concordance et « Misy diso? » dans la feuille d'actions, qui
    affichent pour l'instant « Ho avy tsy ho ela amin'ity version ity. ».
- **À me faire valider :**
  - le mot « Adika » (copier) ;
  - le format de date de l'historique (`7 Des 2026 14:03`) et les
    abréviations de mois malgaches ;
  - le message « bientôt ».
- `ChapterEditorModal` (éditeur WebView des iPhone sans sélection native)
  n'est volontairement pas porté : Android ne l'utilise pas.
- **Points à surveiller :**
  - la taille : base Bible de 30 Mo une fois installée, APK de 33 Mo ;
  - les fichiers de plus de 1 Mo compressés dans l'APK, illisibles sous
    Android 2.3 ;
  - FTS3 peut-être absent sous Android 1.6–2.1 (repli sur `LIKE`) ;
  - la version Ancien ne reprend pas les données d'une copie RN.

## 7. Feuille de route (dans l'ordre)

| Lot | Contenu |
|---|---|
| 8 (restes) | voir section 6 |
| 9 | Mode culte : `CultIntroScreen.tsx`, `CultModeScreen.tsx`, `CultModeContext`, `CultProgressBar`, `docs/cult-mode-linked-list.md` |
| 10 | Dictionnaire, références croisées (« Jereo ny concordance »), références cliquables dans le texte : `DictionaryScreen.tsx`, `DictionaryEntryScreen.tsx`, `useDictionary`, `SheetModal` de `MainScreen`, `bibleRefs.ts` |
| 11 | Teny ho anao, situations de vie, Divers / Fanekem-pinoana : `TenyHoAnaoScreen.tsx`, `useTenyHoAnao`, `lifeSituations`, `useSituationVerse`, `EarthSteps`, `MiscScreen.tsx`, `FanekemDetailsScreen.tsx`, `VavolombelonaContent` |
| 12 | Rappel de lecture (AlarmManager) : `ReadingReminderScreen.tsx`, `src/services/reminders/*`, `PickerThemeModule.kt` |
| 13 | Widget verset du jour (AppWidget) : `WidgetLookScreen.tsx`, `WidgetGuideScreen.tsx`, `DailyVerseWidget*.kt`, `WidgetHeartReceiver.kt` |
| 14 | Personnalisation des couleurs, partage en image (Canvas), signalement (SMS / e-mail sous 4.1), tutoriels, à propos / aide / confidentialité, écran allumé, nom de Jésus en couleur : `PersonalizationScreen.tsx`, `ThemeContext`, `personalizationPalette.ts`, `ShareCard`, `ShareCardModal`, `ReportIssueModal`, `issueReportQueue.ts`, `OnboardingGateScreen.tsx`, `TutorialContext`, `AboutScreen.tsx`, `HelpScreen.tsx`, `PrivacyPolicyScreen.tsx`, `KeepAwakeModule.kt`, `JesusNameContext` |
| 15 | Mise à jour depuis le site et correctifs de texte par Internet sur 4.1+ (TLS 1.2 activé à la main sur 4.1–4.4), même format que `docs/patches/` : `appUpdate.ts`, `PatchManager.ts`, `patchSchema.ts` |
| 16 | Aspect final (section « Aspect visuel » de `docs/legacy-parity.md`), restes du lot 6, captures côte à côte, taille de l'APK et de la base |
| 17 | Publication Ancien : signature release, `e-Baiboly-Ancien-<version>.apk` sur la page de téléchargement, test sur de vrais vieux téléphones avec moi |

Méthode pour chaque lot :
1. Lire les fichiers RN dans `src/`, en entier, avec leurs textes malgaches
   (`src/i18n/strings.ts`).
2. Écrire le Java dans `android-legacy/app/src/main/java/com/ebaiboly/ancien/`
   et déclarer les nouvelles activités dans `AndroidManifest.xml`.
3. Ajouter un test de parité si la logique doit être identique.
4. Compiler, tester, installer sur un émulateur ancien et récent, et vérifier
   qu'il n'y a pas de plantage (`adb logcat -s AndroidRuntime:E`).
5. Mettre à jour `docs/legacy-parity.md` et la section 6 du guide.
6. Commit, push sur `claude/android-legacy-support-9i50t3`, résumé en
   français, puis arrêt.

## 8. Maintenant

Fais la section 3 (démarrage, vérification des outils, compilation et
tests), dis-moi le résultat, puis propose-moi le prochain lot (restes du
lot 8 ou lot 9) et attends ma réponse.

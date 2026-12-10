# e-Baiboly « Ancien » — liste d'égalité

Version native Java pour **Android 1.6 → 6.0** (`com.ebaiboly.ancien`). Elle doit avoir
**les mêmes fonctions et le même aspect** que l'appli React Native. Elle n'est publiée
que lorsque **toutes** les lignes ci-dessous sont ✔.

Une ligne n'est ✔ que si :

1. la fonction se comporte comme dans l'appli React Native ;
2. les captures côte à côte (mêmes émulateurs) montrent le même écran ;
3. les tests de référence partagés (`__tests__/fixtures/parity/`) passent en Jest et en JUnit.

Seule exception, décidée par le mainteneur le 7 déc. 2026 : **sous Android 4.1**, pas de
réseau. Les corrections de texte arrivent par nouvel APK, et le signalement d'erreur
passe par SMS ou e-mail.

États : ☐ à faire · ◐ en cours · ✔ égal (fonction + aspect)

Lot 6 (7 déc. 2026) : le projet `android-legacy/` compile en CI (workflow « Android Ancien build », minSdk 4). Accueil, lecteurs et sélections sont en place, mais **pas encore égaux** : il manque le menu, le zoom du texte, la barre de défilement, les actions sur les versets et cantiques, le mode sombre, et la comparaison des captures avec l'appli React Native.

## Données

| Élément | Source React Native | Ancien | État |
|---|---|---|---|
| Base Bible (versets, livres, références croisées, dictionnaire, vocabulaire) | `assets/data/*/BibleMG65.*` | `yarn build:legacy-db` → `dist/legacy-db/BibleMG65.db` | ✔ (contenu) |
| Base cantiques (cantiques, strophes, vocabulaire) | `assets/data/*/Hymns.*` | `dist/legacy-db/Hymns.db` | ✔ (contenu) |
| Recherche plein texte (FTS5) | `VersesFts`, `HymnsFts`, `HymnVersesFts` | tables `*Plain` (même normalisation) + FTS3 si présent, sinon `LIKE` | ☐ |
| Recherche approchée (trigrammes) | `VocabularyTrigram` | trigrammes recalculés en Java depuis `Vocabulary` | ☐ |
| Version du contenu | `PRAGMA user_version`, `dbVersions.ts` | même `user_version` | ✔ |
| Correctifs de texte par Internet | `PatchManager.ts`, `patchSchema.ts`, `docs/patches/` | même format, Android 4.1+ (TLS 1.2 activé à la main sur 4.1–4.4) | ☐ |
| Stockage des préférences et données | AsyncStorage | SharedPreferences + SQLite utilisateur | ☐ |

## Écrans (`src/navigation/RootNavigator.tsx`)

| Écran | Source React Native | Lot | État |
|---|---|---|---|
| Accueil : Bible et cantiques, barre du bas, menu | `MainScreen.tsx`, `CustomBottomNav`, `TopBar`, `HamburgerMenuPopover` | 6 |◐ |
| Lecteur Bible (le lecteur n'utilise ni `ScrollViewWithThumb` ni `MagnifyingGlass`) | `BibleReaderView`, `BibleSelectionModal` | 6 |◐ |
| Lecteur cantiques | `HymnReaderView`, `HymnSelectionModal`, `HymnActionPopover` | 6 |◐ |
| Recherche globale : moteur `Search.java` (mêmes résultats que l'appli RN sur 84 recherches, même surlignage sur 79 textes, vérifié en CI) ; écran `GlobalSearchActivity` (Tsotra / Isan-tsokajiny, Teny manontolo, accordéon, grandes tuiles), ouvert par la loupe ; recherche hors du fil d'affichage | `GlobalSearchScreen.tsx`, `useGlobalSearch`, `useBibleSearch`, `useHymnSearch`, `searchHighlight.ts` | 7 | ◐ (à valider sur captures) |
| Liste de versets (`VerseListActivity`) | `VerseListScreen.tsx` | 7 | ◐ (à valider sur captures) |
| Favoris (`FavoritesActivity`, `Store.java` : mêmes clés et mêmes champs JSON que l'appli RN ; cadre et cœur sur les versets favoris) | `FavoritesScreen.tsx`, `useFavorites`, `useHymnFavorites` | 8a | ◐ (à valider sur captures ; cœurs du widget : lot 12) |
| Historique (`HistoryActivity`, filtre Rehetra / Baiboly / Fihirana en `SegmentedToggle`) | `HistoryScreen.tsx`, `useBibleHistory`, `useHymnHistory` | 8a | ◐ (date : format `7 Des 2026 14:03` à comparer avec l'appli RN) |
| Naoty (`Notes.java` : clé `notes_v1`, même JSON que l'appli RN ; `NoteBubble`, `UndoBar`, `NotesActivity` avec filtre, recherche, corbeille, glisser pour « Esory », « Zarao daholo » ; marques dans le lecteur : numéro sur fond accent, barre de marge, aperçu « ✎ », pastilles de strophe et de refrain) | `NotesScreen.tsx`, `NotesContext`, `NoteBubble`, `UndoBar`, `useNoteDetails` | 8b | ◐ (8d : toucher la barre de marge ouvre la note ; clavier de la bulle corrigé (`adjustPan` : avec `adjustResize`, la liste perdait le champ après deux lettres), essayé sur émulateur API 34 ; reste : captures côte à côte et vrai téléphone) |
| Surlignage (`Marks.java` : clés `chapterMarks:<livre>:<chapitre>` et `hymnMarks:<id>`, même JSON ; `Highlighter.java` : appui long sur un mot, glisser pour étendre, d'un verset à l'autre dans la Bible ; bulle « Adika », 6 couleurs, B / I / U, « Fafao ») | `HighlightBubble.tsx`, `useSelectionBubble`, `useChapterMarks`, `chapterMarks.ts` | 8c | ◐ (logique vérifiée contre le code RN par `ReaderTextTest` ; poignées du téléphone dessinées au lot 8d (gouttes couleur accent, on les glisse mot par mot), essayées sur émulateur API 23 et 34 ; seule action du téléphone : « Adika » (copier), à faire valider ; `ChapterEditorModal` (éditeur WebView des iPhone sans sélection native) non porté, Android ne l'utilise pas) |
| Texte du lecteur comme l'appli RN (`VerseText.java` : normalisation, notes `[*…]` sous le verset, italiques) | `bibleTextUtils.tsx`, `buildVerseDisplay` | 8c | ◐ (703 versets vérifiés par `ReaderTextTest` ; références entre parenthèses cliquables au lot 10c : en italique couleur accent, un toucher ouvre le passage en plage, essayé sur émulateur API 34, Matio 1:23 → Isaia 7:14) |
| Sélection de versets, surlignage, menu d'actions | `SelectionTopBar`, `HighlightBubble`, `VerseActionPopover`, `selectionMenu.ts`, `SelectionMenuModule.kt` | 8 | ◐ (8a : double-tap sur un verset ou une strophe, feuille d'actions `ActionSheet.java` avec glisser pour fermer, « Ampidiro ao amin'ny ankafizina » ; 8b : naoty ; 8c : appui long et surlignage et éditeur de surlignage ; 8d : la feuille montre enfin ses actions (un trait mal dimensionné les cachait toutes), et le verset ou la strophe remonte juste au-dessus de la feuille, avec la place ajoutée sous le texte (`useSheetRoom`), essayé sur émulateur API 23 et 34 ; concordance : lot 10 ; « Zarao » et « Misy diso? » : lot 14, avec la carte de partage et le signalement qu'ils ouvrent) |
| Mode culte (`CultMode.java` : mêmes clés `cult_playlist_v1` / `cult_mode_active_v1` et même JSON, règles vérifiées par `CultModeTest` ; `CultModeActivity` ouverte par le menu ; `CultPlayer` : barre de progression et ⏮ ■ ⏭ dans le lecteur ; `ColorMath.accentShade` vérifié contre la fonction RN) | `CultModeScreen.tsx`, `CultModeContext`, `CultProgressBar`, `MainScreen.tsx` (propagateur, barre de lecture) | 9 | ◐ (9a : écran de la liste essayé sur émulateur API 34 : ajout Bible et cantique, glisser pour réordonner, glisser pour « Esory », ▶ / ⏸ et état sauvé ; 9b : lecture dans le lecteur essayée sur émulateur API 34 : séance reprise au lancement sur l'entrée courante, barre de segments, ⏭ / ⏮ grisés aux bouts, ■ qui arrête sans bouger le lecteur, plage d'un verset avec « :16 » et le bandeau ; `CultIntroScreen` et l'isolement du tutoriel (`beginTutorial`) : lot 14, avec les tutoriels) |
| Dictionnaire (`Dictionary.java` : même index, recherche, recherche approchée, lettres, liens « Jereo » et références que `dictionary.ts`, vérifié par `DictionaryParityTest` sur les 3 167 entrées et 8 543 paragraphes ; `DictionaryActivity` : champ avec loupe, « Vao nojerena », boutons A à Z, lettre épinglée ; `DictionaryEntryActivity` : mot, détail, paragraphes à la taille du lecteur, liens, « Jereo koa », versets d'une référence dans `SheetDialog` avec « Vakio ») | `DictionaryScreen.tsx`, `DictionaryEntryScreen.tsx`, `useDictionary`, `dictionary.ts`, `MagnifyingGlass` | 10b | ◐ (essayé sur émulateur API 34 : liste, recherche approchée « abrahma », entrée, référence → feuille → « Vakio » → Romains 8:15 ; liens « Jereo » et puces « Jereo koa » vérifiés par le test, pas touchés à l'écran) |
| Références croisées (« Jereo ny concordance » de la feuille d'actions : `SheetDialog`, port de `SheetModal` ; même requête, 200 au plus, les plus votées d'abord ; un toucher ouvre le chapitre) | `SheetModal`, `openCrossReferences` (MainScreen), `useBibleData.getCrossReferences` | 10a | ◐ (essayé sur émulateur API 34 : Jean 3:16 → Romains 5) |
| Teny ho anao (`TenyHoAnaoActivity`, `TenyStore` : ligne « Widget » du menu ; intro, sentiment avec ses images, choix par thème avec « Ohatra », ordre, résumé avec check-ins, verset du jour, plans et leur progression, interrupteurs widget / rappels, tout effacer ; état sous `settings.tenyHoAnao` comme le RN) | `TenyHoAnaoScreen.tsx`, `useTenyHoAnao`, `EarthSteps` | 11b-2 | ◐ (essayé sur émulateur API 34 ; l'étape « mettre le widget » et la carte d'état demandent Android 8+ (`Widget.canPin`) : pas encore vues à l'écran) |
| Situations de vie (`LifeSituations.java` : les 43 plans exportés des constantes RN dans `assets/life-situations.txt` ; quel verset chaque jour, check-ins, positions figées, identiques au RN, vérifiés par `LifeSituationsTest` sur 40 scénarios × 70 jours) | `lifeSituations`, `useSituationVerse`, `EarthSteps` | 11b | ◐ (11b-1 : logique et données ; l'écran et `EarthSteps` : 11b-2, fait ; l'envoi aux rappels : fait au lot 12 ; au widget : fait au lot 13) |
| Divers, Fanekem-pinoana (`MiscActivity` : les 5 cartes, le texte de chaque fanekem-pinoana avec « Amena » à part, et celui des vavolombelona en Mpitarika / Fiangonana) | `MiscScreen.tsx`, `FanekemDetailsScreen.tsx`, `VavolombelonaContent` | 11a | ◐ (essayé sur émulateur API 34 : liste, n° 1 et n° 4) |
| Rappel de lecture (`ReadingReminderActivity`, `Reminders` : ligne « Ora famakiana tiana » du menu ; jusqu'à 5 rappels sous `settings.readingReminder.slots` comme le RN ; éditeur : type, affichage, fréquence, jour, heure ; demande douce puis permission d'Android 13+ ; une alarme inexacte par rappel, remise après chaque envoi, au lancement, après un redémarrage et une mise à jour ; le verset du jour vient du plan Teny ho anao si « Ao amin'ny fampahatsiahivana », sinon du calendrier ; un appui ouvre le verset dans le lecteur ; mêmes canaux et même son que le RN ; `RemindersTest`) | `ReadingReminderScreen.tsx`, `reminders/*`, `PickerThemeModule.kt` | 12 | ◐ (essayé sur émulateur API 34, et API 23 : parti seul à l'heure après un redémarrage, sans rouvrir l'appli ; reste : le sélecteur d'heure aux couleurs de l'appli (Android 5+), un vrai Android 2.x à 5) |
| Widget verset du jour (`Widget` : le jour calculé par le widget lui-même avec le code de l'appli, au lieu du fichier de 60 jours du RN : verset du plan Teny ho anao, carte de check-in ou calendrier ; date, mode, MG1865, cœur qui ajoute ou retire les favoris sans ouvrir l'appli ; trois tailles ; appui : le verset dans le lecteur, ou Teny ho anao un jour de check-in ; peint pour les RemoteViews d'Android 1.6 ; `Db.ready` : jamais la copie de la Bible dans un widget ou une alarme) | `WidgetLookScreen.tsx`, `WidgetGuideScreen.tsx`, `DailyVerseWidget*.kt`, `WidgetHeartReceiver.kt` | 13 | ◐ (essayé sur émulateur API 23 et 34 : pose, cœur, appui, raccourci ⚙ ; 13b : « Lokon'ny widget » (`WidgetLookActivity`, `WidgetLook` : couleurs vérifiées par `WidgetLookTest` sur 276 looks du RN, photo tournée selon l'EXIF, police, taille, encre, mode sombre lu à chaque rafraîchissement), « Inona ilay widget? » (`WidgetGuideActivity`, `GuidePicture`) ; reste : images et textes du guide pour les lanceurs d'Android 1.6 à 6 (question au mainteneur), un vrai vieux téléphone) |
| Personnalisation (`PersonalizationActivity` : les 52 couleurs de `personalizationPalette.ts`, générées dans `assets/palette.txt` ; l'écran se repeint puis revient au lecteur ; version « première utilisation » avec l'accueil ; mode « finday somary miadana » dans À propos) | `PersonalizationScreen.tsx`, `ThemeContext`, `LookPicker`, `ToggleThemeButton`, `personalizationPalette.ts` | 14a | ◐ (essayé sur émulateur API 23 ; le mode téléphone lent arrête les animations du menu, du bouton ☰, du guide et des tutoriels) |
| Partage en image (`ShareActivity`, `ShareCard` dessinée en Canvas, 1080 × 1920 ; « Zarao » des deux feuilles d'actions ; 1 à 5 versets ou strophes avec le refrain, photo, couleurs en bande puis par pages ; textes et couleurs vérifiés par `ShareCardTest` ; `SharedPicture` remet l'image à l'appli choisie, dès Android 1.6) | `ShareCard`, `ShareCardModal`, `LookPicker` | 14b | ◐ (essayé sur émulateur API 23 : verset, cantique, photo, envoi, paysage ; place laissée à une référence de deux lignes, que le RN fait toucher au texte ; partage d'une sélection : à voir avec `ChapterEditorModal`) |
| Signalement d'erreur (`ReportActivity`, « Misy diso? » des deux feuilles d'actions ; `Reports` : même file, même JSON et même serveur que le RN, verdicts vérifiés par `ReportsTest` ; plantages gardés puis envoyés par l'appli publiée seulement ; `Net` : TLS 1.2 activé à la main sur 4.1 à 4.4 ; commentaire limité aux 2 000 caractères que le serveur accepte ; sous 4.1 : SMS ou e-mail) | `ReportIssueModal`, `issueReportQueue.ts`, `crashReporter.ts` | 14c | ◐ (essayé sur émulateur API 23 contre un faux serveur : panne, refus, accord ; jamais envoyé au vrai serveur ; SMS / e-mail et Android 4.1 à 4.4 pas essayés) |
| Tutoriels et accueil (`Tour` : le vrai bouton éclairé et utilisable, la carte, les gestes, l'avance quand le geste est fait ; les 4 tutoriels et leurs textes tirés de `registry.ts` par `scripts/legacyTexts.mjs` ; liste du culte mise de côté pendant le sien ; `OnboardingActivity` : verset quotidien, « efa mahay? », invitation au culte ; première utilisation : confidentialité, couleurs, accueil, tutoriel) | `OnboardingGateScreen.tsx`, `CultIntroScreen.tsx`, `TutorialContext`, `TutorialOverlay`, `TutorialIcons`, `App.tsx` | 14d | ◐ (les 4 déroulés en entier sur émulateur API 23 ; le doigt dessiné d'avant Android 4.4 pas vu à l'écran) |
| À propos, confidentialité, aide (`AboutActivity`, `PrivacyPolicyActivity`, `HelpActivity` « Toro-lalana » ; texte tiré du code RN par `scripts/legacyTexts.mjs`) | `AboutScreen.tsx`, `HelpScreen.tsx`, `PrivacyPolicyScreen.tsx` | 14a, 14d | ◐ (essayé sur émulateur API 23 ; questions au mainteneur : le lien « naoty » ouvre la fiche Play de l'appli RN, et le texte parle d'envois HTTPS) |
| Écran allumé pendant la lecture (`MainActivity.onResume`, interrupteur dans À propos, clé `@keep_screen_on`). Nom de Jésus : le RN change seulement Jesosy / Jesoa, sans couleur ; fait au lot 6 | `useKeepAwake.ts`, `KeepAwakeModule.kt`, `JesusNameContext` | 14a | ◐ |
| Mise à jour depuis le site | `appUpdate.ts` (saveur direct) | 15 | ☐ |
| Annuler | `UndoBar` | 8 | ☐ |

## Reste du lot 6

Valeurs : `docs/legacy-ui-spec.md` (tirée du code de `main`, commit 304ffd4).

- Fait : titres de la barre du haut (1.4), barre du haut et barre du bas flottante (1, 2), lecteur Bible : en-tête de chapitre, versets, numéros remontés, titres de section (3.3–3.5), lecteur cantiques : en-tête, cartes de strophe, refrain après chaque strophe (4.2–4.4), pavé des cantiques et ses règles (7), couleur principale (8.2, sans écran de choix : lot 15), menu : bouton rond `?`, pastille A+ / % / A−, carte (5), sélecteur Bible : onglets Boky / Toko / Andininy, en-tête ← / ×, deux colonnes de livres avec filtre, grille des chapitres, étape des versets, verset seul surligné ou plage avec bandeau `Asehoy ny toko manontolo` (6, 3.3, 3.6, 3.7).
- Fait ensuite : menu complet (5) : voile, flèche, carte, tuiles et lignes avec leurs icônes dessinées, choix Jesosy / Jesoa appliqué au texte de la Bible, interrupteur soleil / lune, pastille A+ / % / A− dans la barre du haut ; voile chaud du mode sombre (8.1) ; glissement horizontal Baiboly / Fihirana (2.3) ; loupe et hamburger aux mesures de la spec (1.5).
- Animations : pastille du bas qui glisse (220 ms), menu qui apparaît (140 ms, léger rebond), hamburger qui devient X (300 ms), pavé des cantiques en fondu.
- Fait au lot 7b : recherche dans le texte du sélecteur Bible (6.3).
- À faire : glissement animé des curseurs Jesosy / Jesoa et soleil / lune (180 ms) ; mode « téléphone lent » sans animation ; captures côte à côte.
- Écarts voulus : pas de texte justifié avant Android 8 (l'API n'existe pas).
- Corrigé le 8 déc. 2026 (e33c741) : sur Android 8 et plus, des fins de ligne justifiées étaient coupées à droite. En justifiant, le découpage « haute qualité » d'Android casait un mot de plus en comptant sur des espaces rétrécies d'un tiers, que le dessin ne rétrécit pas. Le lecteur et la liste de versets passent par `Ui.justify` (découpage simple : la justification ne fait plus qu'étirer). Écart possible : les coupures de ligne peuvent différer un peu de l'appli RN, qui garde le découpage « haute qualité » (et dont le texte déborde sans doute de quelques pixels dans sa marge de 16 : non vérifié).
- Gestes des lecteurs (double-tap = feuille d'actions, appui long = surlignage) : arrivent avec le lot 8, avec les écrans qu'ils ouvrent.

## Aspect visuel

| Élément | Source React Native | Ancien | État |
|---|---|---|---|
| Palette et couleurs personnalisables | `src/theme/personalizationPalette.ts` | ressources générées, sur le modèle de `scripts/generateAndroidThemeColors.js` | ☐ |
| Typographie | `src/constants/Typography.ts`, `src/theme/responsive.ts` | mêmes tailles et graisses, polices embarquées s'il y en a | ☐ |
| Icônes et illustrations | `assets/illustrations/*.svg`, `AppIcons/`, `MenuIcons` | SVG → PNG par densité à la construction | ☐ |
| Formes (coins, ombres, pastilles) | `StyleSheet` | `shape` drawables, 9-patch | ☐ |
| Animations (pastille glissante, menus) | `useSlidingPill`, Reanimated | animations simples, même écran final | ☐ |

## Points à surveiller

- **Taille :** la base Bible fait 30 Mo une fois installée (dont 15 Mo de références croisées). Les téléphones Android 1.6–2.2 ont parfois moins de 200 Mo libres. Il faudra vérifier l'espace avant la copie et afficher un message clair si ça ne passe pas.
- **Taille de l'APK :** les bases non compressées donnent un APK de 33 Mo (lot 6). Avec la copie au premier lancement, cela fait environ 65 Mo sur le téléphone. Piste : compresser les bases par morceaux de moins de 1 Mo et les décompresser à la copie.
- **Fichiers dans l'APK :** sous Android 2.3, un fichier compressé dans l'APK ne peut pas dépasser 1 Mo. Les bases sont donc stockées **non compressées** (`noCompress "db"`), ou découpées en morceaux.
- **FTS3 :** il manque peut-être sur certains SQLite d'Android 1.6–2.1. L'appli le teste au lancement et se rabat sur `LIKE`, avec les mêmes résultats mais plus lentement.
- **Données de l'utilisateur :** la version Ancien a son propre identifiant. Elle ne reprend pas les notes ni les favoris d'une copie React Native du même téléphone. C'est rarement un problème, car un téléphone sous Android 7 n'a pas besoin de la version Ancien.

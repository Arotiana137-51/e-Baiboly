# Relais entre les sessions Claude

Deux Claude Code travaillent sur ce chantier, **jamais en même temps** :
le Claude **local** (VS Code, sur l'ordinateur du mainteneur) et le Claude
**cloud** (claude.ai/code). Le mainteneur décide qui travaille. La branche
`claude/android-legacy-support-9i50t3` est le seul point de rencontre, et ce
fichier est le témoin qu'on se passe.

## Règles du relais

1. **En prenant la main :**
   `git fetch origin claude/android-legacy-support-9i50t3` puis
   `git pull --ff-only`. Lire ce fichier (section « État du relais »), puis
   `docs/legacy-parity.md`.
2. **Pendant le travail :** commit et push à chaque étape qui compile (pas
   seulement en fin de lot), pour que rien ne soit perdu si la session
   s'arrête d'un coup (fin des tokens, ordinateur éteint).
3. **En rendant la main** (fin de lot, fin des tokens, ou demande du
   mainteneur) :
   - Si du travail n'est pas fini, le committer quand même, avec un message
     qui commence par `WIP:`, s'il compile. Sinon, le décrire ici sans le
     committer.
   - Mettre à jour « État du relais » ci-dessous : qui, quand, dernier
     commit, ce qui est fini, ce qui est en cours (fichiers, ce qui reste à
     faire), le prochain pas exact, et les questions pour le mainteneur.
   - Commit (`Relais: ...`) et push. **Vérifier que le push est passé**
     (`git status -sb` ne doit pas afficher `ahead`).
4. Si un push est refusé parce que l'autre a poussé entre-temps :
   `git pull --no-rebase`, résoudre, pousser. Jamais de `--force`.
5. Tout le reste suit `android-legacy/CLAUDE.md` : jamais `main`, petits
   lots, mêmes fonctions et même aspect que l'appli RN.

## État du relais

- **Dernière main :** session locale (VS Code), 10 décembre 2026.
- **Dernier commit de travail :** le commit « lot 13b, WIP » (voir `git log`).
  Il compile et les tests passent.
- **Fini :** lots 1 à 10 : 10a références croisées, 10b dictionnaire (logique
  identique au RN, `DictionaryParityTest`), 10c références cliquables dans le
  texte du lecteur ; 11a, Fanekem-pinoana (`MiscActivity`) ; 11b-1, la logique
  de Teny ho anao (`LifeSituations.java`, `LifeSituationsTest`) ; 11b-2, l'écran
  Teny ho anao (`TenyHoAnaoActivity`, `TenyStore`) ; 12, le rappel de lecture
  (`Reminders`, `ReadingReminderActivity`) ; 13a, le widget (`Widget`). Écrans essayés
  sur émulateur API 34. Détail :
  `GUIDE-LOCAL.md`, section 6, et `docs/legacy-parity.md`.
- **En cours :** lot 13b, la base seulement, aucun écran écrit :
  - `Earth.java` : thème sable, en-tête, `pill`, `footer`, `framed`, recopiés de
    `TenyHoAnaoActivity`. Personne ne l'utilise encore : `TenyHoAnaoActivity` a
    toujours ses propres copies, à remplacer par `Earth`.
  - `scripts/widgetLookFixtures.mjs` (lancé) écrit `assets/palette.txt` (lignes
    `P id hex nom` dans l'ordre RN, `H hex` par teinte, utile aussi au lot 14) et
    `app/src/test/resources/widget-look-parity.txt` (`C` = `lookForColor`, `I` =
    `widgetInk`, `N` = `nightLook`). Le Java et son test restent à écrire.
- **Prochain pas exact :**
  1. `WidgetLook.java` : `lookForColor`, `widgetInk`, `nightLook` avec
     `ColorMath`, les `PRESET_LOOKS`, le stockage `settings.widget.look`,
     `.followDark`, `.text` ; `WidgetLookTest` contre le fichier ci-dessus
     (comparer des couleurs, pas du texte : le RN mélange les majuscules).
  2. `Widget.look()` ne lit que la couleur de l'appli : lui faire lire le look,
     la police, la taille, l'encre et la photo (`widgetBackground.jpg`, voile).
  3. Écran « Lokon'ny widget » (`WidgetLookScreen.tsx`, `LookGrid` de
     `LookPicker.tsx`), puis le raccourci ⚙ du widget, caché dans `Widget.build`.
  4. « Inona ilay widget? » (`WidgetGuideScreen.tsx`, `widgetGuide.android.ts`),
     l'étape « mettre le widget » (`requestPinAppWidget`, Android 8+), et les
     `comingSoon()` de `TenyHoAnaoActivity`.
- **Pas vérifié :** les lots 11b-2, 12 et 13a n'ont été essayés que sur l'API 34,
  ni sur l'API 23 ni sur un vrai vieux téléphone. Le rappel a été déclenché à la
  main (root), pas par l'alarme à son heure, ni après un redémarrage. Pour le
  widget, `setBackgroundResource` dans les RemoteViews dès Android 2.2 est une
  supposition (`Widget.build`).
- **Questions pour le mainteneur :** « Adika » pour copier ; format de date
  de l'historique ; message « Ho avy tsy ho ela amin'ity version ity. » ; le
  guide du widget du RN montre un Galaxy sous One UI 8, or on ajoute un widget
  autrement sur Android 1.6 à 6 : quelles images et quels textes malgaches ?
- **Main donnée à :** la prochaine session, locale ou cloud.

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

- **Dernière main :** session locale (VS Code), 9 décembre 2026.
- **Dernier commit de travail :** le commit « lot 13a » (voir `git log`).
- **Fini :** lots 1 à 10 : 10a références croisées, 10b dictionnaire (logique
  identique au RN, `DictionaryParityTest`), 10c références cliquables dans le
  texte du lecteur ; 11a, Fanekem-pinoana (`MiscActivity`) ; 11b-1, la logique
  de Teny ho anao (`LifeSituations.java`, `LifeSituationsTest`) ; 11b-2, l'écran
  Teny ho anao (`TenyHoAnaoActivity`, `TenyStore`) ; 12, le rappel de lecture
  (`Reminders`, `ReadingReminderActivity`) ; 13a, le widget (`Widget`). Écrans essayés
  sur émulateur API 34. Détail :
  `GUIDE-LOCAL.md`, section 6, et `docs/legacy-parity.md`.
- **En cours :** rien.
- **Prochain pas exact :** lot 13b : « Lokon'ny widget » (`WidgetLookScreen.tsx`,
  clés `settings.widget.look`, `.followDark`, `.text` de `dailyVerseWidget.ts`),
  « Inona ilay widget? » (`WidgetGuideScreen.tsx`), le raccourci ⚙ du widget
  (caché pour l'instant dans `Widget.build`) et l'étape « mettre le widget » de
  `TenyHoAnaoActivity` (`requestPinAppWidget`, Android 8+). `Widget.look()`
  ne lit encore que la couleur de l'appli.
- **Questions pour le mainteneur :** « Adika » pour copier ; format de date
  de l'historique ; message « Ho avy tsy ho ela amin'ity version ity. ».
- **Main donnée à :** session locale (en cours).

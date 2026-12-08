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

- **Dernière main :** session locale (VS Code), 8 décembre 2026.
- **Dernier commit de travail :** fd59fbf (WIP lot 9b). Le commit suivant
  met à jour les docs et ce fichier.
- **Fini :** lots 1 à 8d. Le 8d : poignées de sélection, barre de marge des
  notes, remontée au-dessus de la feuille d'actions ; corrigés en route :
  feuille d'actions vide, clavier de la bulle de note, scripts de fixtures
  sous Windows (détail : `GUIDE-LOCAL.md`, section 6). Essayé sur émulateur
  API 23 et 34. Puis le texte justifié coupé à droite sur Android 8+,
  corrigé (e33c741). Lot 9a (d74309b) : `CultMode`, `CultModeActivity`,
  essayé sur émulateur API 34 (ajout, glisser, « Esory », ▶ / ⏸, état sauvé
  au format RN).
- **En cours :** lot 9b, poussé en WIP (fd59fbf) : `CultPlayer.java`,
  `ColorMath.java`, et dans `MainActivity` `applyCultEntry`,
  `showCultEntry`, `refreshCult`, `cultControls`, `setVerses` (plage d'un
  verset, `oneVerseRange`) et le retour de `CultModeActivity`
  (`request == CULT`). Compile, tests JUnit OK. **Pas encore vu à l'écran.**
- **Prochain pas exact :** vérifier 9b sur émulateur ou en CI (captures) :
  au lancement avec une séance active, le lecteur s'ouvre sur l'entrée
  courante ; barre de segments sous la barre du haut ; ⏮ ■ ⏭ à 88 dp du bas,
  ⏮ grisé sur la première entrée et ⏭ sur la dernière ; ■ arrête sans
  bouger le lecteur ; une plage d'un verset montre « :16 » et le bandeau
  « Asehoy ny toko manontolo ». Corriger si besoin, retirer « WIP », mettre
  `docs/legacy-parity.md` à jour, puis lot 10 (dictionnaire, références
  croisées).
- **Questions pour le mainteneur :** « Adika » pour copier ; format de date
  de l'historique ; message « Ho avy tsy ho ela amin'ity version ity. ».
- **Main donnée à :** session cloud (fin des tokens de la session locale le
  8 décembre 2026).

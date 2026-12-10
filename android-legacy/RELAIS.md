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
- **Dernier commit de travail :** le commit « lot 16b » (voir `git log`).
- **Fini :** lots 1 à 10 : 10a références croisées, 10b dictionnaire (logique
  identique au RN, `DictionaryParityTest`), 10c références cliquables dans le
  texte du lecteur ; 11a, Fanekem-pinoana (`MiscActivity`) ; 11b-1, la logique
  de Teny ho anao (`LifeSituations.java`, `LifeSituationsTest`) ; 11b-2, l'écran
  Teny ho anao (`TenyHoAnaoActivity`, `TenyStore`) ; 12, le rappel de lecture
  (`Reminders`, `ReadingReminderActivity`) ; 13, le widget (`Widget`,
  `WidgetLook`, son guide) ; 14a, couleurs, À propos, confidentialité ;
  14b, partage en image ; 14c, signalement ; 14d,
  tutoriels, aide, première utilisation ; 15, mise à jour et correctifs de texte. Écrans essayés
  sur émulateur API 34. Détail :
  `GUIDE-LOCAL.md`, section 6, et `docs/legacy-parity.md`.
- **En cours :** rien. Toutes les fonctions du RN sont là ; du lot 16 il ne reste
  que la validation du mainteneur.
- **Réponses du mainteneur (10 décembre 2026) :** les fichiers du site passent aussi
  par le Worker Cloudflare des signalements pour Android 4.1 à 4.4 ; « Hanome naoty »
  reste ; mêmes images du guide du widget pour tous ; texte de confidentialité propre
  à cette version (`ANCIEN` dans `scripts/legacyTexts.mjs`, malgache à relire). Il n'a
  pas de très vieux téléphone.
- **Prochain pas exact :** faire déployer le Worker par le mainteneur (point suivant),
  puis lire dans le journal CI d'Android 4.1 et 4.4 que les correctifs arrivent. Lot 17
  (signature, page de téléchargement, clé `ancien` de `latest.json`) : jamais sans
  son accord.
- **Worker à déployer :** `cloudflare/issue-report-worker`, route `GET /site/...` et
  codes HTTP corrigés (le serveur en ligne répond 200 même à un refus). Il sert aussi
  l'appli publiée : ne pas déployer sans accord. `yarn install`, `yarn wrangler login`,
  `yarn wrangler deploy --keep-vars` (sans `--keep-vars`, une variable réglée dans le
  tableau de bord serait effacée). Tant que ce n'est pas dans `main`, un déploiement
  fait depuis `main` retirerait la route.
- **Vérifié en CI (48571205252) :** les émulateurs Android 4.1 et 4.4 joignent le Worker en
  HTTPS. Il répond encore « not_found » : la route n'est pas déployée.
- **Certificats :** github.io passe par Let's Encrypt, qu'Android ne connaît que
  depuis la 7.1.1. `Net` apporte ces racines. Le navigateur d'un vieux téléphone
  refusera sans doute la page de téléchargement, et l'appli RN sur Android 7.0 ne
  doit plus recevoir de correctifs : à vérifier avant le lot 17.
- **Pour essayer sans l'accueil :** mettre dans `shared_prefs/ancien.xml`
  `privacy_policy_accepted_v1` et `@onboarding_done` à `true` (comme la CI).
- **Essais d'envoi :** ne jamais envoyer de faux rapport au vrai serveur.
  Changer `Reports.ENDPOINT` le temps d'un essai local (http://10.0.2.2:port).
- **À relire :** 9 lignes de `docs/legacy-parity.md` sont encore à ☐ (recherche,
  stockage, annuler, aspect visuel). Le code existe pour la plupart, mais personne
  ne les a revues une par une.
- **Pas vérifié :** aucun essai sur un vrai vieux téléphone, ni sous Android 6.
  L'étape « mettre le widget » (Android 8+) n'a pas été vue à l'écran. Pour le
  widget, `setBackgroundResource` dans les RemoteViews dès Android 2.2 est une
  supposition (`Widget.build`).
- **Questions pour le mainteneur :** « Adika » pour copier ; format de date
  de l'historique.
- **Main donnée à :** la prochaine session, après les réponses du mainteneur.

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
- **Worker déployé par le mainteneur le 10 décembre 2026** (version 9d16bba7, code de
  `cloudflare/issue-report-worker` sur cette branche). Vérifié : fichiers identiques à
  ceux du site, refus en 400 / 404 / 405, émulateurs Android 4.1 et 4.4 servis (CI
  48571205252, essai 2). Pas vérifié : un vrai signalement de bout en bout depuis.
- **Attention :** ce code n'est pas dans `main`. Un déploiement fait depuis `main`
  retirerait la route `/site` et remettrait le bug des codes HTTP. Version d'avant :
  23efeee1-2ade-4a9f-8e38-86a6204c9e0d. Ne jamais déployer sans son accord.
  Ce code attend sur la branche `feature/report-worker-site-route` (partie de `main`,
  à fusionner par le mainteneur). La phrase sur les plantages de l'app du Play Store
  attend sur `feature/crash-reports-privacy-note` (malgache à relire).
- **Captures côte à côte (11 déc.) :** 25 écrans, 7 corrigés ; page pour le mainteneur
  https://claude.ai/artifact/Hzwph4Yeq2M2yevTMk8HY4 (privée, à lui de la partager). Pas encore comparés : la barre
  « Annuler », la carte de partage, le signalement, le lecteur du culte.
- **Lot 17a (11 déc.) :** signature avec la même clé que l'appli RN (accord du mainteneur :
  « même signature partout » ; la version Ancien reste une appli à part,
  `com.ebaiboly.ancien`). Le workflow « Android site release » n'ajoute l'APK Ancien
  que si on coche « ancien ». Il n'existe que sur cette branche, pas sur `main`.
- **Navigateur des vieux téléphones (11 déc.) :** Android 4.4 refuse les certificats de
  github.io, GitHub et du Worker. Choix du mainteneur (14 déc.) : la mise à jour se
  télécharge dans l'appli (lot 17b, `Updates.download`, `Net.apk`), par la nouvelle route
  `GET /apk/...` du Worker, déployée par le mainteneur le 14 déc. (version 3cabca18 ;
  pour revenir en arrière : version 9d16bba7). Vérifié en ligne : un APK absent de
  GitHub donne 404, un autre nom est refusé, `/site` répond toujours. Pas encore de
  vrai téléchargement : aucune version ne contient l'APK pour téléphones anciens.
  Le même code du Worker est sur `feature/report-worker-site-route` (d1b3149).
- **Site publié le 14 déc. 2026 (accord du mainteneur) :** version GitHub v1.4.5
  « hors Google Play » (tag sur 9872015, 5 APK Android 7.0+ signés avec la clé d'envoi
  BF:A9:9C:2F…:9E:99:C6, mêmes bases que `release/1.4.5`), page `docs/download/` et
  lien depuis l'accueil posés seuls sur `main` (7b23d17, sans fusion), même contenu sur
  cette branche (37ab6a4). `ancien` vaut `null` : l'appli pour téléphones anciens n'est
  pas publiée. Vérifié en ligne : page, `latest.json` (aussi par le Worker), les 5 liens.
  Le workflow « Android site release » n'a pas servi (il n'existe pas sur `main`, et les
  secrets `ANDROID_KEYSTORE_*` manquent) : build fait sur ce PC.
- **Nouvelle page de téléchargement en ligne (14 déc., accord du mainteneur) :** `main`
  e351645 (page + 4 images, `latest.json` inchangé), même contenu ici (b9a0bb0). Vraies
  captures de l'appli (mode démo d'Android pour la barre d'état), chiffres tirés des
  bases, détection du téléphone. Chrome récent renvoie toujours « Linux armv81 » : le
  bouton propose alors l'APK universel (l'ancien script donnait l'armv7, qui ne
  s'installe pas sur un téléphone 64 bits seulement). Malgache des nouveaux textes à
  relire par le mainteneur.
- **Build du site sur ce PC, pièges :** depuis `App_AndroidLegacy`, un chemin du build
  natif de reanimated dépasse 260 caractères (« build.ninja still dirty after 100
  tries ») : construire depuis un worktree au chemin court (`C:\Users\Arotiana\ebw`).
  `subst` ne suffit pas (Node résout le vrai chemin). Ne pas lancer `yarn build:database`
  ici : il refait une base de la Bible différente (version 20261214) ; les bases suivies
  par git sont celles du Play Store.
- **Prochain pas exact :** relecture du malgache de confidentialité et de la page de
  téléchargement par le mainteneur, validation de l'aspect sur cette page, puis la suite du lot 17 (signature, page de téléchargement, clé `ancien`
  de `latest.json`), jamais sans son accord.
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

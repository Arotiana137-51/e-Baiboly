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

### Passation du 14 décembre 2026 (le mainteneur change de modèle)

- **Dernière main :** session locale (VS Code), 14 décembre 2026, fin d'après-midi.
- **Derniers commits :** cette branche `13251ce` puis ce relais ; `main` `7e853f2`
  (page de téléchargement seulement). Rien en cours, rien de non poussé.
- **Libellé du widget : corrigé** (`5170e2e`, sur cette branche, choix du mainteneur :
  « la branche qui détient toutes les nouvelles choses »). Cause : `letterSpacing` sur
  `widget_label` (ellipsize + alignement à droite) ; retiré dans les deux applis
  (`android/.../widget_daily_verse.xml` et `android-legacy/.../widget_daily_verse.xml`).
  Vérifié sur émulateur API 34 à la taille 4×2 : appli pour téléphones anciens (build
  debug) et appli RN (APK du site reconstruit et signé, installé par-dessus la 1.4.5) :
  « 'ENY HO ANA… » devient « TENY HO ANAO … ». Les APK publiés (v1.4.5) n'ont pas encore
  la correction : elle partira avec la prochaine version, du site comme du Play Store.
- **Compteur du widget (choix du mainteneur, 14 déc.) :** un jour de parcours, le libellé
  est « 1/21 andro » au lieu de « Teny ho anao · 1/21 » (`planLabel` du RN, `Widget.java`),
  pour tenir en 4×2. « Teny ho anao » reste pour un parcours sans durée. Vu à l'écran sur
  l'appli pour téléphones anciens (« 1/21 ANDRO ») ; côté RN, test `dailyVerseWidget` à jour.
  La capture `teny.jpg` de la page montre encore l'ancien libellé : à refaire après la
  prochaine version.
- **Correction des fautes (Bible et cantiques), 16 déc. :** pipeline de relecture dans
  `C:\Users\Arotiana\Documents\e-Baiboly\text-check` (hors git ; consignes dans
  `tools/BRIEF.md`). `node scripts/merge.js <dépôt> <text-check>` confronte les constats au
  texte actuel (« gone » = déjà corrigé). Appliqués : les 197 constats nets (`5432129`,
  bases 20261216, correctifs OTA `docs/patches/*/20261216.json`), sauf FF 73:2
  « mankalaza » et Fifohazana 26:3 « samie », laissés au mainteneur. Restent ~911 constats
  « à décider » (choix malgaches du mainteneur, à présenter par lots) et 650 unités de la
  Bible jamais lues (tranches b01–b26, b42–b44, et 13 à finir). Correctifs OTA 20261216
  publiés le 16 déc. avec l'accord du mainteneur (`main` 02c8dad, les 4 fichiers de
  `docs/patches` seulement), servis par Pages et par le Worker ; vérifié sur émulateur :
  l'appli pour téléphones anciens passe de 20261204 à 20261216 au lancement (Jeremia 50:19
  « Efraima »). Les bases de `main` (assets) restent en 20261204 : les applis se mettent à
  jour par les correctifs.
  Lot 2 (16 déc., choix du mainteneur un par un) : les 41 constats Bible « confiance haute »
  + FF 73:2 + Fifohazana 26:3 (`8781da5`, bases et correctifs 20261217, sur la branche ;
  à publier sur `main` avec son accord). Lev 17:14 : doublon retiré (option a).
  Correctifs 20261217 publiés sur `main` (ed9d9e8) avec l'accord du mainteneur.
  Lot 3 (17 déc., portion `text-check/portions/p001`, acceptée en bloc) : 27 corrections
  Bible (bases et correctif 20261218, sur la branche ; à publier sur `main` avec son
  accord). Salamo 36:1 et Ohabolana 1:7-8 : titres remis à leur place à la main.
  Isaia 51:6 corrigé (option b), Asa 14:3 point final seulement (option a).
  Lot 4 (17 déc., portion p002, acceptée en bloc) : 36 corrections Bible (bases et
  correctif 20261219, sur la branche ; 20261218 et 20261219 à publier ensemble sur `main`
  avec son accord). En plus : Joba 12:25 « mazava » (même faute qu'Isaia 5:20, manquée
  par les lecteurs). Ses choix : Ohabolana 4:12 « tery », Isaia 32:1 « hanapaka »,
  Isaia 37:20 « ry » retiré.
  Lot 5 (20 déc., portion p003, acceptée en bloc) : 37 corrections Bible, surtout de la
  ponctuation, plus Joba 17:8 « mpihatsaravelatsihy » (bases et correctif 20261220).
  Correctifs 20261218, 20261219 et 20261220 publiés sur `main` (18991c2) le 20 déc., avec son accord.
  Le changement Jesosy/Jesoa garde maintenant les majuscules du texte (7b81398, dans les deux
  applis ; arrive avec la prochaine version, pas par correctif). Les fixtures de parité de
  l'appli Ancien se régénèrent après chaque lot de corrections de texte (scripts
  `scripts/*Fixtures.mjs`), sinon DailyVerses, Dictionary et SearchParity échouent.
  Lot 6 (22 déc., nets du 2e lot, liste `text-check/portions/nets-002.md`, accepté en bloc) :
  336 corrections (Genèse à II Tantara, FFPM 505:3), bases et correctifs 20261222. Écartés :
  I Tantara 6:63 et 12:8 (« an'efitra » est la forme du texte). Correctifs 20261222 publiés
  sur `main` (e729dc4) avec son accord. `text-check/scripts/merge.js` classe maintenant
  « fait » une addition déjà appliquée (« X » → « X. »).
  Lot 7 (22 déc., portion p004, acceptée) : 36 corrections de sens (tanana/tanàna,
  lalana/lalàna, Jeho, Seira, Kartana, Jatniela, II Tantara 21:9 « mpanapaka »), Genesisy 6:20
  fragment doublé retiré, note de Jesorona remise en Deoteronomia 32:15 (base et correctif
  20261223, sur la branche, pas encore publiés). En attente du texte imprimé : Mpitsara 11:27,
  Genesisy 41:56 et Nomery 7:86 ont perdu une fin de phrase ; bible.com MG1865 a les mêmes
  trous (même saisie).
  Lots 8 à 13 (22-23 déc., portions p005 à p014) : le mainteneur a dit « fais ce qui est juste,
  ne demande plus pour cette session ». Les corrections sûres sont appliquées et publiées
  (correctifs 20261223 à 20261228 sur `main`), les vrais choix sont laissés dans les portions
  (« À toi de choisir ») sans être appliqués. Décisions prises : les 7 « n'Jehovah » unifiés en
  « n'i Jehovah » ; les 9 notes « herema » de Josoa renvoient à Levitikosy 27:28 ; « irery tsy
  mifora irery » → « ireny … ireny » (I Samoela 31:4, I Tantara 10:4) ; « an'efitra » et
  « zanakaolahy » gardés ; majuscule de début de vers gardée en poésie. Outils (scratchpad de la
  session) : pwrite.py, cycle.sh (construction + tests), publish.sh (correctifs seuls sur `main`).
  Lecture de nuit dans le cloud (16 déc.) : `text-check` est aussi le dépôt privé
  `Arotiana137-51/e-baiboly-text-check` (consignes : `CLOUD.md`). Tâche planifiée du
  mercredi 23 h (compte arotiana@tottup.com, trig_01KgKPX8WHvQP9TgDRS815cd) ; celle du
  vendredi tourne sur le compte arotiana4612@gmail.com (trig_01CrV8ra8y9EKbsDb5TZK2iF, vendredi 23 h).
  Seulement ces deux nuits (choix du mainteneur). Une fois la lecture finie, les mêmes
  passages préparent les constats « à décider » par portions de 40 dans
  `text-check/portions/` (pNNN.md en français, pNNN.jsonl avec les textes exacts) : le
  jour, les montrer au mainteneur et appliquer ce qu'il accepte. Le jour : `git pull` dans
  `text-check`, puis `scripts/merge.js`, puis des portions au mainteneur.
  Lots 14 et suivants (23-24 déc.) : portions de jour p015 à p024 appliquées (cantiques jusqu'à
  20261225). La lecture de nuit est finie (nuit du 23 déc.) et a préparé p024 à p045. Le 24 déc.,
  toutes leurs corrections nettes sont appliquées et publiées (patchs Bible 20261232 à 20261234,
  cantiques 20261226 et 20261227). Les écarts sont notés dans `text-check/portions/appliquees.md`,
  et les choix de langue restants dans `text-check/portions/` : `a-choisir-cantiques.md` (49, le
  mainteneur les vérifie un par un) et `a-choisir-bible.md` (29 : mots rares, texte imprimé). Règle
  du mainteneur pour la Bible (24 déc.) : prendre le sens de l'hébreu ou du grec et choisir ce qui
  le rend en malgache dans le contexte ; 42 passages tranchés ainsi (`bible-tranche.md`, Bible 20261236). Lot 3 des nets (165, `nets-003.md`) publié en
  Bible 20261235 ; les 3 « apply » que `merge.js` montre encore sont voulus (« an'efitra » gardé
  deux fois, Obadia 1:12 en « ; » comme 1:13). Une version de
  base peut dépasser le calendrier (20261232) : c'est un entier croissant, et les deux applis
  acceptent 20000000 à 99999999. Avec la lecture finie, les nuits du mercredi et du vendredi
  n'ont plus rien à faire tant qu'on ne leur donne pas une autre tâche.
  Réponses du mainteneur aux deux listes (24 déc., commit 62dfd24), publiées :
  - Bible 20261237 : 19 notes « Dikany » (`[*Dikany araka ny hebreo: …]`, liste dans
    `text-check/portions/notes-dikany.md`). I Samoela 25:21 et Josoa 13:6 sont rétablis avec les
    mots de MG1865.
  - Cantiques 20261228 : 23 corrections. Pour FF et FFPM, la copie FJKM en diapositives (dépôt
    GitHub `tonymushah/A_Baiboly_Sy_Fihirana`) a servi de troisième copie.
  - Le résultat est écrit sous chaque réponse (« Fait ») dans les deux listes.
  - La ligne de l'écran « Momba » sur l'étude du sens (RN `AboutScreen.tsx`, Ancien
    `AboutActivity.java`) partira avec la prochaine version des applis.
  Notes « Dikany » sur les autres mots obscurs (24 déc., demande du mainteneur), publiées :
  - Lot 2, Bible 20261238 (commit 99123c9) : 107 notes sur les mots rares que la lecture de
    nuit avait marqués « doute ».
  - Lot 3, Bible 20261239 (commit a195d71) : 568 notes. Ce sont les mots rares de la Bible dont
    même la racine n'apparaît plus dans Wikipédia en malgache (19 M de mots). Le dictionnaire
    `Rohan29-AN/rakibolana_malagasy` (GitHub) a servi à comprendre, pas à copier. 1 748
    candidats ont été lus ; les noms, les formes transparentes et les objets du culte sont
    laissés sans note.
  - Lot 4, Bible 20261240 (commit a2ba08b, `main` 3c06f87) : 144 notes sur les mots composés
    à trait d'union et les formes élidées (« -n' », « -k' »). Chaque partie est ramenée à sa
    forme pleine (fin -na/-ka/-tra, mutation défaite) avant la recherche dans Wikipédia ;
    363 candidats lus. Les familles très fréquentes restent sans note (« maninjitra » 70 fois,
    « mitataovovonana » 19, « sondrian-tory » 12). Erreur du lot 3 corrigée : en II Mpanjaka 4:20,
    la note « antoandro be » était sur « nampofoiny », elle suit maintenant
    « mandra-pitataovovonan'ny andro ». Les 675 paires mot/note des lots 2 et 3 ont été relues :
    pas d'autre erreur de ce genre trouvée.
  - Lot 5, Bible 20261241 (commit ec0fd03) puis 20261242 (68503fa) : 459 notes sur les
    familles fréquentes (« efoda », « androtrizay », « sabora », « mitataovovonana »,
    « ampongabendanitra », « famoloana », « mipaoka »…), une par chapitre, sur la première
    occurrence, sauf si le chapitre explique déjà le mot. 20261242 retire la note mise par
    erreur sur le nom propre Efoda (Nomery 34:23). Outils : `obscure5.py`, `dec-lot5.py`
    (règles par famille), `dec-lot5-frozen.json` (les décisions telles qu'appliquées).
  - Cantiques (28 déc.) : 129 notes `[*Dikany: « mot » : …]` à la fin des strophes (FFPM, FF,
    Antema ; pas Fifohazana, trop de dialecte). Code : `src/utils/hymnNotes.ts` (RN) et
    `HymnNotes.java` (Ancien) sortent les notes du texte, le lecteur les écrit sous la strophe ;
    tests `hymnNotes.test.ts`, `HymnNotesTest` (fixture `scripts/hymnNotesFixtures.mjs`).
    **Pas de correctif Internet pour ces notes** : les applis installées les afficheraient
    brutes. Le plancher des cantiques est relevé à 20261229 (`scripts/utils/patchFloors.js`) :
    le prochain correctif cantiques portera ce `minBaseline`, les téléphones restés sur une
    ancienne version de l'appli attendront la mise à jour. Les notes arrivent avec la prochaine
    version des applis (base des cantiques incluse).
  - Surlignages (28 déc., accord du mainteneur) : ils suivent maintenant leurs mots quand le
    texte change (correctif, nouvelle base, Jesosy / Jesoa). Sous `marksText:<clé>`, l'appli
    garde le texte des versets surlignés ; à l'ouverture du chapitre, s'il a changé, les
    positions sont recalées. Code : `src/utils/realignMarks.ts`, `src/services/marksStorage.ts`
    (RN), `Realign.java`, `Marks.java` (Ancien) ; tests `realignMarks.test.ts`, `RealignTest`
    (fixture `scripts/realignMarksFixtures.mjs`). Vu sur émulateur API 34 pour l'Ancien
    seulement. Arrive avec la prochaine version des applis : jusque-là, les correctifs décalent
    encore, et ce qui est déjà décalé le reste (l'ancien texte n'a pas été gardé).
  - Le test `lifeSituations` limite à 250 caractères les versets du widget, note comprise :
    Salamo 139:16 et Isaia 54:4 ont des notes courtes pour cette raison. `widgetcheck.py` le
    vérifie avant le cycle (et regarde aussi les versets du jour).
  - Tout est listé dans `text-check/portions/notes-dikany.md` pour la relecture du mainteneur.
    Outils (scratchpad) : `rare.py`, `obscure2.py`, `obscure4.py` (composés et élidés), `ctx.py`,
    `ctx4.py`, `dikany2.py`, `dec-lot*.py`, `widgetcheck.py`.
  - Bible imprimée de 1889 (28 et 29 déc.), Bible 20261243 et cantiques 20261230 : tout le texte comparé mot
    à mot avec le livre (domaine public, archive.org `nysoratramasinad00lond`) et la copie CrossWire. 1 077 versets
    ou titres changés : phrases et petits mots tombés, mots échangés, notes cassées, accents qui changent le sens
    (lalana / lalàna, tanana / tanàna, ordres), ponctuation. 38 corrections de décembre sont annulées : c'étaient
    de vrais vieux mots. Détail, règle et outils : `text-check/portions/bible-imprimee.md` (et `.txt` pour la liste),
    `text-check/scripts/imprime/`. Le correctif `docs/patches/bible/20261243.json` est prêt sur la branche, pas
    encore sur `main` : à publier avec l'accord du mainteneur seulement.
  - Cantiques 20261230 : 10 corrections (8 oubliées des portions p032 et p033, plus Fifohazana 248). Pas de
    correctif Internet, elles partent avec la prochaine version des applis.
  - Ne pas lire bible.com par script : ses conditions l'interdisent.
  - Cantiques 20261231 (30 déc.) : FFPM, FF 1 à 54 et Antema comparés mot à mot avec fihirana.org et les diapositives
    FJKM. 23 strophes corrigées, dont une ligne perdue (FFPM 281:1). Liste, limites :
    `text-check/portions/cantiques-compares.md`. Pas de correctif Internet, avec la prochaine version des applis.
  - Cantiques 20261232 (30 déc.) : FF 55 à 91 lus à côté des psaumes, accents, majuscules et ponctuation comparés.
    Même fichier, même règle (prochaine version des applis).
  - Cantiques 20261233 (30 déc.) : points ouverts tranchés avec fihirana.org (FFPM 430:1, 655:3 ; 825:4 inchangé),
    ponctuation, 5 chants Fifohazana. Rien ne reste ouvert dans les cantiques.
  Outils de plus (scratchpad) : night.py (liste
  à appliquer depuis une portion de nuit), review.py, next.sh, hy.js (un cantique avec ses autres copies),
  pptxt.py (texte des diapositives FJKM).
- **Page de téléchargement (en ligne) :** https://arotiana137-51.github.io/e-Baiboly/download/
  - Générée par `scripts/buildDownloadPage.js` (tests :
    `__tests__/buildDownloadPage.test.ts`, 12 tests). Pour la refaire :
    `gh release download v1.4.5 -D dist/site -p "*.apk" -p SHA256SUMS.txt`, puis
    `SIGNING_CERT_SHA256=BF:A9:9C:2F:A2:AE:5B:95:47:27:E8:D7:37:7E:81:5E:67:C3:7A:15:5C:C6:02:63:40:A9:BF:28:8C:9E:99:C6 yarn build:download-page`,
    puis effacer `dist/site`. `latest.json` doit rester identique.
  - Images gardées dans git : `e-baiboly.png`, `telefaona(-kely).jpg`,
    `teny(-kely).jpg`, `partage.jpg` (aperçu Facebook/WhatsApp). Les téléphones :
    `scripts/renderSitePhones.py` (recette des captures, mode démo d'Android, en tête).
  - Mise en ligne : un worktree détaché sur `origin/main` hors du dépôt
    (`C:\Users\Arotiana\ebm`), copier seulement les fichiers de `docs/download/`,
    commit, `git push origin HEAD:main`, puis retirer le worktree. Le mainteneur a
    donné son accord pour la page ; chaque push sur `main` relance le build iOS.
  - Choix du mainteneur : aucune mention d'IA sur la page ; rien qui fasse « fait
    par une IA » ; polices Google Fonts (Literata pour les titres, Atkinson
    Hyperlegible pour le texte, chargées seulement si `document.fonts` existe, pour
    épargner 245 Ko de TTF aux vieux navigateurs) ; « Teny ho anao » est ce qui
    distingue e-Baiboly et doit rester en avant ; le widget suit ce que la personne vit.
  - Détection : Chrome récent renvoie toujours « Linux armv81 » ⇒ APK universel.
    `#android-5`, `#android-14`, `#android`, `#iphone` simulent un téléphone sur ordinateur.
  - Malagasy **à relire** par le mainteneur : section « Teny ho anao » (phrase
    d'intro, 3 étapes, phrase de confidentialité), « Ao anatiny » (Teny ho anao,
    Widget, Loko manokana…), fiche sécurité, carte de téléchargement.
- **Ailleurs :** l'aperçu privé de la page sur claude.ai a été supprimé à la demande
  du mainteneur. Émulateurs arrêtés, mode démo désactivé.

### Historique

- **Dernière main avant celle-ci :** session locale (VS Code), 10 décembre 2026.
- **Dernier commit de travail d'alors :** le commit « lot 16b » (voir `git log`).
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
  `subst` ne suffit pas (Node résout le vrai chemin). `yarn build:database` marche ici
  depuis le 16 déc. : l'empreinte des sources ignore CRLF/LF (`autoVersion.hashSources`),
  et refait des bases identiques à celles du dépôt. (Le « 15 Mo » du 14 déc. était une
  lecture faite pendant l'écriture du fichier.)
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
- **Main donnée à :** la prochaine session. Le libellé du widget et son compteur sont faits ; reste la relecture du malgache, puis une prochaine version.

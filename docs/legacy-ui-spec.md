# e-Baiboly : spécification visuelle et fonctionnelle (tirée du code)

Source : dépôt `SmartBaibolyYarn`, branche `main`, commit `304ffd4`. Toutes les valeurs viennent du code lu ; chaque ligne indique `fichier:lignes`. Les chemins sont relatifs à `src/` sauf mention contraire.

Ce qui n'est **pas** dans le code (déduction ou remarque pour la version Java) est signalé par **[hors code]**.

---

## 0. Conventions communes

### 0.1 Unités et arrondis

- Toutes les tailles sont en **dp** (points indépendants de la densité de React Native = dp Android).
- `Math.round` de JS arrondit .5 vers le haut (`Math.round(15.5) = 16`, `Math.round(-2.5) = -2`).

### 0.2 Formules « responsive » (`theme/responsive.ts`)

| Nom | Formule | Lignes |
|---|---|---|
| `scale(n)` | Android : `round(clamp(n × W / 375, 0,85·n, 1,25·n))` ; iOS : `n` | 34-38, 56-59 |
| `verticalScale(n)` | Android : `round(clamp(n × H / 812, 0,85·n, 1,25·n))` ; iOS : `n` | 35, 71-72, 88 |
| `ms(n)` | `round(n + (scale(n) − n) × 0,5)` | 89-90 |
| `fontFor(n, user = 1)` | `max(12, round(ms(n) × user × min(fontScaleSystème, 1,3)))` | 95-96 |
| `isSmall` / `isXSmall` / `isTablet` | `W ≤ 360` / `W ≤ 320` / `W ≥ 600` | 82-84 |

W, H = largeur et hauteur de la fenêtre en dp. `fontScaleSystème` = taille de police réglée dans Android (plafonnée à 1,3).

Dans la barre du haut, la barre du bas, le menu et le sélecteur de cantiques, `fontFor` est appelé **sans** l'échelle utilisateur : A+/A− ne change que le texte des lecteurs.

### 0.3 Taille du texte choisie par l'utilisateur (A+ / A−)

| Valeur | Code |
|---|---|
| Plage 0,8 à 1,6, défaut 1 | `utils/readerFontScale.ts:5-7, 12` |
| Pas de 0,1 : `min(1.6, round((s + 0.1) × 10) / 10)` et `max(0.8, round((s − 0.1) × 10) / 10)` | `screens/MainScreen.tsx:1761-1766` |
| Sauvegarde : clé `font_scale` (AsyncStorage) | `utils/readerFontScale.ts:5`, `MainScreen.tsx:391-404` |

Dans tout le document, **s** = cette échelle utilisateur.

### 0.4 Marges de sécurité (insets)

`top = max(safeAreaTop, StatusBar.currentHeight ?? 24)` sur Android ; `bottom = max(safeAreaBottom, 0)` (`hooks/useAdaptiveInsets.ts:17, 31-38`). **[hors code]** Sur Android 1.6 à 6.0, pas d'affichage bord à bord : `top` vaut la hauteur de la barre d'état et `bottom` vaut 0.

### 0.5 Exemples calculés (Android, police système 100 %, insets haut 24 / bas 0)

| Écran W×H | Barre haut | Bouton icône | ‹‹ ›› | Titre | Loupe | Segment bas | Libellé bas | Menu largeur | Tuile min. | Police tuile / ligne | Pastille cat. | Champ n° | Touche pavé | Largeur pavé |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 320×568 | 56 | 40 | 26 | 15 | 16 | 38 | 13 | 222 | 51 | 12 / 15 | 14 | 19 | 56 | 240 |
| 360×640 | 56 | 42 | 32 | 16 | 19 | 38 | 14 | 250 | 58 | 12 / 16 | 15 | 20 | 63 | 270 |
| 360×780 | 56 | 42 | 32 | 16 | 19 | 40 | 14 | 250 | 58 | 12 / 16 | 15 | 20 | 63 | 270 |
| 411×914 | 57 | 48 | 34 | 19 | 20 | 47 | 17 | 285 | 66 | 13 / 17 | 18 | 23 | 64 | 308 |

---

## 1. Barre du haut (`components/TopBar.tsx`)

### 1.1 Ce qui s'affiche réellement

`MainScreen` appelle `TopBar` **sans** `onHymnalCategoryChange` (`screens/MainScreen.tsx:1446-1455`). La branche « onglets de catégorie » (`TopBar.tsx:112-161`) n'est donc **jamais affichée** : en mode cantiques, la barre est la même qu'en mode Bible, seul le titre change. Les onglets sont décrits en 1.6 pour mémoire.

Quand le sélecteur Bible est ouvert, cette barre est remplacée par `SelectionTopBar` (voir section 6.1).

### 1.2 Conteneur

| Propriété | Valeur | Lignes |
|---|---|---|
| Fond | `theme.colors.navBackground` : couleur principale si l'utilisateur en a choisi une, sinon `#004E64` (mêmes valeurs en clair et en sombre) | 87 ; `contexts/ThemeContext.tsx:62, 79, 172-180` |
| Hauteur totale | `toolbarHeight + insets.top + 6` | 10, 89 |
| `toolbarHeight` | Android : `max(56, scale(52))` ; iOS : `max(44, scale(44))` | 53 |
| Padding | haut `insets.top + 6`, horizontal 10 | 88, 263 |
| Disposition | ligne, `alignItems: stretch` (les boutons prennent toute la hauteur), `space-between` | 258-262 |
| Ombre | `elevation: 4` ; iOS : `#000`, décalage (0, 2), opacité 0,18, rayon 6 | 264-268 |

### 1.3 Éléments, de gauche à droite

| # | Élément | Contenu | Taille / style | Lignes |
|---|---|---|---|---|
| 1 | Bouton précédent | texte `‹‹` (deux U+2039) | largeur `iconButtonWidth` ; police Android `fontFor(isXSmall ? 28 : 32)` graisse 900, iOS `fontFor(26)` graisse 600 ; blanc | 56, 59-60, 93-110, 296-298 |
| 2 | Titre | voir 1.4 | `flex: 1`, centré ; blanc, `letterSpacing 0.15`, une ligne, `adjustsFontSizeToFit` jusqu'à 0,85 ; Android `fontFor(isSmall ? 16 : 18)` graisse 700, iOS `fontFor(isXSmall ? 15 : 17)` graisse 600 | 61-62, 164-182, 299-310 |
| 3 | Bouton suivant | texte `››` (deux U+203A) | comme le n° 1 | 185-202 |
| 4 | Loupe | dessinée avec des vues (pas d'icône) | voir 1.5 | 207-242 |
| 5 | Hamburger | 3 barres animées | voir 1.5 | 245-251 ; `AnimatedHamburger.tsx` |

`iconButtonWidth` = 40 si `isXSmall`, sinon `max(40, scale(44))` (ligne 56). Boutons : `borderRadius 22`, `overflow hidden` (275-280).

### 1.4 Titre affiché

| Mode | Texte | Source |
|---|---|---|
| Bible | `{nom court du livre} {chapitre}`, ex. `Salamo 23`, `Genesisy 1`, `1 Korintiana 13` | `MainScreen.tsx:605-607` ; noms courts `utils/bibleBookNames.ts:1-68` |
| Cantiques, catégorie `ffpm` | `FFPM 12` (clé en majuscules) | `MainScreen.tsx:624-635` |
| Cantiques, `fifo` | `F. Fifohazana 5` | idem |
| Cantiques, `ff` | `F.Fanampiny 12` (sans espace après le point) | idem |
| Cantiques, `antema` | `ANTEMA 3` | idem |
| Cantiques sans catégorie | `Fihirana 12` | idem |

### 1.5 Loupe et hamburger

**Loupe** (`TopBar.tsx:64, 207-242, 281-295`), avec S = `fontFor(isXSmall ? 17 : 19)` :

| Pièce | Géométrie |
|---|---|
| Boîte | S × S |
| Lentille | cercle de diamètre 0,7·S en haut à gauche (0, 0), bordure 2 blanche, fond transparent |
| Manche | trait blanc de 0,34·S × 2, rayon 2, placé à top 0,62·S, left 0,58·S, tourné de 45° |

**Hamburger** (`components/AnimatedHamburger.tsx`), taille 31, blanc :

| Propriété | Valeur | Lignes |
|---|---|---|
| Zone tactile | padding 12, hauteur 48 (largeur 31 + 24 = 55) | 115-121 |
| Barres | 3 barres de 31 × 2,48 (`31 × 0,08`), rayon 1,24, espacement 7,75 (`31 × 0,25`) ; hauteur du bloc 22,94 | 43-46, 92-97 |
| Ouverture (300 ms) | barre du haut : translateY +10,23 puis rotation 45° ; barre du milieu : opacité 1 → 0 ; barre du bas : translateY −10,23 puis rotation −45° (forme un X) | 32-36, 49-90 |
| Mode « téléphone lent » | sans animation | 26-29 |

### 1.6 Onglets de catégorie (code présent, jamais affiché)

Conteneur `flex 1`, ligne, padding 4, marge horizontale 6, rayon 22, bordure 1 `rgba(255,255,255,0.28)`, fond `navBackground`. Onglet : `flex 1`, padding 6 / 8, rayon 18, actif sur fond `accentBlue`. Texte `fontFor(isXSmall ? 12 : isSmall ? 13 : 14)`, actif `#FFFFFF` graisse 700, inactif `rgba(255,255,255,0.92)` graisse 600. Libellés : `Fihirana`, `F. Fifohazana`, `F.Fanampiny`, `Antema` (`TopBar.tsx:14-19, 63, 112-161, 311-334`).

### 1.7 Comportements

| Geste | Bible | Cantiques | Lignes |
|---|---|---|---|
| Tap `‹‹` | chapitre précédent ; au chapitre 1, dernier chapitre du livre précédent ; efface la sélection de versets ; remonte en haut | numéro existant le plus proche en dessous, même catégorie | `MainScreen.tsx:687-715` |
| Tap `››` | chapitre suivant ; au dernier, chapitre 1 du livre suivant | numéro existant le plus proche au-dessus | `MainScreen.tsx:717-745` |
| Tap titre | ouvre le sélecteur Bible (section 6) ; pendant qu'il est ouvert, la barre est remplacée par `SelectionTopBar`, donc ce titre n'est plus là | ouvre le sélecteur de cantiques (section 7) | `MainScreen.tsx:1368-1390, 1423-1456` |
| Tap loupe | ouvre l'écran de recherche globale (`GlobalSearch`) | idem | `MainScreen.tsx:1454` |
| Tap hamburger | ouvre / ferme le menu (section 5) | idem | `MainScreen.tsx:1450` |
| Appui | flèches : opacité 0,85 ; titre : 0,92 ; loupe : 0,6 ; Android : ripple `accentBlue + '40'` (25 % d'opacité), sans bordure | | `TopBar.tsx:97-105, 167-171, 214` |

---

## 2. Barre du bas Baiboly / Fihirana (`components/CustomBottomNav.tsx`)

Elle flotte au-dessus du lecteur (position absolue) ; le texte défile dessous. `MainScreen` ne passe jamais `compact`, donc c'est la version normale (`MainScreen.tsx:1581-1590`).

### 2.1 Dimensions et couleurs

| Élément | Valeur | Lignes |
|---|---|---|
| Conteneur | absolu, gauche / droite 0, `bottom = insets.bottom + 12`, padding horizontal 16, padding haut 8, transparent, centré | 57-66, 150-161 ; `SPACING.md = 12` dans `theme/responsive.ts:41-48` |
| Piste | largeur 100 %, max 380 ; ligne ; rayon 999 (pilule) ; bordure 1 ; padding 4 | 162-174 |
| Fond de la piste | `readerBackground` à 85 % : clair `rgba(246,235,217,0.85)`, sombre `rgba(11,11,12,0.85)` | 38-40 |
| Bordure de la piste | `divider` à 50 % en clair `rgba(226,209,187,0.5)`, à 38 % en sombre `rgba(58,58,60,0.38)` | 42-44 |
| Ombre de la piste | `elevation: 7` ; iOS : `#000`, opacité 0,22, rayon 12, décalage (0, 8) | 169-173 |
| Segments | 2, `flex 1`, hauteur `max(38, verticalScale(42))`, rayon 999, contenu centré | 29-31, 175-181 |
| Libellés | `Baiboly` (gauche), `Fihirana` (droite) ; police `fontFor(isSmall ? 14 : 16)` ; actif graisse 700, inactif 600 | 32-34, 107-142 ; `SegmentedToggle.tsx:184-189` |
| Pastille active | absolue, haut / bas / gauche 4, largeur = `(largeurPiste − 10) / 2`, rayon 999, fond `navBackground` | 13-14, 82-90, 182-188 ; `hooks/useSlidingPill.ts:34-36` |
| Segment inactif appuyé | fond `rgba(0,0,0,0.06)` en clair, `rgba(255,255,255,0.08)` en sombre | 46-48, 102-104 |

### 2.2 Animation

| Quoi | Valeur | Lignes |
|---|---|---|
| Glissement de la pastille | `translateX = index × largeurSegment`, 220 ms, easing *out cubic* | `hooks/useSlidingPill.ts:16, 24-27` |
| Premier affichage ou redimensionnement | saut sans animation | `useSlidingPill.ts:17-22` |
| Couleur du libellé | interpolée selon la position de la pastille : `distance = min(|translateX / largeurSegment − index|, 1)` ; distance 0 → `#FFFFFF`, distance 1 → `textPrimary` | `components/SegmentedToggle.tsx:15, 49-59` |
| Avant la mesure de la piste | le segment actif a directement le fond `navBackground` | 98-101, 125-128 |

### 2.3 Comportement

Tap sur un segment : change de mode (`MainScreen.tsx:1583-1589`). Le **glissement horizontal** sur la zone de lecture change aussi de mode (`MainScreen.tsx:299-360`) :

| Paramètre | Valeur |
|---|---|
| Glisser vers la droite (dx ≥ 60) | passe en **Fihirana** |
| Glisser vers la gauche (dx ≤ −60) | passe en **Baiboly** |
| Le geste est capté si | `|dx| > 18`, `|dx| > 1,35 × |dy|`, `|dy| ≤ 80`, et le doigt a bougé moins de 300 ms après le contact (sinon c'est un appui long) |
| Désactivé quand | menu, sélecteur Bible, sélecteur de cantiques, feuille d'actions, éditeur, signalement ou concordances ouverts, ou sélection de texte active |

---

## 3. Lecteur Bible (`components/BibleReaderView.tsx`)

### 3.1 Ce que le lecteur n'utilise pas

- **Pas de `ScrollViewWithThumb`** : c'est un `ScrollView` simple, avec la barre de défilement par défaut de la plateforme (lignes 1017-1037). `ScrollViewWithThumb` sert ailleurs (concordances `MainScreen.tsx:1708-1735`, écrans Widget, signalement). Sa description est en 3.9 pour mémoire.
- **Pas de `MagnifyingGlass`** : ce composant ne sert qu'au champ de recherche du dictionnaire (`screens/DictionaryScreen.tsx:235`). La loupe de la barre du haut est dessinée dans `TopBar.tsx` (section 1.5). Description en 3.10.

### 3.2 Conteneur

| Propriété | Valeur | Lignes |
|---|---|---|
| Fond | `readerBackground` : clair `#F6EBD9`, sombre `#0B0B0C` | 1036 ; `ThemeContext.tsx:54, 71` |
| Padding | horizontal 16, vertical 14 | 1123-1127 |
| Padding bas du contenu | `28 + round((insets.bottom + 89) × 0,5) + 7` (89 = 15 + 8 + 42 + 8 + 16) ; + hauteur du clavier si une bulle de note est ouverte ; + place pour la feuille d'actions | 80, 95-101, 962-970, 1025-1030 |
| Zone parente | `paddingBottom: 24` | `MainScreen.tsx:1848-1851` |
| Fond de l'écran | `readerBackground` | `MainScreen.tsx:1421` |

### 3.3 En-tête de chapitre

| Propriété | Valeur | Lignes |
|---|---|---|
| Police | 18, graisse 700, centré, couleur `textPrimary` ; **taille fixe**, ne suit pas A+/A− | 1131-1138, 1041 |
| Marge | padding bas 10 | 1131-1133 |
| Texte, livres 18 à 22 et 25 (Joba, Salamo, Ohabolana, Mpitoriteny, Tonon-Kiran'i Solomona, Fitomaniana) | une ligne : `{nom court} {ordinal}` → `Salamo faha-23`, `Joba voalohany` | `MainScreen.tsx:609-620` |
| Texte, autres livres | deux lignes : `{nom du livre en base}\nToko {ordinal}` → `Genesisy` / `Toko voalohany`, `I Korintiana` / `Toko faha-13` | `MainScreen.tsx:620` |
| Ordinal | chapitre 1 → `voalohany` ; sinon `faha-{n}` | `MainScreen.tsx:609` |
| Suffixe de plage | si une plage de versets est affichée : ` :5` ou ` :5–10` (tiret demi-cadratin) en `accentBlue`, à la suite du titre | 620-625, 1043-1048 |

Le « nom du livre en base » vient de la table `Books` (ex. id 46 = `I Korintiana`), alors que le titre de la barre du haut utilise le nom court (`1 Korintiana`).

### 3.4 Structure d'un verset

Les versets consécutifs forment un seul bloc de texte (« passage », 50 versets maximum, 25 en mode téléphone lent ; lignes 84-85, 662-669). Dans un passage, chaque verset est composé ainsi (`utils/chapterPassage.ts:81-100`) :

```
[titre de section + "\n"]   (si la colonne `title` du verset n'est pas vide)
numéro
" "                          (une espace)
texte du verset              (lignes séparées par "\n")
["\n" + note de bas de page]*
["\n✎ " + début d'une note perso]*
```

Entre deux versets : `"\n"` puis une ligne vide de police 4 et d'interligne 7 (lignes 519-527, 1171-1175). Chaque passage a une marge basse de 7 (1166-1170). L'écart vertical entre deux versets vaut donc **7 dp**.

Les titres de section existent dans tous les livres (base : Genèse 1:1 « Ny namoronan'Andriamanitra izao tontolo izao », Salamo 23:1 « Ny Mpiandry Tsara »).

### 3.5 Styles du texte

| Élément | Taille | Interligne | Graisse / style | Couleur | Lignes |
|---|---|---|---|---|---|
| Texte du verset | `round(18 × s)` | `round(taille × 1,3) + 3` | 400, `letterSpacing 0`, police `Roboto` (Android) | `readerText` (clair `#2B2116`, sombre `#B3B3B3`) | 69, 151-155, 672-680 ; `constants/Typography.ts:17, 59-66` |
| Alignement | Android : **justifié** ; iOS : à gauche | | `includeFontPadding: true` sur Android | | 1144-1150 |
| Numéro de verset | `round(14 × s)` | même interligne que le texte | 700 | `verseNumber` (`#007991` ou couleur principale) | 169-177 ; `Typography.ts:69-75` |
| Position du numéro | en ligne, avant le texte, remonté de `−3 × s` dp (translateY) | | | | 91, 175 |
| Numéro qui ouvre une note | entouré d'espaces fines, texte `#FFFFFF` sur fond `accentBlue` | | | | 178, 1216-1219 ; `chapterPassage.ts:14` |
| Titre de section | `round(taille × 1,03)` | même interligne | italique, graisse 200, `letterSpacing 1.2`, inclinaison `skewX(−8°)` | `textSecondary` à 62 % : clair `rgba(107,90,68,0.62)`, sombre `rgba(142,142,147,0.62)` | 156-168, 1151-1156 |
| Lignes marquées en italique dans les données | même taille | même | italique | `textWatermark` (clair `#7C6B56`, sombre `#7A7A80`) | 180 |
| Note de bas de page (ligne à part) | même taille | même | italique | `textWatermark` | 181, 337-341, 1157-1159 |
| Appel de note dans le texte | `max(10, round(taille × 0,92))` | | italique, opacité 0,72 | | 192-196 |
| Référence biblique cliquable dans le texte | | | italique | `accentBlue` | 197-199 |
| Aperçu de note perso (`✎ …`) | `round(15,84 × s)` | même | italique | `accentBlue` à 70 % | 182-189, 1222-1224 ; `chapterPassage.ts:56, 98-100` |

Valeurs calculées selon s :

| s | 0,8 | 0,9 | 1,0 | 1,1 | 1,2 | 1,3 | 1,4 | 1,5 | 1,6 |
|---|---|---|---|---|---|---|---|---|---|
| Texte | 14 | 16 | 18 | 20 | 22 | 23 | 25 | 27 | 29 |
| Interligne | 21 | 24 | 26 | 29 | 32 | 33 | 36 | 38 | 41 |
| Numéro | 11 | 13 | 14 | 15 | 17 | 18 | 20 | 21 | 22 |
| Remontée du numéro | −2,4 | −2,7 | −3 | −3,3 | −3,6 | −3,9 | −4,2 | −4,5 | −4,8 |
| Titre de section | 14 | 16 | 19 | 21 | 23 | 24 | 26 | 28 | 30 |

La police système s'ajoute par-dessus, plafonnée à 1,3× (`maxFontSizeMultiplier={1.3}`, ligne 516).

### 3.6 Marques sur les versets

| Marque | Rendu | Lignes |
|---|---|---|
| Verset sélectionné (feuille d'actions ouverte, ou verset choisi dans le sélecteur) | fond `rgba(10,132,255,0.16)` derrière les mots du verset | 93, 371, 1176-1178 |
| Verset favori | cadre : bordure 1,5, rayon 10, couleur `accentBlue` à 55 % ; du haut de la première ligne − 2 au bas de la dernière + 2 ; gauche 10, droite −4 (déborde dans la marge). Pastille ronde de 18 sur le coin bas droit (centre sur le coin), fond `readerBackground`, cœur de 11×11 teinté `accentBlue` | 76-79, 202-205, 460-472, 487-497, 1184-1206 |
| Note perso sur plusieurs versets | barre verticale dans la marge gauche : largeur 3, à 6 du bord, rayon 1,5, `accentBlue`, opacité 0,55, raccourcie de 4 en haut et en bas ; zone tactile de 16 de large | 73, 438-458, 498-510, 1179-1183, 1207-1215 |
| Surlignage | fond de la couleur choisie, adoucie : clair = mélange à 23 % vers le blanc ; sombre = désaturée de 25 % puis assombrie de 45 % | 210-229 ; `utils/colorUtils.ts:75-92` |
| Gras / italique / souligné | `fontWeight bold` / italique / soulignement | 1160-1162 |

### 3.7 Bandeau de plage

Affiché quand une plage de versets est montrée : fond `rgba(10,132,255,0.10)`, rayon 12, padding 14 / 8, marge basse 10 ; bouton (padding 6 / 8) au texte `Asehoy ny toko manontolo`, 13, graisse 600, `accentBlue`. Le tap réaffiche tout le chapitre (lignes 1052-1068, 1225-1239).

### 3.8 Ce qui se passe quand on touche un verset

| Geste | Résultat | Lignes |
|---|---|---|
| Tap simple | rien (premier tap d'un double-tap possible) | 903-913 |
| **Double-tap** | le verset prend le fond bleu de sélection et la **feuille d'actions** s'ouvre (3.8.1) | `MainScreen.tsx:916-920, 1528` |
| ↳ sans sélection native | 2 taps sur le même verset en moins de **280 ms** ; ignoré pendant un défilement ; un tap sur une référence annule le premier tap | 81, 903-913, 920-925 |
| ↳ avec sélection native | double-tap signalé par le module natif ; ignoré pendant un défilement et dans les 600 ms qui suivent un tap sur une référence ou une note | 715-722 |
| **Appui long**, téléphone avec sélection native (Android, iOS 16+) | sélection de mots du système + **bulle de surlignage** (3.8.2) | `services/selectionMenu.ts:24-27` |
| **Appui long**, sans sélection native | ouvre l'éditeur de surlignage plein écran (`ChapterEditorModal`, éditeur WebView), positionné sur ce verset | 915-918 ; `MainScreen.tsx:1529-1532` |
| Tap sur une référence en italique | ouvre ce passage (mode Bible, plage de versets) | `MainScreen.tsx:637-646` |
| Tap sur un numéro de note, une barre de marge ou un aperçu `✎` | ouvre la note | 271-296, 343-359, 498-510 |
| Début de défilement | efface la sélection de mots | 972-976 |
| Saut vers un verset (recherche, sélecteur, lien) | le verset arrive à 20 % du haut | 87, 766 |

**[hors code]** Android 1.6 à 6.0 n'a pas le module de sélection native de l'appli : le comportement équivalent est la branche « sans sélection native » (double-tap = feuille d'actions, appui long = éditeur).

#### 3.8.1 Feuille d'actions du verset (`components/VerseActionPopover.tsx`, `components/ActionSheet.tsx`)

| Propriété | Valeur | Lignes (`ActionSheet.tsx`) |
|---|---|---|
| Fenêtre | modale transparente, apparition en fondu | 122-127 |
| Fond derrière | `rgba(0,0,0,0.12)` ; tap = fermer | 128, 198-203 |
| Feuille | en bas, à 12 des bords gauche, droit et bas (+ `insets.bottom`) ; rayon 24 ; padding haut 10, bas 8, horizontal 20 ; fond `backgroundSecondary` ; hauteur max 60 % de l'écran | 36-39, 58, 105-110, 204-217 |
| Ombre | `elevation 16` ; iOS : `#000`, décalage (0, 4), opacité 0,2, rayon 12 | 209-216 |
| Poignée | 36 × 4, rayon 2, couleur `divider`, centrée, marge basse 16 | 138, 218-224 |
| Référence | ligne : trait 24 × 1,5 + texte 14 graisse 700, écart 10, couleur « accent lisible » ; marge horizontale 4, padding bas 14, filet bas `divider` | 139-142, 225-241 |
| Texte de la référence | `{nom du livre en base} {chapitre}:{verset}`, ex. `Salamo 23:1` | `VerseActionPopover.tsx:86` |
| « Accent lisible » | `accentBlue` assombri (fond clair) ou éclairci (fond sombre) par pas de 5 % jusqu'à un contraste de 4,5:1 ; par défaut : clair `#006D82`, sombre `#3394A7` | 101 ; `utils/colorUtils.ts:151-160` |
| Lignes | marge haute 4, marge horizontale 4 ; chaque ligne : hauteur min 52, icône (colonne de 24) + libellé 16 `textPrimary`, écart 16 ; filet entre les lignes ; appui : opacité 0,6 | 144-175, 244-267, 281-283 |
| Pied | filet `divider` (marge haute 4, basse 2) puis `Misy diso?`, 15, `textSecondary`, centré, hauteur min 44 | 177-188, 268-280 |
| Fermer en glissant | glisser vers le bas : au-delà de 80 dp ou de 0,8 dp/ms, la feuille sort en 150 ms puis se ferme ; sinon elle revient (ressort) | 40-43, 73-92 |

Lignes de la feuille du verset, dans l'ordre (`VerseActionPopover.tsx:43-94` ; textes `i18n/strings.ts`) :

| # | Icône | Libellé |
|---|---|---|
| 1 | `notes` | `Hanoratra naoty` (ou `Jereo ny naoty` si le verset ouvre déjà une note) |
| 2 | `arrows` | `Jereo ny concordance` |
| 3 | `heart` | `Ampidiro ao amin'ny ankafizina` |
| 4 | partage (`ShareIcon`, 22 dp) | `Zarao` |
| pied | — | `Misy diso?` |

#### 3.8.2 Bulle de surlignage (`components/HighlightBubble.tsx`)

| Propriété | Valeur | Lignes |
|---|---|---|
| Taille fixe | 240 × 134 (`10·2 + 6·30 + 5·8` ; `10·2 + 34 + 8 + 30 + 8 + 34`) | 28-38 |
| Boîte | absolue, padding 10, bordure 1 `divider`, rayon 14, fond `backgroundSecondary`, `elevation 6` (iOS : opacité 0,2, rayon 8, décalage 0/3) | 78-81, 259-271 |
| Flèche | carré de 12 tourné de 45°, mêmes fond et bordure, sous la bulle (pointe vers le bas) ou au-dessus (vers le haut) | 147-155, 307-314 |
| Ligne 1 | actions du système (Copier, etc.), hauteur 34, filet bas ; boutons 30 de haut, padding horizontal 10, rayon 8, texte 14 graisse 600 ; flèches `‹` `›` (24, graisse 600) quand ça déborde | 163-219, 272-280 |
| Ligne 2 | 6 pastilles rondes de 30, écart 8 : `#FFEB3B`, `#4CAF50`, `#2196F3`, `#E91E63`, `#FF9800`, `#9C27B0` (affichées adoucies comme en 3.6) ; choisie : bordure 2,5 `textPrimary` | 18, 88-107, 284-285 |
| Ligne 3 | boutons `B`, `I`, `U` de 34 × 34, rayon 9, texte 17 graisse 700 (B en 900, I italique, U souligné) ; actif : fond `accentBlue`, texte blanc ; inactif : fond `backgroundTertiary` ; puis à droite `Fafao` (hauteur 34, rayon 17, padding 14, 14 graisse 700) | 22-26, 108-146, 286-305 |
| Effet | une couleur ou un style s'applique tout de suite et la sélection se termine | 235-255 |

### 3.9 `ScrollViewWithThumb` (pour mémoire, hors lecteur)

Rail à droite : absolu, haut / bas / droite 4, largeur 6, rayon 3 ; fond `#FFFFFF` en clair, `rgba(255,255,255,0.16)` en sombre. Pouce : largeur 6, rayon 3, fond `accentBlue`, hauteur `min(rail, max(28, rail × vue / contenu))` avec `rail = vue − 8` ; il descend de `rail − hauteur` proportionnellement au défilement. Pas de pouce si le contenu tient (`components/ScrollViewWithThumb.tsx:5-17, 74-109`).

### 3.10 `MagnifyingGlass` (pour mémoire, dictionnaire)

Boîte `size` (18 par défaut) ; lentille : cercle de 0,8·size, bordure 2, en haut à gauche ; manche : 0,3·size × 0,15·size, rayon 2, tourné de 45°, ancré en bas à droite à −0,05·size (`components/MagnifyingGlass.tsx:6-33`).

---

## 4. Lecteur cantiques (`components/HymnReaderView.tsx`)

### 4.1 Conteneur

| Propriété | Valeur | Lignes |
|---|---|---|
| Liste | `FlatList` d'une strophe par ligne ; fond `readerBackground` ; padding horizontal 16, vertical 14 | 913-1008, 1024-1028 |
| Padding bas | `28 + round((insets.bottom + 89) × 0,5) + 7` (+ clavier si une bulle de note est ouverte, + place pour la feuille) | 62-70, 578-586, 917-923 |

### 4.2 En-tête (dans l'ordre)

Conteneur : padding horizontal 2, haut 2, bas 14 (1029-1033). Affiché s'il y a un titre, une note, des auteurs ou une note perso sur tout le cantique.

| # | Élément | Taille | Style | Couleur | Lignes |
|---|---|---|---|---|---|
| 1 | Titre du cantique | `24 × s` (non arrondi) | graisse 800 ; **interligne fixe 24** (ne grandit pas avec s) | `readerText` | 938-951, 1034-1038 |
| 2 | Note du recueil (ex. « Maintimolaly ») | `13 × s` | italique, marge haute 6 | `textSecondary` | 952-963, 1041-1047 |
| 3 | Auteurs, joints par `, ` | `13 × s` | italique, marge haute 6 | `textSecondary` | 570, 964-975 |
| 4 | Note perso sur tout le cantique (si présente) | `15 × s` | italique, une ligne avec « … », icône note de 14 ; opacité 0,7 ; marge haute 10 | `accentBlue` | 980-1000, 1122-1138 |

### 4.3 Carte de strophe

| Propriété | Valeur | Lignes |
|---|---|---|
| Bloc (carte + refrain) | marge basse **20** | 61, 1056-1058 |
| Carte | ligne (colonne numéro + colonne texte), rayon **12**, padding **10** vertical et horizontal | 1059-1064 |
| Fond de carte | clair `rgba(0,0,0,0.01)`, sombre `rgba(255,255,255,0.015)` | 1065-1066 |
| Carte sélectionnée | `rgba(10,132,255,0.16)` | 52, 1070 |
| Colonne numéro | largeur **24** ; numéro `18 × s`, graisse 700, couleur `verseNumber` | 380-391, 1071-1079 |
| Numéro avec note | pastille : fond `accentBlue`, largeur min 26, rayon 13, padding horizontal 4, texte blanc centré | 361-378, 1098-1109 |
| Colonne texte | `flex 1`, padding gauche **8** | 1142-1145 |
| Intitulé au-dessus d'une strophe (colonne `heading`) | `13 × s`, italique, `textSecondary`, marge basse 4 | 394-402, 1041-1050 |
| Vers | `18 × s`, interligne `round(18 × s × 1,7)` (31 à s = 1), `readerText`, **aligné à gauche**, un `Text` par vers | 255-259, 1146-1150 |
| Barre de note | à gauche dans le padding : zone de 10, barre de 3 à 3 du bord, de haut 10 à bas 10, rayon 1,5, `accentBlue`, opacité 0,55 | 307-317, 1081-1096 |

Le texte du cantique commence donc à 10 + 24 + 8 = **42 dp** du bord gauche de la carte.

### 4.4 Refrain

| Propriété | Valeur | Lignes |
|---|---|---|
| Combien de fois | **après chaque strophe**, y compris la dernière : chaque élément de la liste dessine sa strophe puis le refrain s'il existe | 424-497, 819-851 |
| Libellé | `Refrain` (constante du code, en français) | `utils/chapterMarks.ts:352-354` |
| Où | sur sa propre ligne, **en haut** de la carte du refrain (pas dans la colonne des numéros), marge basse 6 | 440-474, 1115-1119 |
| Style du libellé | `13 × s`, graisse 800, couleur `verseNumber` ; avec une note : pastille `accentBlue`, rayon 10, padding 8 / 1, texte blanc | 441-472, 1110-1114, 1157-1160 |
| Carte du refrain | marge haute 10 (sous la strophe), rayon 12, padding 10 ; fond clair `rgba(0,0,0,0.015)`, sombre `rgba(255,255,255,0.02)` | 1067-1068, 1151-1156 |
| Texte | padding gauche 8 (commence à 18 du bord de la carte) ; mêmes taille et interligne que les strophes, **italique** | 475-492, 1161-1163, 1167-1171 |
| Aperçu de note du refrain | une seule fois, sous le refrain de la première strophe | 493-494, 835 |

### 4.5 Comportements

| Geste | Résultat | Lignes |
|---|---|---|
| Double-tap sur une carte (2 taps en moins de **300 ms**) | carte en bleu de sélection + feuille d'actions du cantique | 42, 285-299 ; `MainScreen.tsx:792-796` |
| Appui long (**400 ms**), sans sélection native | éditeur de surlignage sur cette strophe | 344-356 ; `MainScreen.tsx:800-803` |
| Appui long, avec sélection native | sélection de mots + bulle (3.8.2) | 148-179, 654-671 |
| Glissement horizontal | change de mode (section 2.3) | |

Feuille d'actions du cantique (même gabarit qu'en 3.8.1, `components/HymnActionPopover.tsx:44-101`) : référence `{CATÉGORIE} Fihirana {n} · {strophe}` (ex. `FFPM Fihirana 12 · 2`, ou `· Refrain`) ; lignes : `Hanoratra naoty` / `Jereo ny naoty` (seulement depuis une strophe), `Naoty momba ny hira` / `Jereo ny naoty momba ny hira`, `Ampidiro ao amin'ny ankafizina`, `Zarao` ; pied `Misy diso?`.

### 4.6 Valeurs selon s

| s | 0,8 | 0,9 | 1,0 | 1,1 | 1,2 | 1,3 | 1,4 | 1,5 | 1,6 |
|---|---|---|---|---|---|---|---|---|---|
| Vers et numéro | 14,4 | 16,2 | 18 | 19,8 | 21,6 | 23,4 | 25,2 | 27 | 28,8 |
| Interligne | 24 | 28 | 31 | 34 | 37 | 40 | 43 | 46 | 49 |
| Libellés (note, auteurs, Refrain) | 10,4 | 11,7 | 13 | 14,3 | 15,6 | 16,9 | 18,2 | 19,5 | 20,8 |
| Titre | 19,2 | 21,6 | 24 | 26,4 | 28,8 | 31,2 | 33,6 | 36 | 38,4 |

---

## 5. Menu (`components/HamburgerMenuPopover.tsx`)

### 5.1 Fenêtre et position

| Élément | Valeur | Lignes |
|---|---|---|
| Fenêtre | modale transparente, sans animation de fenêtre, passe sous la barre d'état | 243-248 |
| Voile | tout l'écran, `rgba(0,0,0,0.18)` ; tap = fermer | 254-257, 489-492 |
| Zone de fermeture sur le hamburger | rectangle transparent de 56 de large, collé en haut à droite (droite 12), hauteur `insets.top + 6 + toolbarHeight` ; tap = fermer | 250-253, 483-488 ; `MainScreen.tsx:1750` |
| Haut du bloc menu | `insets.top + 6 + toolbarHeight − 12` : la pointe du caret commence 12 dp au-dessus du bas de la barre du haut, la carte commence au bas de la barre | `MainScreen.tsx:1751-1756` |
| Droite du bloc | 12 ; aligné à droite | `MainScreen.tsx:1757`, 493-498 |
| Caret | triangle pointe en haut, 20 de large × 12 de haut, couleur `backgroundSecondary`, marge droite 12 (son bord droit est à 24 du bord de l'écran) | 32-33, 327-332, 539-548 ; `MainScreen.tsx:1758` |
| Carte | largeur `scale(260)`, fond `backgroundSecondary`, bordure **2** `divider`, rayon **10**, `overflow hidden`, **pas d'ombre** | 30, 226, 333-341, 549-555 |
| Hauteur max | `H − hautDuBloc − 12 − 24` ; au-delà, le contenu défile (indicateur vertical visible, sans rebond) | 34-35, 239-240, 342-345 |
| Apparition | opacité 0 → 1 en 140 ms et échelle 0,96 → 1 en ressort (vitesse 20, rebond 6) ; mêmes valeurs pour le bloc A+/A− | 107-108, 140-162, 259-268, 317-326 |
| Disparition | opacité → 0 et échelle → 0,96 en 120 ms ; **[hors code]** la modale disparaît au même instant, donc cette animation ne se voit pas | 165-183 |
| Mode « téléphone lent » | sans animation | 142-146, 165-169 |

### 5.2 Réglage de taille du texte (pastille dans la barre du haut)

Position : haut `insets.top + 6`, droite **56** (`MainScreen.tsx:1759-1760`) : la pastille se pose dans la barre du haut, à gauche du hamburger, alignée en haut de la zone de la barre.

| Élément (de gauche à droite) | Valeur | Lignes |
|---|---|---|
| Pastille | ligne, hauteur 50, rayon 999, fond `navBackground`, bordure 1 `rgba(255,255,255,0.18)` | 269-276, 502-510 |
| Bouton `A+` | largeur 56, texte blanc 18 graisse 700 ; appuyé : fond `rgba(0,0,0,0.14)` | 277-285, 511-527 |
| Séparateur | 1 × hauteur, `rgba(255,255,255,0.18)` | 286, 519-522 |
| Valeur | largeur 64, fond `readerBackground`, texte `{round(s × 100)}%` (ex. `110%`) en 14 graisse 800, chiffres à chasse fixe, couleur `textPrimary`, sans mise à l'échelle système | 138, 287-303, 528-538 |
| Séparateur | idem | 304 |
| Bouton `A-` | comme `A+` | 305-313 |

Largeur totale : 56 + 1 + 64 + 1 + 56 = 178 (+ 2 de bordure). Le tap ne ferme pas le menu.

### 5.3 Contenu de la carte, dans l'ordre

**Couleur des icônes et des libellés** (`menuAccent`, lignes 93-99) : en clair = `navBackground` ; en sombre = `navBackground` éclairci vers le blanc de 55 % si sa luminance < 0,05, de 45 % si < 0,12, sinon de 30 %. Par défaut en sombre : `#004E64` (luminance 0,064) → **`#739EAA`**.

1. **Tuiles 2 × 2** (lignes 191-202, 348-368, 616-634). Conteneur : ligne avec retour, `space-between`, écart vertical 8, padding 10. Tuile : largeur 48,5 %, hauteur min `scale(60)`, padding 8 / 4, rayon 12, icône 24 au-dessus du libellé (écart 4). Libellé `fontFor(12)` graisse 600, une ligne. Fond : clair `backgroundPrimary` `#FBF3E6`, sombre `backgroundTertiary` `#2C2C2E`, appuyé `divider` (230-235).

   | Position | Icône | Libellé |
   |---|---|---|
   | haut gauche | `heart` | `Ankafizina` |
   | haut droite | `history` | `Tsiahy` |
   | bas gauche | `notes` | `Naoty` |
   | bas droite | `palette` | `Loko` |

2. **Groupes de lignes** (203-220, 370-395, 635-651). Avant chaque groupe, un filet `divider` (épaisseur 1 px physique, marge horizontale 16, verticale 4). Ligne : hauteur min 44, icône 24 + libellé (écart 14), padding horizontal 16, libellé `fontFor(16)` graisse 500, une ligne ; appuyé : fond `divider`.

   | Groupe | Icône | Libellé |
   |---|---|---|
   | 1 | `hands` | `Fotoam-pivavahana` |
   | 1 | `book` | `Fanekem-pinoana` |
   | 1 | `dictionary` | `Diksionera` |
   | 2 | `bubble` | `Widget` |
   | 2 | `bell` | `Ora famakiana tiana` |
   | 3 | `signpost` | `Toro-lalana` |

3. **Filet** pleine largeur, 1 px physique, `divider` (397, 556-558).

4. **Jesosy / Jesoa** (399-447, 581-615). Section : padding 10 / 18. Titre `Anaran'ny Tompo`, 12, graisse 800, `textSecondary`, marge basse 8. Interrupteur aligné à gauche : piste (bordure 1 `#FFFFFF20` en sombre ou `#00000020` en clair, rayon 999, padding 3, fond `backgroundTertiary`) contenant deux segments de 74 de large (padding vertical 6) : `Jesosy` à gauche, `Jesoa` à droite, 14 graisse 700. Curseur : 74 de large, rayon 999, fond `menuCheckAccent` (même formule que `menuAccent` mais sur `accentBlue` ; par défaut en sombre `#4CA1B2`, en clair `#007991`) ; glisse de 0 à 74 en 180 ms. Texte actif blanc, inactif `menuAccent`. Un tap n'importe où sur l'interrupteur bascule. Appuyé : opacité 0,9.

5. **Filet** pleine largeur.

6. **Ligne thème + Mombamomba** (451-466, 559-580) : padding 10 / 18, ligne, `space-between`. À gauche l'interrupteur clair / sombre (5.4). À droite un bouton rond `?` : 36 × 36, rayon 18, bordure 2 `menuAccent`, texte `?` 20 graisse 700 `menuAccent` ; appuyé : opacité 0,6. « Mombamomba » n'est **pas affiché** : c'est le libellé d'accessibilité du bouton `?` (`i18n/strings.ts:154`). Le tap ferme le menu et ouvre l'écran À propos (`MainScreen.tsx:1743-1746`).

Chaque tap sur une tuile ou une ligne ferme le menu et ouvre l'écran correspondant (`MainScreen.tsx:747-790`).

### 5.4 Interrupteur clair / sombre (`components/ToggleThemeButton.tsx`)

| Élément | Clair | Sombre | Lignes |
|---|---|---|---|
| Piste | 112 × 42, rayon 21, bordure 1, padding 2 | idem | 11-14, 199-207 |
| Fond de piste | `#FFFFFF` | `#111111` | 121-123 |
| Bordure | `#00000020` | `#00000040` | 125-127 |
| Icônes fixes dans la piste | soleil 24 à gauche, lune 24 à droite, padding horizontal 10, couleur `#2B2116` ; lune à opacité 0,35 | mêmes, couleur `#EDEDED` ; soleil à opacité 0,35 | 133-135, 156-169, 208-214 |
| Curseur | rond de 38, fond `#F3E7D6`, à gauche, contient un soleil de 20 | fond `#2A2A2A`, à droite (déplacement 112 − 38 − 4 = **70**), contient une lune de 20 | 113-119, 129-131, 171-186, 215-221 |
| Animation | 180 ms (sans animation en mode « téléphone lent ») | | 95-107 |

Dessin des icônes (lignes 21-89), pour une taille T :

| Icône | Construction | T = 24 | T = 20 |
|---|---|---|---|
| Soleil | 4 barres de T × r (r = `max(2, round(T × 0,1))`, rayon r/2) tournées de 0°, 45°, 90°, 135° (8 rayons) ; disque de masque `round(T × 0,66)` couleur du fond ; disque central `round(T × 0,46)` couleur de l'icône ; tout centré | r 2, masque 16, cœur 11 | r 2, masque 13, cœur 9 |
| Lune | disque T couleur de l'icône ; disque de découpe `round(T × 0,78)` couleur du fond, placé à x `round(T × 0,36)`, y `round(T × 0,04)` | découpe 19 à (9, 1) | découpe 16 à (7, 1) |

### 5.5 Icônes (`components/MenuIcons.tsx`)

Toutes dans une boîte de **24 × 24**, trait **2**, une seule couleur (sauf la palette). Coordonnées en dp depuis le coin haut gauche (lignes 27-32, 218-357).

| Nom | Description pour la redessiner | Lignes |
|---|---|---|
| `heart` | image PNG d'un cœur plein (`shared/heart.png`, marge 1/16), teintée | 36-40 |
| `history` | horloge : cercle de 20 (à 2, 2), trait 2 ; aiguille des heures 2 × 7 de (11, 6) vers le haut, depuis le centre ; aiguille des minutes 7 × 2 de (11, 11) vers la droite ; extrémités rayon 1 | 42-49, 224-235 |
| `notes` | page : rectangle 15 × 20 à (2, 1), trait 2, rayon 3, avec 3 lignes horizontales de 2 d'épaisseur (padding 2, haut 3, écart 2,5), la dernière de 4 de long ; crayon : barre pleine 4 × 13 à (14, 8) tournée de 40°, pointe triangle 4 × 4 à (9,5 ; 19,5) tournée de 40° | 51-62, 237-272 |
| `hands` | image PNG de mains jointes (`shared/handsPraying.png`), teintée | 64-69 |
| `book` | livre ouvert : deux rectangles 11 × 16 à top 4, trait 2 ; le gauche à left 1 avec coins gauches rayon 3, le droit à right 1 avec coins droits rayon 3 ; ils se touchent au centre | 71-77, 275-277 |
| `bubble` | bulle : rectangle arrondi 22 × 15 à (1, 3), rayon 5, trait 2 ; queue : carré plein 6 × 6 à (5, 15) tourné de 45° | 79-85, 279-280 |
| `bell` | dôme : 14 × 15 à (5, 2), trait 2 sans bord bas, coins hauts rayon 7 ; bord : barre 20 × 2 à (2, 17), rayon 1 ; battant : rond plein de 4 à (10, 19) | 87-94, 282-294 |
| `palette` | disque de 22 (à 1, 1) entouré d'un trait 2 couleur menu, coupé en 4 quarts : haut gauche `#C8102E`, haut droit `#D4AF37`, bas gauche `#007991`, bas droit `#006747` | 96-107, 296-308 |
| `signpost` | poteau : barre 2 × 21 à (11, 2) ; panneau 10 × 7 à (13, 3), trait 2, rayon 2 ; panneau 10 × 7 à (1, 11), trait 2, rayon 2 | 109-116, 310-313 |
| `arrows` (feuille du verset) | traits de 2 à bouts ronds : flèche droite de (4, 8) à (19, 8), pointes (15, 4)→(19, 8) et (19, 8)→(15, 12) ; flèche gauche de (20, 16) à (5, 16), pointes (9, 12)→(5, 16) et (5, 16)→(9, 20) | 118-129, 315-320 ; `ShareIcon.tsx:25-43` |
| `note` (feuille du cantique) | croche : tête ovale pleine 10 × 7 à (4, 15), rayon 5, tournée de −20° ; hampe 2 × 16 à (12, 3) ; drapeau 8 × 3 à (12, 5), rayon 1, tourné de 35° | 131-138, 322-324 |
| `bible` | livre fermé : couverture 17 × 20 à (4, 2), trait 2, rayon 2 ; dos plein 4 × 20 à (4, 2) ; croix : vertical 2 × 10 à (13, 6), horizontal 7 × 2 à (10,5 ; 8,5) | 140-148, 326-329 |
| `dictionary` | comme `bible` sans la croix, avec le texte `Aa` (9 dp, graisse 800, interligne 11, espacement −0,3, centré) dans une boîte de 11 de large à (8, 6) | 150-160, 330-342 |
| `photo` | cadre 22 × 18 à (1, 3), trait 2, rayon 3 ; soleil rond plein de 4 à (15, 7) ; grande colline triangle base 12 hauteur 8 à (4, 11) ; petite colline base 8 hauteur 5 à (11, 14) | 162-182, 344-349 |
| `trash` | anse 6 × 4 à (9, 2), trait 2 sans bas ; couvercle 18 × 2 à (3, 5) ; corps 14 × 14 à (5, 8), trait 2 sans haut, coins bas rayon 2 ; deux nervures 2 × 8 à x 9 et 13, y 10 | 184-193, 351-356 |

---

## 6. Sélection Bible (`components/BibleSelectionModal.tsx`)

Ce n'est pas une fenêtre modale : quand elle est ouverte, elle **remplace le lecteur** et la barre du haut devient `SelectionTopBar` (`MainScreen.tsx:1423-1445, 1465-1521`). La barre du bas reste visible par-dessus.

### 6.1 Barre d'onglets (`components/SelectionTopBar.tsx`)

| Propriété | Valeur | Lignes |
|---|---|---|
| Hauteur | `56 + insets.top + 6` sur Android (fixe, sans `scale`) ; 44 sur iOS | 6-7, 43-51 |
| Fond | `navBackground` ; `elevation 4`, ombre comme la barre du haut | 47, 89-97 |
| Onglets | `Boky`, `Toko`, `Andininy` ; largeurs égales ; séparateur vertical 1 px physique `rgba(255,255,255,0.28)` à droite de chacun sauf le dernier | `MainScreen.tsx:1425-1429` ; 53-66, 102-106 |
| Onglet actif | fond `lightenColor(accentBlue, 25)` (par défaut `#40B9D1`) | 64 |
| Texte | 16, `letterSpacing 0.2` ; actif `#FFFFFF` graisse 700, inactif `rgba(255,255,255,0.92)` graisse 600 | 69-79, 107-110 |
| Ripple | `lightenColor(accentBlue, 40) + '60'` (par défaut `#66DFF7` à 38 %) | 60 |
| Règle d'accès | `Toko` seulement si un livre est choisi ; `Andininy` seulement si livre et chapitre sont choisis | `MainScreen.tsx:1431-1443` |

`lightenColor(hex, p)` ajoute `round(2,55 × p)` à chaque canal R, G, B, plafonné à 255 (`SelectionTopBar.tsx:9-21`). C'est un éclaircissement additif, différent de `lightenHex` (mélange vers le blanc) utilisé dans le menu.

### 6.2 Écran

| Élément | Valeur | Lignes |
|---|---|---|
| Fond | `backgroundSecondary` (clair `#F2E6D5`, sombre `#1C1C1E`) | 337 |
| En-tête | ligne, padding 16, bordure basse 1 `divider` | 339, 593-600 |
| Retour | `←`, zone 56 × 56 avec marge haute −15 ; texte 52, interligne 52, graisse 900, `accentBlue` ; désactivé à l'étape livre (opacité 0,25) | 340-355, 601-622 |
| Titre | 17, interligne 22, graisse 700, centré, `textPrimary`, une ligne | 360-364, 629-636 |
| Sous-titre | 13, interligne 16, graisse 600, centré, marge haute 2, `textSecondary`, une ligne avec « … » | 365-375, 637-644 |
| Fermer | `×` dans un rond de 40 (fond `rgba(0,0,0,0.06)`), texte 26 graisse 600 `textPrimary` | 379-381, 645-663 |

Textes de l'en-tête (lignes 289-314) :

| Étape | Titre | Sous-titre |
|---|---|---|
| Livre | `Fisafidianana boky` | — |
| Chapitre | `Fisafidianana toko` | nom court, ex. `Salamo` |
| Verset | `Fisafidianana andininy` | `Salamo 23` |
| Verset, après le 1er tap | `Fisafidianana andininy farany` | `Salamo 23 (manomboka 4)` |

### 6.3 Étape livre

| Élément | Valeur | Lignes |
|---|---|---|
| Champ de recherche | conteneur padding 16, bordure basse 1 `divider` ; champ fond `backgroundTertiary`, rayon 12, padding 12, texte 16 `textPrimary` ; indication `Anaran'ny boky karohana...` en `textSecondary` | 385-401, 664-675 |
| Filtre | garde les livres dont le nom complet ou le nom court contient le texte (sans tenir compte des majuscules) | 110-118 |
| Recherche dans le texte | 300 ms après la frappe : liste de résultats (hauteur max 240, bordure basse) ; ligne padding 16 / 10, filet ; référence `Salamo 23:1` en 14 graisse 700 `accentBlue` ; extrait 13 / 18 `textSecondary`, 2 lignes. Le tap ouvre l'étape verset avec ce verset déjà armé | 70-93, 183-194, 403-442, 676-700 |
| Disposition | **deux colonnes** côte à côte, padding 12, écart 12 ; chacune défile seule | 316-319, 454-493, 704-716 |
| Titres des colonnes | `Testamenta Taloha` (gauche), `Testamenta Vaovao` (droite) ; 15, graisse 800, **majuscules**, `letterSpacing 0.5`, centré, padding haut 4 et bas 10, `textSecondary` | 459-492, 717-726 |
| Bouton livre | pleine largeur de colonne, padding 12 / 10, rayon 12, hauteur min 44, marge basse 8, fond `backgroundTertiary` ; nom court, 15 graisse 600 `textPrimary`, centré, une ligne | 320-334, 727-739 |
| Vide | `Mitady...` (chargement) ou `Tsy misy valiny.`, centré, padding vertical 18, `textSecondary` | 446-452, 740-744 |

### 6.4 Étape chapitre

Grille de **6 colonnes**, padding 12 / 16, écart vertical 10. Case : `flex 1`, marge 6, padding vertical 14, rayon 14, hauteur min 50, fond `backgroundTertiary`, numéro 16 graisse 700 `textPrimary` (lignes 496-515, 745-763). Avec `flex 1`, les cases de la dernière ligne incomplète s'élargissent pour la remplir.

### 6.5 Étape verset

| Élément | Valeur | Lignes |
|---|---|---|
| Consigne | 14, interligne 20, centrée, `textSecondary` : `Tsindrio ny andininy voalohany.` puis, après le 1er tap, `Tsindrio ny andininy farany (na ny voalohany indray raha andininy tokana).` | 530-539, 796-803 |
| Bouton chapitre entier | seulement avant le 1er tap : fond `accentBlue`, padding vertical 14, rayon 14 ; texte `Toko manontolo (1–N)` 16 graisse 700 blanc | 540-551, 786-795 |
| En-tête de grille | padding horizontal 6, bas 12, écart 8 | 781-785 |
| Grille | **7 colonnes** ; case : `flex 1`, marge 6, padding vertical 12, rayon 14, hauteur min 45, fond `backgroundTertiary`, numéro 14 graisse 700 `textPrimary` | 526, 560-580, 764-777 |
| Verset de départ armé | fond `accentBlue`, numéro blanc | 561-575, 778-780 |
| Vide | `Mitady...` ou `Tsy misy andininy.` | 555-559 |

### 6.6 Navigation

| Action | Résultat | Lignes |
|---|---|---|
| Ouverture | toujours à l'étape livre ; le livre et le chapitre en cours sont mémorisés pour que `Toko` et `Andininy` y sautent | 55-62 |
| Tap livre | étape chapitre | 166-171 |
| Tap chapitre | étape verset | 173-177 |
| 1er tap verset | arme le verset de départ | 208-214 |
| 2e tap, même verset | ouvre ce verset seul (le lecteur y défile et le surligne en bleu) | 216-220 ; `MainScreen.tsx:1477-1480` |
| 2e tap, autre verset | ouvre la plage min–max (le lecteur n'affiche que ces versets, avec le bandeau `Asehoy ny toko manontolo`) | 221-227 ; `MainScreen.tsx:1481-1484` |
| `Toko manontolo` | ouvre tout le chapitre | 231-238 |
| `←` | verset → chapitre → livre | 276-283 |
| `×` | ferme et remet tout à zéro | 196-204 |

---

## 7. Sélection cantiques (`components/HymnSelectionModal.tsx`)

### 7.1 Fenêtre

Modale transparente, apparition en **fondu** ; voile `rgba(0,0,0,0.15)` sur tout l'écran, le lecteur reste visible derrière ; un tap sur le voile ferme (lignes 257-266). Un tap sur le pavé ne ferme pas (347).

### 7.2 Barre des catégories (en haut)

| Élément | Valeur | Lignes |
|---|---|---|
| Fond | `navBackground`, padding haut `insets.top` | 268-281 |
| Conteneur des pastilles | ligne avec retour, écart 8, largeur 100 % (max 840, centré), padding horizontal 12, haut 20, bas 6 | 50-61, 289, 409-419 |
| Disposition | **2 × 2** sur téléphone (`flexBasis 40%`, `flexGrow 1`) ; **une ligne** si W ≥ 600 (`flexBasis 20%`) | 87-88, 420-430 |
| Pastille | hauteur 44, rayon 11, bordure 1, padding horizontal 12, centrée | 420-429 |
| Pastille au repos | fond `rgba(255,255,255,0.12)`, bordure `rgba(255,255,255,0.3)`, texte `#FFFFFF` ; appuyée : fond `rgba(255,255,255,0.25)` | 432-436, 449 |
| Pastille choisie | fond et bordure `readerBackground`, texte `readerText` ; `elevation 2` (iOS : opacité 0,15, rayon 2, décalage 0/1) | 300-308, 319, 438-444 |
| Texte | graisse 700, centré, une ligne, rétrécit jusqu'à 0,8 ; taille `fontFor(isSmall ? 15 : 17)` | 97, 313-324, 445-448 |
| Libellés, dans l'ordre | `Fihirana`, `F. Fifohazana`, `F. Fanampiny`, `Antema` | 30-35 |
| Ligne de plage | `Hira 1 – N` (N = plus grand numéro de la catégorie, en base) ; une espace si pas encore chargé ; 13, interligne et hauteur 18, centré, `rgba(255,255,255,0.85)`, marge basse 10, sans mise à l'échelle système | 58, 113, 331-337, 450-457 |
| Hauteur de la barre (sans `insets.top`) | `10 + 10 + 44 × r + 8 × (r − 1) + 6 + 18 + 10` → **150** en 2 rangées, **98** en 1 rangée | 63-70 |

Avec 4 pastilles et `flexBasis 40%`, deux tiennent par rangée : `Fihirana` / `F. Fifohazana` en haut, `F. Fanampiny` / `Antema` en bas.

### 7.3 Pavé (sous la barre)

Zone : du bas de la barre au bas de l'écran ; le bloc champ + pavé est **centré verticalement et horizontalement** dans cette zone, sans carte de fond (lignes 340-347, 458-469).

| Élément | Valeur | Lignes |
|---|---|---|
| Largeur du pavé | `min(320, floor(W × 0,75))` | 116-118 |
| Taille d'une touche `b` | `base = min(80, floor(W × 0,22))` ; `parLargeur = max(52, floor(base × 0,8))` ; `dispo = H − insets.top − hauteurBarre − insets.bottom − 16` ; `parHauteur = floor((dispo − margeHaut − margeBas − 4 × écart) / 5)` ; `b = max(36, min(parLargeur, parHauteur))` | 123-140 |
| Écarts | écran de moins de 500 de haut : écart 6, marge haute 6, marge basse 6 ; sinon : écart 12, marge haute 24, marge basse 12 | 92-95 |
| Ligne du champ | largeur du pavé, `space-between`, alignée au centre | 348-352, 470-476 |
| Champ du numéro | largeur 55 %, hauteur `min(max(44, verticalScale(56)), b)`, rayon 16, padding horizontal 14, bordure 1 `divider`, fond `backgroundPrimary`, `elevation 2` ; marge droite `max(8, floor(b × 0,12))` ; texte `fontFor(isSmall ? 20 : 22)` graisse 700 `textPrimary`, aligné à gauche | 96, 98, 354-367, 477-495 |
| Touche `⌫` | largeur `round(b × 1,3)`, hauteur b, rayon 16, fond `lightenColor(accentBlue, 15)` (par défaut **`#269FB7`**), `elevation 2` ; texte `⌫` 28, graisse 900, interligne 28, blanc | 142-145, 368-385, 496-512 |
| Rangées | `1 2 3` / `4 5 6` / `7 8 9` / `0 OK` | 206-211 |
| Touche chiffre | `flex 1`, hauteur b, rayon `max(8, floor(b × 0,12))`, fond `navBackground`, `elevation 2` (iOS : opacité 0,08, rayon 3, décalage 0/2) ; texte blanc gras `fontFor(22)` | 99, 218-248, 522-542 |
| Touche `OK` | `flex 2` (deux fois la largeur de `0`), fond `lightenColor(accentBlue, 15)`, texte `round(fontFor(22) × 0,85)` | 227-228, 243, 537-539 |
| Appui | opacité 0,8 ; Android : ripple `accentBlue + '40'` | 229-234, 376-381 |

### 7.4 Règles de saisie et de validation

| Cas | Comportement | Lignes |
|---|---|---|
| Ouverture | catégorie = `currentCategory` ou `ffpm` à la **première création** du composant ; il reste monté, donc ensuite il garde la dernière catégorie choisie dans le pavé | 100 ; `MainScreen.tsx:1769-1775` |
| Changer de catégorie | efface le numéro saisi | 147-151 |
| Chiffre tapé | refusé sans message si le numéro a déjà autant de chiffres que N, ou si le résultat dépasse N | 153-167 |
| `⌫` | retire le dernier chiffre | 169-171 |
| `OK` avec un champ vide (ou `0`) | **ne fait rien** | 174-177 |
| `OK` avec un numéro > N | alerte `Tsy hita` / `Tsy misy an'io hira io anaty fihirana` (n'arrive pas en pratique, la saisie le bloque déjà) | 179-182 |
| `OK` avec un numéro sans cantique (trou dans la numérotation) | même alerte | 184-188 |
| `OK` valide | ouvre le cantique et ferme le pavé | 190-191 |
| Fermeture | efface le numéro | 194-203 |

---

## 8. Thème (`contexts/ThemeContext.tsx`, `theme/personalizationPalette.ts`, `utils/primaryColorStorage.ts`)

### 8.1 Couleurs de base

| Clé | Clair | Sombre | Lignes |
|---|---|---|---|
| `backgroundPrimary` | `#FBF3E6` | `#000000` | 51, 68 |
| `backgroundSecondary` | `#F2E6D5` | `#1C1C1E` | 52, 69 |
| `backgroundTertiary` | `#FBF3E6` | `#2C2C2E` | 53, 70 |
| `readerBackground` | `#F6EBD9` | `#0B0B0C` | 54, 71 |
| `readerText` | `#2B2116` | `#B3B3B3` | 55, 72 |
| `textPrimary` | `#2B2116` | `#F2F2F7` | 56, 73 |
| `textSecondary` | `#6B5A44` | `#8E8E93` | 57, 74 |
| `textWatermark` | `#7C6B56` | `#7A7A80` | 58, 75 |
| `divider` | `#E2D1BB` | `#3A3A3C` | 59, 76 |
| `accentBlue` | `#007991` | `#007991` | 60, 77 |
| `accentGold` | `#FFD60A` | `#FFD60A` | 61, 78 |
| `navBackground` | `#004E64` | `#004E64` | 62, 79 |
| `verseNumber` | `#007991` | `#007991` | 63, 80 |
| `markerHighlight` | `rgba(255, 213, 79, 0.55)` | `rgba(255, 193, 7, 0.42)` | 64, 81 |

Mode sombre : un voile `rgba(255, 200, 120, 0.05)` (filtre de lumière bleue) recouvre **toute l'application**, sans capter les touches (lignes 202-204, 227-230).

### 8.2 Couleur principale

| Point | Valeur | Lignes |
|---|---|---|
| Couleurs modifiées | exactement **trois** : `accentBlue`, `navBackground` et `verseNumber` prennent toutes la couleur choisie, en clair comme en sombre. Les autres clés ne changent pas | `ThemeContext.tsx:167-181` |
| Pas de couleur choisie | `navBackground #004E64`, `accentBlue #007991`, `verseNumber #007991` | 60-63, 77-80 |
| Choix « Default » dans la palette | enregistre `null` (pas de couleur), donc mêmes valeurs que ci-dessus : la barre reste `#004E64` | `screens/PersonalizationScreen.tsx:79` |
| Autre couleur | les trois clés valent ce hex : la barre perd sa teinte plus foncée | |
| Sauvegarde | clé `@ui_primary_color` ; hex `#RGB` ou `#RRGGBB` seulement, sinon ignoré | `primaryColorStorage.ts:3-8, 20-31` ; `ThemeContext.tsx:122-130` |
| Mode clair / sombre | clés `settings.themeMode` (`dark` / `light`) et ancienne clé `settings.darkMode` | `ThemeContext.tsx:46-47, 95-105, 132-139` |
| Effets de bord | le changement de couleur reprogramme les rappels et met à jour le widget | 125-129 |

Où ces trois couleurs apparaissent dans les écrans décrits :

| Clé | Usages |
|---|---|
| `navBackground` | fond de la barre du haut, de `SelectionTopBar` et de la barre des catégories de cantiques ; pastille active de la barre du bas ; pastille A+/A− ; touches chiffres du pavé ; base de `menuAccent` (icônes et libellés du menu) |
| `accentBlue` | ripples ; suffixe de plage et bandeau ; références dans le texte ; numéro qui ouvre une note ; cadre et cœur des favoris ; barres de note ; aperçus de note ; flèche `←`, bouton `Toko manontolo`, verset armé et résultats de recherche du sélecteur Bible ; base de l'accent de la feuille d'actions ; curseur Jesosy / Jesoa ; boutons B/I/U actifs ; pouce de `ScrollViewWithThumb` ; via `lightenColor` : `OK`, `⌫` (+15), onglet actif de `SelectionTopBar` (+25), ripple de `SelectionTopBar` (+40) |
| `verseNumber` | numéros de verset de la Bible ; numéros de strophe et libellé `Refrain` des cantiques |

Couleurs fixes qui **ne** suivent **pas** la couleur principale : bleu de sélection `rgba(10,132,255,0.16)` et `0.10` ; textes blancs des barres ; couleurs de l'interrupteur clair / sombre ; pastilles de surlignage.

### 8.3 Palette proposée (`theme/personalizationPalette.ts:9-83`)

52 choix, dans l'ordre (nom affiché, hex) :

- Défaut : Default `#007991` (enregistré comme « pas de couleur »).
- Rouges : Liturgical Red `#C8102E`, Bright Red `#BB0A21`, Dark Red `#8B0000`, Blood `#6F1D1B`, Wine `#542344`, Deep Wine `#461220`.
- Roses : Magenta `#D90368`, Dark Pink `#C71585`, Rose `#B6244F`, Liturgical Rose `#B76D7C`.
- Violets : Plum `#3A015C`, Liturgical Violet `#4B0082`, Dark Plum `#331832`.
- Orangés, bruns : Terracotta `#BE5A38`, Brown `#5B3000`, Espresso `#33261D`.
- Or, jaune : Liturgical Gold `#D4AF37`, Mustard `#D5A021`.
- Verts : Olive `#3E442B`, Liturgical Green `#006747`, Emerald `#1E352F`, Pine `#04471C`, Forest `#0D2818`.
- Bleus : Deep Navy `#04395E`, Deep Indigo `#052F5F`, Midnight `#1A1B41`.
- Neutres : Ebony `#545E56`, Liturgical Black `#000000`.
- Palettes : Vert Sauge `#7A9A82`, Mofon-tany Maitso `#8FBC8F`, Tany Mafana `#C86432`, Fasika `#C4A484`, Rahona `#607D8B`, Divay `#9E2A2B`.
- Courantes : iOS Blue `#0A84FF`, Royal Blue `#2563EB`, Sky `#0EA5E9`, Cyan `#06B6D4`, Teal `#14B8A6`, Indigo `#6366F1`, Violet `#8B5CF6`, Purple `#A855F7`, Fuchsia `#D946EF`, Pink `#EC4899`, Coral `#F43F5E`, Orange `#F97316`, Amber `#F59E0B`, Lime `#84CC16`, Green `#22C55E`, Emerald `#10B981`, Slate `#64748B`.

### 8.4 Fonctions de couleur dérivée (`utils/colorUtils.ts`)

| Fonction | Formule | Lignes |
|---|---|---|
| `hexToRgba(hex, a)` | même couleur avec l'opacité a | 1-16 |
| `lightenHex(hex, t)` | `c + (255 − c) × t` par canal | 37-45 |
| `darkenHex(hex, t)` | `c × (1 − t)` par canal | 48-56 |
| `desaturateHex(hex, t)` | mélange vers le gris `0,2126 R + 0,7152 G + 0,0722 B` | 60-69 |
| Luminance | WCAG (sRGB linéarisé, seuil 0,03928) | 107-115 |
| `readableAccent(accent, fond)` | éclaircit (fond de luminance ≤ 0,4) ou assombrit par pas de 5 % jusqu'à un contraste de 4,5:1 | 151-160 |
| `lightenColor(hex, p)` (sélecteurs) | `+ round(2,55 × p)` par canal, plafonné à 255 | `HymnSelectionModal.tsx:38-48`, `SelectionTopBar.tsx:9-21` |

---

## 9. Polices

| Question | Réponse | Source |
|---|---|---|
| Police embarquée ? | **Non.** Aucun fichier `.ttf`, `.otf` ou `.woff` n'est suivi dans le dépôt, ni dans `android/app/src`, ni dans `ios` | `git ls-files` (0 résultat) |
| Texte du lecteur Bible et numéros de verset | `fontFamily: 'Roboto'` sur Android, `'System'` sur iOS | `constants/Typography.ts:41-44, 59-75` ; `BibleReaderView.tsx:152, 170` |
| Tout le reste (barres, menu, sélecteurs, cantiques) | pas de `fontFamily` : police système par défaut (Roboto sur Android) | recherche `fontFamily` dans `src/` |
| Serif | `'serif'` sur Android, `'Georgia'` sur iOS, seulement dans les écrans du widget (Teny ho anao, guide, apparence du widget) | `hooks/useEarthTheme.ts:62` ; `screens/WidgetLookScreen.tsx:47` |
| Éditeur de surlignage (WebView) | CSS `-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif` | `components/ChapterEditorModal.tsx:78` |
| Graisses utilisées | 200, 400, 500, 600, 700, 800, 900, `bold` | sections ci-dessus |

**[hors code]** Sur Android antérieur à 4.0, la police système est Droid Sans et non Roboto, et les graisses intermédiaires (200, 500, 600, 800, 900) n'existent pas avant les versions récentes d'Android : il faudra choisir une correspondance (par exemple normal pour ≤ 500 et gras pour ≥ 600).

---

## Fichiers lus

- `src/contexts/ThemeContext.tsx`
- `src/theme/personalizationPalette.ts`
- `src/theme/responsive.ts`
- `src/utils/primaryColorStorage.ts`
- `src/utils/readerFontScale.ts`
- `src/utils/colorUtils.ts`
- `src/utils/bibleBookNames.ts`
- `src/utils/chapterPassage.ts` (lignes 1-140)
- `src/utils/chapterMarks.ts` (extraits : `buildVerseDisplay`, `HYMN_CHORUS_LABEL`)
- `src/utils/verseSelection.ts` (extrait : `verseNumberLabel`)
- `src/constants/Typography.ts`
- `src/hooks/useAdaptiveInsets.ts`
- `src/hooks/useSlidingPill.ts`
- `src/hooks/useEarthTheme.ts` (extrait : serif)
- `src/services/selectionMenu.ts` (extrait : `NATIVE_SELECTION`)
- `src/i18n/strings.ts` (extraits : libellés du menu, des actions et de la bulle)
- `src/components/TopBar.tsx`
- `src/components/AnimatedHamburger.tsx`
- `src/components/CustomBottomNav.tsx`
- `src/components/SegmentedToggle.tsx`
- `src/components/BibleReaderView.tsx`
- `src/components/HymnReaderView.tsx`
- `src/components/ScrollViewWithThumb.tsx`
- `src/components/MagnifyingGlass.tsx`
- `src/components/HamburgerMenuPopover.tsx`
- `src/components/MenuIcons.tsx`
- `src/components/ShareIcon.tsx` (extrait : `strokeBetween`)
- `src/components/ToggleThemeButton.tsx`
- `src/components/BibleSelectionModal.tsx`
- `src/components/SelectionTopBar.tsx`
- `src/components/HymnSelectionModal.tsx`
- `src/components/VerseActionPopover.tsx`
- `src/components/HymnActionPopover.tsx` (extraits : référence et libellés)
- `src/components/ActionSheet.tsx`
- `src/components/HighlightBubble.tsx`
- `src/components/ChapterEditorModal.tsx` (extraits : WebView, police CSS)
- `src/screens/MainScreen.tsx` (extraits : constantes, glissement, titres, flèches, menu, rendu)
- `src/screens/PersonalizationScreen.tsx` (extrait : choix « Default »)
- `src/screens/WidgetLookScreen.tsx`, `src/screens/DictionaryScreen.tsx` (extraits : serif, loupe)
- `assets/data/dev/BibleMG65.db` (lecture seule : noms des livres, titres de section)

---
name: TuneFlowX
description: Client Navidrome pour téléphone et télévision, sombre et discret, où les pochettes font la couleur.
colors:
  champagne: "#D8BE91"
  on-champagne: "#211B12"
  champagne-container: "#3B3224"
  on-champagne-container: "#F0DBB8"
  stone: "#C5BFB3"
  stone-container: "#34332D"
  sage: "#AFBDAA"
  sage-container: "#2D382A"
  charcoal-bg: "#101211"
  charcoal-surface: "#191C1A"
  charcoal-container-low: "#151815"
  charcoal-container: "#1D211D"
  charcoal-container-high: "#272C27"
  charcoal-container-highest: "#323832"
  charcoal-variant: "#303530"
  bone-text: "#F2F0EA"
  muted-text: "#B7BCB5"
  outline: "#858C83"
  outline-variant: "#383E37"
  error: "#F2AAA0"
  error-container: "#662723"
  focus-yellow: "#FFD600"
typography:
  display:
    fontFamily: "Outfit, sans-serif"
    fontSize: "48sp"
    fontWeight: 700
    lineHeight: "56sp"
  headline:
    fontFamily: "Outfit, sans-serif"
    fontSize: "22sp"
    fontWeight: 600
    lineHeight: "26sp"
  title:
    fontFamily: "Outfit, sans-serif"
    fontSize: "20sp"
    fontWeight: 500
    lineHeight: "28sp"
  body:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "24sp"
  body-small:
    fontFamily: "Roboto, sans-serif"
    fontSize: "12sp"
    fontWeight: 400
    lineHeight: "18sp"
  label:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 500
    lineHeight: "20sp"
rounded:
  sm: "8dp"
  md: "12dp"
  lg: "20dp"
  full: "50%"
spacing:
  xxs: "4dp"
  xs: "8dp"
  s: "12dp"
  m: "16dp"
  l: "24dp"
components:
  button:
    backgroundColor: "{colors.charcoal-container-high}"
    textColor: "{colors.bone-text}"
    rounded: "{rounded.sm}"
    height: "44dp"
  button-primary:
    backgroundColor: "{colors.champagne}"
    textColor: "{colors.on-champagne}"
    rounded: "{rounded.sm}"
    height: "44dp"
  card:
    backgroundColor: "{colors.charcoal-surface}"
    textColor: "{colors.bone-text}"
    rounded: "{rounded.md}"
  panel:
    backgroundColor: "{colors.charcoal-container}"
    textColor: "{colors.bone-text}"
    rounded: "{rounded.md}"
  field:
    backgroundColor: "{colors.charcoal-surface}"
    textColor: "{colors.bone-text}"
    rounded: "{rounded.sm}"
  badge:
    backgroundColor: "{colors.charcoal-container-high}"
    textColor: "{colors.muted-text}"
    rounded: "{rounded.sm}"
  icon-button:
    backgroundColor: "{colors.charcoal-container-high}"
    textColor: "{colors.bone-text}"
    rounded: "{rounded.full}"
    size: "44dp"
---

# Design System: TuneFlowX

## Overview

**Creative North Star: "La pochette d'abord"**

TuneFlowX s'efface devant la musique. Le fond est un charbon profond qui recule, les surfaces ne se distinguent que par de légers écarts de ton, et la couleur vient presque uniquement des pochettes d'albums. Un seul accent, le champagne, marque les états actifs : lecture en cours, onglet sélectionné, bouton principal. L'application tourne sur trois contextes (téléphone en portrait, téléphone en paysage, télévision à la télécommande) et garde la même identité dans les trois.

La retenue est voulue : peu de décor, peu d'éléments par écran, des zones larges et lisibles à trois mètres comme au pouce. L'interface n'ajoute ni dégradés, ni textures, ni ombres sur ses propres éléments.

**Key Characteristics:**
- Fond sombre qui recule, surfaces tonales, aucun relief au repos.
- Un seul accent actif par thème ; le reste est neutre.
- Pochettes d'albums comme seule source de richesse visuelle.
- Coins peu arrondis, formes simples.
- Focus à la télécommande toujours visible, identique dans tous les thèmes.
- Neuf thèmes interchangeables (Default, Plain Dark, bananabob, Matrix, Red, Blue, Sorbet, Arcade, Jungle Pop), la plupart avec une variante claire.

## Colors

Une palette neutre chaude et sombre, relevée par un unique accent doré. Chaque thème remplace l'ensemble des rôles Material (primary, secondary, tertiary, surfaces, contours) ; ce document décrit le thème **Default**, qui sert de référence.

### Primary
- **Champagne** (#D8BE91) : accent unique. Bouton principal, onglet actif, progression de lecture, éléments en cours.
- **Champagne profond** (#3B3224) : fond des éléments sélectionnés ou actifs (conteneur du primary).

### Secondary
- **Pierre** (#C5BFB3) : texte secondaire accentué et éléments discrets de second plan.

### Tertiary
- **Sauge** (#AFBDAA) : usage rare, pour les états qui ne doivent pas concurrencer l'accent.

### Neutral
- **Charbon** (#101211) : fond de page.
- **Charbon surface** (#191C1A) : cartes et champs.
- **Charbon conteneur** (#1D211D à #323832) : quatre niveaux de surface tonale, du plus bas au plus haut, qui remplacent les ombres.
- **Os** (#F2F0EA) : texte principal.
- **Gris sauge** (#B7BCB5) : texte secondaire, légendes, durées.
- **Contour** (#858C83) et **contour discret** (#383E37) : bordures de repos.
- **Erreur** (#F2AAA0) sur **fond d'erreur** (#662723).

### Named Rules
**La règle de l'accent unique.** L'accent n'apparaît que pour dire « actif » ou « principal ». Une même page ne porte jamais deux accents qui se font concurrence.

**La règle du focus jaune.** L'anneau de focus est réservé à la télécommande et au clavier. Il est jaune (#FFD600) avec un trait noir intérieur sur les thèmes sombres, et or foncé (#7A5B00) avec un trait blanc intérieur sur les thèmes clairs (le jaune n'y atteint que 1,3:1). Aucun autre état n'a de contour coloré. Il ne sert jamais de couleur de marque.

## Typography

**Display Font:** Outfit (variable, licence SIL OFL) avec la police système en repli sur Android 7 et moins
**Body Font:** police système (Roboto)

**Character:** Outfit donne une voix géométrique et chaleureuse aux titres ; Roboto garde le corps du texte neutre et lisible.

### Hierarchy
- **Display** (700, 48sp, 56sp) : très grands titres, rares.
- **Headline** (600, 22–28sp, 26–36sp) : titres d'écran et titres de sections.
- **Title** (500, 18–24sp) : noms d'albums, de morceaux, de listes.
- **Body** (400, 14–16sp, 22–24sp) : texte courant et sous-titres.
- **Label** (500, 14sp, 20sp) : boutons, badges, onglets.

### Named Rules
**La règle de l'échelle globale.** Toute l'interface est dessinée à 0,75 de la densité Android (0,85 en portrait sur téléphone), pour montrer plus de contenu. Les tailles ci-dessus sont celles avant cette réduction.

## Layout

Unité de base de 4 dp, avec cinq pas : 4, 8, 12, 16, 24 dp. L'application s'organise autour de trois classes d'appareil détectées par le code : téléphone (hauteur inférieure à 500 dp ou plus petite largeur inférieure à 600 dp), portrait, et télévision.

- **Téléphone en portrait :** barre du haut (nom, heure, version, pastille du compte), contenu défilant, mini-lecteur, barre de navigation du bas à quatre destinations (Accueil, Bibliothèque, Recherche, Radio).
- **Téléphone en paysage :** colonne de navigation à gauche avec pastille, heure, version, quatre destinations et carte « En cours ».
- **Télévision :** même colonne à gauche (Accueil, Albums, Listes, Recherche, carte « En cours »), marges de sécurité de 48 dp à gauche et à droite, 27 dp en haut et en bas.

Les zones tactiles font au moins 48 dp sur téléphone, y compris dans le contenu réduit. Les grilles d'albums montrent 4 à 6 colonnes sur télévision et défilent horizontalement sur téléphone.

## Elevation & Depth

Le système est plat. La profondeur vient de quatre niveaux de surface tonale (charbon conteneur bas, normal, haut, très haut), jamais d'ombres portées. Le seul flou autorisé est celui de l'arrière-plan statique de l'écran « En cours ». Le focus de la télécommande est le seul élément « en relief » : léger agrandissement des boutons (×1,05) et contour jaune.

### Named Rules
**La règle du plat par défaut.** Aucun élément n'a d'ombre au repos. Les états (focus, sélection) changent la couleur, le contour ou l'échelle, pas la profondeur.

## Shapes

Formes simples et peu arrondies : 8 dp pour les boutons, champs, badges et lignes ; 12 dp pour les cartes, panneaux et pochettes ; 20 dp pour les grands conteneurs. Les icônes-boutons, avatars et la piste de progression sont circulaires. Les pochettes d'albums gardent leur rectangle arrondi à 12 dp ; les artistes sont affichés en rond.

## Components

### Buttons
- **Shape:** forme ronde (Material Design 3), hauteur minimale de 44 dp. Les boutons du lecteur sont des cercles ; le bouton lecture est une pastille arrondie plus grande.
- **Primary:** fond champagne (#D8BE91), texte foncé (#211B12).
- **Secondary:** bouton tonal (fond de conteneur haut), texte os, sans contour. Les boutons à bascule actifs prennent le conteneur d'accent.
- **Hover / Focus:** agrandissement ×1,05 sur télévision, en 150 ms ; anneau de focus (voir la règle du focus). Rien ne change au toucher sur téléphone.

### Chips / Badges
- **Style:** fond de surface tonale, texte gris sauge, forme de puce Material Design 3. Les tris de la Bibliothèque sont des puces filtre avec coche. Servent au format audio (M4A, FLAC), au débit (Originale) et aux options d'un réglage.
- **State:** l'option choisie reçoit une coche « ✓ » devant son libellé.

### Cards / Containers
- **Corner Style:** 12 dp, sans contour au repos : la hiérarchie vient du ton de surface.
- **Background:** charbon surface ; le conteneur du lecteur et des dialogues monte d'un niveau.
- **Shadow Strategy:** aucune (voir Elevation & Depth).
- **Internal Padding:** 8 à 16 dp.

### Inputs / Fields
- **Style:** fond charbon surface, contour de repos fin, coins de 8 dp, libellé flottant.
- **Focus:** contour jaune sur télévision ; mise à l'échelle de 1,01.

### Navigation
- **Style:** quatre destinations, icône et texte, barre de navigation Material Design 3 en bas sur téléphone en portrait (onglets de la Bibliothèque en boutons segmentés), destination active en champagne sur fond de conteneur. Sur téléphone en portrait la navigation est en bas, sur téléphone en paysage et sur télévision elle est en colonne à gauche.

### Lecteur (signature)
Pochette en grand, puis titre, artiste et album en trois lignes de poids décroissant, une rangée d'actions (format audio, débit, mode de lecture, favori, liste des morceaux, album, artiste, paroles, minuterie et réveil, plein écran, préférence vidéo), la progression, et enfin précédent / lecture / suivant. Les paroles et la minuterie n'apparaissent que lorsqu'elles sont disponibles.

## Do's and Don'ts

### Do:
- **Do** utiliser l'accent champagne (#D8BE91) uniquement pour les états actifs et l'action principale.
- **Do** exprimer la hiérarchie par les niveaux de surface tonale, pas par des ombres.
- **Do** laisser les pochettes d'albums porter la couleur de l'écran.
- **Do** garder l'anneau de focus (jaune #FFD600 en sombre, or foncé #7A5B00 en clair) sur tous les éléments focalisables à la télécommande.
- **Do** respecter les marges de sécurité de la télévision : 48 dp à gauche et à droite, 27 dp en haut et en bas.
- **Do** donner à toute zone tactile sur téléphone au moins 48 dp.

### Don't:
- **Don't** utiliser le jaune du focus (#FFD600) ailleurs que pour le focus de la télécommande.
- **Don't** ajouter d'ombres portées, de dégradés ou de textures sur les éléments de l'interface.
- **Don't** utiliser deux accents concurrents sur un même écran.
- **Don't** porter l'information par la couleur seule : le focus, la sélection et les états gardent un signe visible (contour, coche, libellé).
- **Don't** placer un élément interactif sans chemin à la télécommande.

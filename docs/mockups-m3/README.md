# Maquettes Material Design 3

Maquettes de l'interface TuneFlowX en Material Design 3, pour le téléphone (portrait et paysage) et pour la télévision. Mêmes fonctions et mêmes emplacements que l'application actuelle ; seul l'habillage change (thème « Jungle », police Outfit, accent corail).

Voir les tickets [#16](https://github.com/oliduc/TuneFlowX/issues/16) et [#15](https://github.com/oliduc/TuneFlowX/issues/15).

## Contenu

Tous les écrans et boîtes de dialogue du code, dans les trois formats :

- Accueil (et sa suite, premier lancement), Bibliothèque (Albums, Artistes, Listes, Téléchargés sur téléphone), détail d'un album, d'un artiste, d'une liste, « Tout afficher », Recherche (saisie, résultats).
- Lecteur, liste des morceaux, paroles, plein écran, vidéo (consentement, recherche, choix, lecture), économiseurs d'écran (musique, paroles, radio).
- Radio (mes radios, explorer, organiser, vide, chercher, filtres, adresse, minuterie et réveil).
- Paramètres, À propos, déconnexion, connexion, mise à jour (5 états), journal.
- Messages éphémères, états de chargement, d'erreur et de liste vide.
- Onglet « Thèmes et focus » : les 9 thèmes (15 variantes avec les versions claires) et le contraste de l'anneau de focus.

## Aperçus

- [Téléphone · portrait](portrait.jpg)
- [Téléphone · paysage](landscape.jpg)
- [Télévision](tv.jpg)
- [Thèmes et focus](themes-focus.jpg)

## Page interactive

`index.html` est une page autonome avec quatre onglets. Pour la voir, téléchargez-la et ouvrez-la dans un navigateur.

## Focus de la télécommande

Le jaune `#FFD600` actuel est lisible sur les 9 thèmes sombres mais tombe à 1,3 contre 1 sur les 6 thèmes clairs (le minimum conseillé est 3 contre 1). La proposition suit Material Design 3 : anneau de 3 dp posé à 2 dp du bord de l'élément (l'espace vide remplace le liseré noir), jaune `#FFD600` en mode sombre et or foncé `#7A5B00` en mode clair. Contrastes calculés sur les vraies couleurs de chaque thème ; voir l'onglet « Thèmes et focus ».

## À savoir

- Les écrans marqués « déduit » n'ont pas de capture dans `docs/screenshots` : leur disposition est déduite du code et des écrans voisins.
- Les captures de la télé datent de la version 1.2.0 ; la barre de gauche suit le code actuel (Accueil, Bibliothèque, Recherche, Radio). L'onglet « Téléchargés » n'existe pas sur télé.
- Les pochettes sont des dégradés de couleur, pas les vraies images ; les textes de journal, de notes de version et les listes de résultats sont des exemples.
- Seul le thème sombre « Jungle » est dessiné dans les écrans ; les autres thèmes sont montrés dans l'onglet « Thèmes et focus ».
- Rien n'a été compilé ni testé dans l'application.

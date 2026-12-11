# Design — Couvre-Feu

## Intention
Une app « du soir » : calme, sombre, peu de stimulation. Le blocage doit être **ferme mais bienveillant** (« Repose-toi », pas « Accès refusé »). Le rouge est réservé à l'appel d'urgence.

## Maquette de référence : Canva IA (v2, 4 écrans)

**La maquette Canva fait foi.** Elle remplace les maquettes Claude Design.

- Lien d'édition : https://canva.link/0vuwcfrjl2pe8cn
- Aperçus : `design/canva-1-accueil.png`, `canva-2-creer-une-plage.png`, `canva-3-telephone-verrouille.png`, `canva-4-mode-et-securite.png`
- Slogan : « Moins d'écrans, plus de toi. »

| Écran | Contenu fixé par la maquette |
|-------|------------------------------|
| 1. Accueil | Carte « Prochain blocage » `23:30 → 07:00`, bandeau « Alarmes exactes… — Autoriser », « Mes plages » avec interrupteurs ambre, bouton flottant rond |
| 2. Créer une plage | Heure de début, durée « 8 h — jusqu'à 12 h », jours en pastilles (ambre plein = sélectionné, contour = non), interrupteur « Mode strict », bouton « Enregistrer » |
| 3. Téléphone verrouillé | Lune ambre, compte à rebours `6:42:15 restantes`, bouton **plein rouge** « Appel d'urgence », lien « Code de secours », mention du journal |
| 4. Mode & sécurité | Cartes radio Standard / Forcé (recommandé, sélectionné) / Extinction ; coches Sécurité ; « Code de secours — Modifier » ; Journal 7 jours (38 h, 0 sortie) |

### Points à corriger dans Canva avant de coder
- **Accueil** : le texte du bandeau est déformé (« Alarmes exactes noman nsées ») : écrire « Alarmes exactes non autorisées ».
- **Créer une plage** : espace manquante dans « 8 hjusqu'à 12 h ».
- **Téléphone verrouillé** : la page est une illustration (photo de lune), pas un écran de téléphone. Pour l'app, reprendre la composition dans un écran vertical avec une lune en icône vectorielle.
- **Mode & sécurité** : « Un code de secours permet de déverrouiller votre téléphone » est inexact. Le code **lève le blocage**, il ne déverrouille pas le téléphone : à reformuler.
- Les textes explicatifs à côté des téléphones servent à la présentation, ils ne font pas partie de l'app.

### Version précédente
`design/canva-v1-3-ecrans.png` (https://canva.link/owidsya6euk24gw) : 3 écrans, conservée pour l'historique.

## Autres visuels

| Visuel | Lien |
|--------|------|
| Bannière LinkedIn / portfolio (pipeline DevSecOps) | https://canva.link/5cfsvjipd1qwpj3 |
| Icône de l'app (lune + cadenas + horloge) | `design/icone-canva-ia.png` |

## Design system (tokens)

### Couleurs
| Token | Valeur | Usage |
|-------|--------|-------|
| `bg` | `#0F0D2E` | Fond des écrans |
| `bg-block` | `#07061A` | Fond de l'écran de blocage (plus sombre, OLED) |
| `surface` | `#1E1B4B` | Cartes principales |
| `surface-2` | `#17153D` | Lignes de liste, champs |
| `border` | `#312E81` | Bordures, boutons secondaires |
| `text` | `#EEF0FF` | Texte principal |
| `text-muted` | `#A5ABE0` | Texte secondaire (contraste ≥ 4.5:1 sur `bg`) |
| `accent` | `#F59E0B` | Titres d'écran, action principale, sélection, progression, lune (maquette Canva) |
| `on-accent` | `#1A1206` | Texte sur l'ambre |
| `danger` | `#DC2626` | Appel d'urgence uniquement |
| `success` | `#34D399` | Statuts de sécurité OK |

### Typographie
- Titres et heures : **Space Grotesk** 700 (heures en chiffres tabulaires).
- Texte : **Inter** 400 / 500 / 600.
- Échelle : 12 / 13 / 15 / 18 / 22 / 28 / 52–72 (compte à rebours).

### Formes et espacement
- Rayons : 12 (boutons, champs), 14–16 (cartes de liste), 20 (cartes principales).
- Grille de 4 px ; marges d'écran de 20 px ; cibles tactiles ≥ 44 dp.

### Traduction Compose (Material 3)
```kotlin
val CouvreFeuDark = darkColorScheme(
    primary = Color(0xFFF59E0B), onPrimary = Color(0xFF1A1206),
    background = Color(0xFF0F0D2E), onBackground = Color(0xFFEEF0FF),
    surface = Color(0xFF1E1B4B), surfaceVariant = Color(0xFF17153D),
    onSurfaceVariant = Color(0xFFA5ABE0), outline = Color(0xFF312E81),
    error = Color(0xFFDC2626),
)
```

## Règles UX liées à la sécurité
- L'écran de blocage affiche **toujours** l'appel d'urgence (F-20).
- Le code de secours est un lien discret, pas un bouton : la friction est voulue.
- Le message « Chaque sortie anticipée est inscrite au journal » rend le contrôle transparent.
- Le mode Extinction affiche clairement « rallumage manuel uniquement ».
- L'avertissement « Alarmes exactes non autorisées » apparaît sur l'accueil tant que la permission manque.

## Corrections appliquées dans l'application (v0.1)
Les défauts de la maquette listés plus haut sont corrigés dans le code : texte « Alarmes exactes non
autorisées », « 8 h » et « jusqu'à 12 h » séparés, écran de blocage vertical avec une lune vectorielle
(`MoonIcon`), et formulation « le code lève le blocage ». Le texte courant utilise la police système :
Inter n'est pas embarquée (poids, voir cahier technique §11).

## Thème clair (v0.1.x)

Retour utilisateur : l'application était jugée trop sombre. Elle s'ouvre désormais en **thème clair**,
avec un choix Clair / Sombre / Système dans les réglages (`AppTheme`, stocké dans `SettingsStore`).

| Jeton | Sombre | Clair |
|-------|--------|-------|
| Bg | `#0F0D2E` | `#F6F5FF` |
| Surface | `#1E1B4B` | `#FFFFFF` |
| Surface2 | `#17153D` | `#EEEDFB` |
| Border | `#312E81` | `#D9D7F2` |
| Text | `#EEF0FF` | `#1E1B4B` |
| TextMuted | `#A5ABE0` | `#55598A` |
| Accent | `#F59E0B` | `#B45309` (ambre assombri : contraste AA sur blanc) |
| OnAccent | `#1A1206` | `#FFFFFF` |
| Success | `#34D399` | `#047857` |

L'écran de blocage garde toujours la palette sombre : il s'affiche la nuit, un fond blanc éblouirait.

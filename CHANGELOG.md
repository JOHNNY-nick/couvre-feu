# Changelog

Format : [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) — versionnage sémantique.

## [Non publié]
### Ajouté
- Thème clair (par défaut) et choix Clair / Sombre / Système dans les réglages. L'écran de blocage
  reste sombre.
- Version de test (debug) : durées courtes de 1, 2 et 5 min. La version officielle garde 15 min minimum.

### Corrigé
- Mode Standard : l'écran de blocage pouvait être quitté avec Accueil ou Récents. Il s'affiche
  désormais dans une fenêtre superposée (droit « Affichage par-dessus les autres applis ») et revient
  devant Réglages en moins d'une seconde.
- Après un redémarrage, l'écran de blocage est réaffiché via l'intent plein écran (Android 14+).

## [0.1.0] — 2026-12-11
### Ajouté
- Programmation des plages : heure, durée (15 min – 12 h), jours, plage unique, mode strict, report.
- Refus des chevauchements, prochain blocage sur l'accueil, avertissement configurable.
- Blocage : mode Standard (Device Admin + reverrouillage), mode Forcé (Device Owner + Lock Task),
  mode Extinction (root, expérimental).
- Fin de blocage résistante au changement d'heure (horloge monotone) et reprise après redémarrage,
  y compris avant le premier déverrouillage.
- Écran de blocage avec appel d'urgence et code de secours (PBKDF2, délai exponentiel).
- Journal local (90 jours) et statistiques sur 7 jours.
- Chaîne DevSecOps : ktlint, detekt, Android Lint, Kover, CodeQL, mobsfscan, OSV-Scanner, gitleaks,
  SBOM CycloneDX, provenance SLSA.

### Sécurité
- Aucune permission Internet (vérifiée en CI et par test).
- 3 composants exportés seulement (launcher, boot, admin protégé par `BIND_DEVICE_ADMIN`).
- Sauvegarde Android et transfert d'appareil désactivés.

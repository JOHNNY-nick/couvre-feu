# ADR 0004 — Réglages et blocage en cours dans le stockage device-protected

- **Statut :** accepté
- **Date :** 2026-12

## Contexte
Avec le chiffrement par fichier (FBE), le stockage par défaut (*credential-encrypted*) reste illisible
après un redémarrage tant que l'utilisateur n'a pas saisi son code. Le receiver `BOOT_COMPLETED` n'arrive
qu'après ce déverrouillage, puis avec quelques secondes de retard. Pendant ce délai, le blocage ne tient
plus (menace M02).

## Décision
- Le DataStore des réglages (mode, délai d'avertissement, hachage du code de secours, compteur d'échecs,
  **blocage en cours**) est créé dans `createDeviceProtectedStorageContext()`.
- `BootReceiver` (`directBootAware`) traite `LOCKED_BOOT_COMPLETED` : il relit le blocage en cours et
  redémarre `BlockService` (`directBootAware`), qui reverrouille au premier `USER_PRESENT`.
- Room (plages, journal) reste en stockage credential-encrypted : il n'est ouvert qu'après déverrouillage
  et le coordinateur n'écrit jamais au journal avant (`UserManager.isUserUnlocked()`).

## Conséquences
- (+) Le blocage reprend avant le premier déverrouillage.
- (−) Le hachage PBKDF2 du code de secours est lisible avant le premier déverrouillage, mais seulement par
  un attaquant qui a déjà les droits root. Ce cas est hors périmètre (§5 du modèle de menaces). Le hachage
  est salé et coûteux (210 000 itérations).
- (−) Deux zones de stockage à garder en tête lors des évolutions.

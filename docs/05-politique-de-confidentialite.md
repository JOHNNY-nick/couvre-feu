# Politique de confidentialité — Couvre-Feu

*Dernière mise à jour : décembre 2026*

**Couvre-Feu ne collecte aucune donnée.** L'application n'a pas la permission d'accéder à Internet
(c'est vérifié automatiquement à chaque build) : rien ne peut quitter ton téléphone.

## Ce qui est stocké, et où
Uniquement sur ton téléphone, dans l'espace privé de l'application :

| Donnée | Pourquoi | Durée |
|--------|----------|-------|
| Tes plages (nom, heure, durée, jours) | Programmer les blocages | Jusqu'à ce que tu les supprimes |
| Le journal (début/fin de blocage, sorties d'urgence, tentatives de contournement) | Statistiques et transparence | 90 jours, puis effacement automatique |
| L'empreinte (hachage PBKDF2 salé) de ton code de secours | Vérifier le code sans jamais le stocker | Jusqu'à la désinstallation |
| Tes réglages (mode, délai d'avertissement) | Fonctionnement | Jusqu'à la désinstallation |

Le journal ne contient ni contenu, ni localisation, ni liste d'applications : seulement des types
d'événements et des horodatages.

## Ce qui n'existe pas
- Pas de compte, pas de publicité, pas de télémétrie, pas de rapport de plantage distant.
- Aucun SDK tiers de suivi.
- Pas de sauvegarde cloud ni de transfert vers un autre appareil (désactivés explicitement).

## Droits demandés
| Droit | Usage |
|-------|-------|
| Alarmes exactes | Déclencher le blocage à la minute près |
| Démarrage | Reprendre un blocage après un redémarrage |
| Notifications, affichage plein écran | Prévenir avant un blocage ; afficher l'écran de blocage |
| Service de premier plan | Maintenir le blocage pendant la plage |
| Administrateur de l'appareil (« verrouiller l'écran » uniquement) | Verrouiller l'écran en mode Standard |
| Device Owner (optionnel, activé par toi via adb) | Mode Forcé |

## Supprimer tes données
Désinstaller l'application efface tout. En mode Forcé, commence par **Réglages → Quitter le mode Device Owner**.

## Contact
Pour une question ou un problème de sécurité : voir [`SECURITY.md`](../SECURITY.md).

# ADR 0003 — Room + DataStore, pas d'EncryptedSharedPreferences

- **Statut :** accepté

## Contexte
La roadmap utilisait SharedPreferences. `androidx.security:security-crypto` (EncryptedSharedPreferences) est dépréciée depuis la 1.1.0.

## Décision
Room pour les plages et le journal, DataStore Preferences pour les réglages. Le seul secret (code de secours) est stocké sous forme de hachage PBKDF2 salé : aucun chiffrement réversible n'est nécessaire.

## Conséquences
- (+) API maintenues, asynchrones (coroutines/Flow), testables.
- (+) Pas de gestion de clés à chiffrer/déchiffrer.

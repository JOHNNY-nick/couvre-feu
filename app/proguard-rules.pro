# Couvre-Feu — règles R8 (NF-S06)

# Supprime tous les logs du build release
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static boolean isLoggable(java.lang.String, int);
}

# Les composants déclarés dans le manifest sont conservés automatiquement par AAPT2.

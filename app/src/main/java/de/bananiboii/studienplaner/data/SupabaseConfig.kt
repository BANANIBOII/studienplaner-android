package de.bananiboii.studienplaner.data

/**
 * Öffentliche Supabase-Konfiguration aus `config.js` der Web-App.
 *
 * Enthält nur die Projekt-URL und den öffentlichen Anon-Key.
 * Keine geheimen Schlüssel (kein Service-Role-Key, keine Passwörter).
 */
object SupabaseConfig {
    const val URL = "https://ybjlqaknligeidoxckks.supabase.co"
    const val ANON_KEY =
        "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InliamxxYWtubGlnZWlkb3hja2tzIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTM1MTk4MTcsImV4cCI6MjEwOTA5NTgxN30.v8s-eYSaYGXKg56CjK_cxH11Vjtyjw43TVNjKF_O_v0"
}

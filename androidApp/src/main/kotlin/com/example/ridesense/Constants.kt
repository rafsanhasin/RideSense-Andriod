package com.example.ridesense

object Constants {
    // --- Switch this between local debugging and production ---
    //
    // Emulator debugging via adb reverse (used because 10.0.2.2 was being
    // blocked, likely by a VPN/Docker/virtualization tool interfering with
    // the emulator's NAT path):
    //
    //   Before each run, in a terminal:
    //     adb reverse tcp:80 tcp:80
    //
    //   This forwards the emulator's own "localhost:80" straight to your
    //   PC's "localhost:80" over ADB, so BASE_URL below can just say
    //   localhost — same as testing in a browser on your PC. You need to
    //   re-run that command every time the emulator restarts (it doesn't
    //   persist), so consider a small script if this gets tedious.
    //const val BASE_URL = "http://localhost/RideSense/public/"

    // Production:
    const val BASE_URL = "https://ridesense-wavh.onrender.com/"

    // OAuth2 password-grant client credentials (from Postman collection).
    // NOTE: Embedding a client_secret in a shipped APK is inherently extractable
    // (anyone can decompile and read it). This matches how the current backend
    // is configured (Laravel Passport password grant), but if you control the
    // backend, consider moving to PKCE / a public client without a secret,
    // or proxying token exchange through your own server.
    const val OAUTH_CLIENT_ID = "a2a40768-e176-411c-8c5f-56b37295c68a"
    const val OAUTH_CLIENT_SECRET = "uc4W9ustZ03CUo8IdWFvjhDPriVUFj91GsJhgF7w"

    // Fields required for a profile to be considered "complete".
    // Adjust here if the backend's requirements change.
    val REQUIRED_PROFILE_FIELDS = listOf("phone", "motorcycle_model", "gender", "date_of_birth")
}

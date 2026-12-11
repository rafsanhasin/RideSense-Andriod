package com.example.ridesense.ui.navigation

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val SIGNUP = "signup"
    const val OTP = "otp/{fullName}/{email}"
    const val LOGIN = "login"
    const val PERMISSIONS = "permissions"
    const val PROFILE_COMPLETION = "profile_completion"
    const val EMERGENCY_CONTACTS_ONBOARDING = "emergency_contacts_onboarding"
    const val HOME = "home"

    const val TRIP_SETUP = "trip_setup"
    const val ACTIVE_TRIP = "active_trip"

    const val PROFILE_DETAIL = "profile_detail"
    const val EMERGENCY_CONTACTS = "emergency_contacts"
    const val GROUPS = "groups"
    const val POIS = "pois"

    fun otp(fullName: String, email: String) = "otp/$fullName/$email"
}

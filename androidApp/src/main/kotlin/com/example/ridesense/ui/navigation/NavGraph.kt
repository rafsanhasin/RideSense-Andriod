package com.example.ridesense.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ridesense.data.AuthRepository
import com.example.ridesense.data.EmergencyContactRepository
import com.example.ridesense.data.GroupRepository
import com.example.ridesense.data.PoiRepository
import com.example.ridesense.data.TripRepository
import com.example.ridesense.network.NetworkModule
import com.example.ridesense.ui.auth.AuthViewModel
import com.example.ridesense.ui.auth.AuthViewModelFactory
import com.example.ridesense.ui.auth.LoginScreen
import com.example.ridesense.ui.auth.OtpScreen
import com.example.ridesense.ui.auth.SignupScreen
import com.example.ridesense.ui.auth.WelcomeScreen
import com.example.ridesense.ui.contacts.EmergencyContactViewModel
import com.example.ridesense.ui.contacts.EmergencyContactViewModelFactory
import com.example.ridesense.ui.contacts.EmergencyContactsScreen
import com.example.ridesense.ui.groups.GroupViewModel
import com.example.ridesense.ui.groups.GroupViewModelFactory
import com.example.ridesense.ui.groups.GroupsScreen
import com.example.ridesense.ui.home.HomeScreen
import com.example.ridesense.ui.home.HomeViewModel
import com.example.ridesense.ui.home.HomeViewModelFactory
import com.example.ridesense.ui.permissions.PermissionsScreen
import com.example.ridesense.ui.poi.PoiScreen
import com.example.ridesense.ui.poi.PoiViewModel
import com.example.ridesense.ui.poi.PoiViewModelFactory
import com.example.ridesense.ui.profile.ProfileCompletionScreen
import com.example.ridesense.ui.profile.ProfileDetailScreen
import com.example.ridesense.ui.profile.ProfileViewModel
import com.example.ridesense.ui.profile.ProfileViewModelFactory
import com.example.ridesense.ui.splash.SplashScreen
import com.example.ridesense.ui.trip.ActiveTripScreen
import com.example.ridesense.ui.trip.TripPhase
import com.example.ridesense.ui.trip.TripSetupScreen
import com.example.ridesense.ui.trip.TripViewModel
import com.example.ridesense.ui.trip.TripViewModelFactory

private fun hasAllMandatoryPermissions(context: android.content.Context): Boolean {
    val location = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    val motion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    return location && motion
}

@Composable
fun RideSenseNavGraph() {
    val navController: NavHostController = rememberNavController()
    val context = LocalContext.current
    val application = context.applicationContext as android.app.Application

    // Repositories — plain manual DI, one instance per NavGraph composition.
    val authRepository = AuthRepository(NetworkModule.apiService, NetworkModule.tokenManager)
    val contactRepository = EmergencyContactRepository(NetworkModule.apiService)
    val tripRepository = TripRepository(NetworkModule.apiService)
    val poiRepository = PoiRepository(NetworkModule.apiService)
    val groupRepository = GroupRepository(NetworkModule.apiService)

    // Bumped on logout so every ViewModel below is rebuilt for the next login.
    // Without this they'd be reused (they live for the whole Activity) and a
    // second account would briefly see the previous account's profile, contacts, etc.
    var sessionId by rememberSaveable { mutableIntStateOf(0) }

    val authViewModel: AuthViewModel =
        viewModel(key = "auth-$sessionId", factory = AuthViewModelFactory(authRepository))
    val profileViewModel: ProfileViewModel =
        viewModel(key = "profile-$sessionId", factory = ProfileViewModelFactory(authRepository))
    val contactViewModel: EmergencyContactViewModel =
        viewModel(key = "contacts-$sessionId", factory = EmergencyContactViewModelFactory(contactRepository))
    val tripViewModel: TripViewModel =
        viewModel(key = "trip-$sessionId", factory = TripViewModelFactory(application, tripRepository))
    val poiViewModel: PoiViewModel =
        viewModel(key = "poi-$sessionId", factory = PoiViewModelFactory(poiRepository))
    val groupViewModel: GroupViewModel =
        viewModel(key = "groups-$sessionId", factory = GroupViewModelFactory(groupRepository))
    val homeViewModel: HomeViewModel =
        viewModel(key = "home-$sessionId", factory = HomeViewModelFactory(authRepository))

    NavHost(navController = navController, startDestination = Routes.SPLASH) {

        composable(Routes.SPLASH) {
            SplashScreen(
                tokenManager = NetworkModule.tokenManager,
                repository = authRepository,
                contactRepository = contactRepository,
                tripViewModel = tripViewModel,
                hasAllPermissions = { hasAllMandatoryPermissions(context) },
                onNeedsAuth = {
                    navController.navigate(Routes.WELCOME) { popUpTo(Routes.SPLASH) { inclusive = true } }
                },
                onNeedsPermissions = {
                    navController.navigate(Routes.PERMISSIONS) { popUpTo(Routes.SPLASH) { inclusive = true } }
                },
                onNeedsProfileCompletion = {
                    navController.navigate(Routes.PROFILE_COMPLETION) { popUpTo(Routes.SPLASH) { inclusive = true } }
                },
                onNeedsEmergencyContacts = {
                    navController.navigate(Routes.EMERGENCY_CONTACTS_ONBOARDING) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
                onTripInProgress = {
                    navController.navigate(Routes.ACTIVE_TRIP) { popUpTo(Routes.SPLASH) { inclusive = true } }
                },
                onReady = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.SPLASH) { inclusive = true } }
                }
            )
        }

        composable(Routes.WELCOME) {
            WelcomeScreen(
                onLoginClick = { navController.navigate(Routes.LOGIN) },
                onSignupClick = { navController.navigate(Routes.SIGNUP) }
            )
        }

        composable(Routes.SIGNUP) {
            SignupScreen(
                viewModel = authViewModel,
                onOtpSent = { fullName, email -> navController.navigate(Routes.otp(fullName, email)) },
                onBackToLogin = { navController.navigate(Routes.LOGIN) }
            )
        }

        composable(
            route = Routes.OTP,
            arguments = listOf(
                navArgument("fullName") { type = NavType.StringType },
                navArgument("email") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val fullName = backStackEntry.arguments?.getString("fullName").orEmpty()
            val email = backStackEntry.arguments?.getString("email").orEmpty()
            OtpScreen(
                viewModel = authViewModel,
                fullName = fullName,
                email = email,
                onSignupComplete = {
                    navController.navigate(Routes.SPLASH) { popUpTo(Routes.WELCOME) { inclusive = true } }
                },
                onResendOtp = { authViewModel.resendSignupOtp(fullName, email) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate(Routes.SPLASH) { popUpTo(Routes.WELCOME) { inclusive = true } }
                },
                onGoToSignup = { navController.navigate(Routes.SIGNUP) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.PERMISSIONS) {
            PermissionsScreen(
                onAllGranted = {
                    navController.navigate(Routes.SPLASH) { popUpTo(Routes.PERMISSIONS) { inclusive = true } }
                }
            )
        }

        composable(Routes.PROFILE_COMPLETION) {
            ProfileCompletionScreen(
                viewModel = profileViewModel,
                onProfileComplete = {
                    navController.navigate(Routes.EMERGENCY_CONTACTS_ONBOARDING) {
                        popUpTo(Routes.PROFILE_COMPLETION) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.EMERGENCY_CONTACTS_ONBOARDING) {
            EmergencyContactsScreen(
                viewModel = contactViewModel,
                isOnboarding = true,
                onContinue = {
                    homeViewModel.loadStats()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.EMERGENCY_CONTACTS_ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                viewModel = homeViewModel,
                onStartTrip = {
                    // Defense in depth alongside ActiveTripScreen's BackHandler: if a trip is
                    // somehow already active when this is tapped, go straight back to it
                    // instead of opening Trip Setup and risking a second concurrent trip.
                    val activePhase = tripViewModel.uiState.value.phase
                    if (activePhase == TripPhase.ACTIVE || activePhase == TripPhase.COMPLETING) {
                        navController.navigate(Routes.ACTIVE_TRIP)
                    } else {
                        navController.navigate(Routes.TRIP_SETUP)
                    }
                },
                onOpenProfile = { navController.navigate(Routes.PROFILE_DETAIL) },
                onOpenContacts = { navController.navigate(Routes.EMERGENCY_CONTACTS) },
                onOpenGroups = { navController.navigate(Routes.GROUPS) },
                onOpenPois = { navController.navigate(Routes.POIS) }
            )
        }

        composable(Routes.TRIP_SETUP) {
            TripSetupScreen(
                onBack = { navController.popBackStack() },
                onTripStarted = { startLat, startLng, destLat, destLng ->
                    tripViewModel.startTrip(startLat, startLng, destLat, destLng)
                    navController.navigate(Routes.ACTIVE_TRIP) {
                        popUpTo(Routes.TRIP_SETUP) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ACTIVE_TRIP) {
            ActiveTripScreen(
                viewModel = tripViewModel,
                contactViewModel = contactViewModel,
                onTripEnded = {
                    homeViewModel.loadStats()
                    navController.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } }
                }
            )
        }

        composable(Routes.PROFILE_DETAIL) {
            val authState by authViewModel.uiState.collectAsState()
            ProfileDetailScreen(
                viewModel = profileViewModel,
                onBack = { navController.popBackStack() },
                isLoggingOut = authState.isLoading,
                onLogout = {
                    authViewModel.logout {
                        // popUpTo(0) is silently ignored (no destination has id 0), which left
                        // the old screens on the back stack. Pop to the graph itself instead.
                        navController.navigate(Routes.WELCOME) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                        sessionId++
                    }
                }
            )
        }

        composable(Routes.EMERGENCY_CONTACTS) {
            EmergencyContactsScreen(
                viewModel = contactViewModel,
                isOnboarding = false,
                onContinue = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.GROUPS) {
            GroupsScreen(viewModel = groupViewModel, onBack = { navController.popBackStack() })
        }

        composable(Routes.POIS) {
            PoiScreen(viewModel = poiViewModel, onBack = { navController.popBackStack() })
        }
    }
}

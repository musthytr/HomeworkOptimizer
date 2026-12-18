package com.hoptimizer.app

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.util.Log
import android.util.Rational
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableIntStateOf
import com.hoptimizer.app.ai.GeminiReader
import com.hoptimizer.app.ui.screens.ChatScreen
import com.hoptimizer.app.ui.screens.OnboardingScreen
import com.hoptimizer.app.ui.screens.PipGuide
import com.hoptimizer.app.ui.screens.TermsScreen
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.hasCalendarPermission
import com.hoptimizer.app.ui.screens.AnalyzeScreen
import com.hoptimizer.app.ui.screens.DoneScreen
import com.hoptimizer.app.ui.screens.HomeScreen
import com.hoptimizer.app.ui.screens.PlanScreen
import com.hoptimizer.app.ui.screens.QuestionsScreen
import com.hoptimizer.app.ui.screens.ReviewScreen
import com.hoptimizer.app.ui.screens.SettingsScreen
import com.hoptimizer.app.ui.theme.HomeworkTheme
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    private var sharedUri by mutableStateOf<Uri?>(null)
    /** Pencere içinde pencere (API rehberi) modunda mıyız? */
    private var inPip by mutableStateOf(false)
    /** Uygulama her öne geldiğinde artar: panodaki API anahtarını kontrol etmek için. */
    private var clipTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) sharedUri = intent.sharedImage()

        setContent {
            HomeworkTheme {
                val nav = rememberNavController()
                var pendingCamera by remember { mutableStateOf<Uri?>(null) }

                fun analyze(uri: Uri) {
                    vm.startAnalysis(uri)
                    nav.navigate("analyze") { popUpTo("home") }
                }

                val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
                    val uri = pendingCamera
                    if (ok && uri != null) analyze(uri)
                }
                val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null) analyze(uri)
                }

                LaunchedEffect(sharedUri) {
                    sharedUri?.let { analyze(it); sharedUri = null }
                }

                // Surface: tüm yazıların rengini temadan alır (koyu modda siyah yazı sorununu çözer).
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                  Box(Modifier.fillMaxSize()) {
                    NavHost(
                        navController = nav, startDestination = if (vm.onboarded) "home" else "onboarding",
                        enterTransition = { slideInHorizontally { it / 6 } + fadeIn() },
                        exitTransition = { fadeOut() },
                        popEnterTransition = { fadeIn() },
                        popExitTransition = { slideOutHorizontally { it / 6 } + fadeOut() },
                    ) {
                        composable("home") {
                            LaunchedEffect(Unit) {
                                if (hasCalendarPermission(this@MainActivity)) { vm.loadCalendars(); vm.loadUpcoming() }
                            }
                            HomeScreen(
                                vm,
                                onCamera = {
                                    val uri = newPhotoUri()
                                    pendingCamera = uri
                                    camera.launch(uri)
                                },
                                onGallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onSettings = { nav.navigate("settings") },
                                onChat = { nav.navigate("chat") },
                            )
                        }
                        composable("analyze") {
                            AnalyzeScreen(vm, onDone = {
                                nav.navigate("review") { popUpTo("home") }
                            }, onBack = { nav.goHome(vm) })
                        }
                        composable("review") {
                            ReviewScreen(vm, onNext = { nav.navigate("questions") }, onBack = { nav.goHome(vm) })
                        }
                        composable("questions") {
                            QuestionsScreen(vm, onNext = { nav.navigate("plan") }, onBack = { nav.popBackStack() })
                        }
                        composable("plan") {
                            PlanScreen(vm, onSaved = {
                                nav.navigate("done") { popUpTo("home") }
                            }, onBack = { nav.popBackStack() })
                        }
                        composable("done") {
                            DoneScreen(vm, onNew = { nav.goHome(vm) })
                        }
                        composable("settings") {
                            SettingsScreen(
                                vm, onBack = { nav.popBackStack() },
                                onTerms = { nav.navigate("terms") },
                                onRestartSetup = {
                                    vm.restartOnboarding()
                                    nav.navigate("onboarding") { popUpTo(0) { inclusive = true } }
                                },
                            )
                        }
                        composable("onboarding") {
                            OnboardingScreen(
                                vm, clipTick = clipTick,
                                onGuidedKey = ::startGuidedKeySetup,
                                onTerms = { nav.navigate("terms") },
                                onFinish = { nav.navigate("home") { popUpTo(0) { inclusive = true } } },
                            )
                        }
                        composable("chat") {
                            ChatScreen(vm, onBack = { nav.popBackStack() }, onSettings = { nav.navigate("settings") })
                        }
                        composable("terms") {
                            TermsScreen(onBack = { nav.popBackStack() })
                        }
                    }
                    // Tarayıcının üstünde küçük pencerede rehber
                    if (inPip) PipGuide()
                  }
                }
            }
        }
    }

    /**
     * Rehberli API kurulumu: uygulama küçük pencereye (pencere içinde pencere) geçer,
     * ardından Google AI Studio tarayıcıda açılır. Rehber tarayıcının üstünde adımları gösterir.
     */
    private fun startGuidedKeySetup() {
        val browser = Intent(Intent.ACTION_VIEW, Uri.parse(GeminiReader.KEY_PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Önce tarayıcıyı aç: uygulama hâlâ öndeyken açılmalı, yoksa Android arka plandan açmayı engeller.
        val opened = try {
            startActivity(browser); true
        } catch (e: Exception) {
            Log.w("HOptimizer", "Tarayıcı açılamadı", e)
            Toast.makeText(this, "Tarayıcı açılamadı. Telefonunda bir tarayıcı yüklü mü?", Toast.LENGTH_LONG).show()
            false
        }
        if (!opened) return
        // Hemen ardından küçük pencereye geç (aynı anda, uygulama henüz duraklamadan).
        val pipOk = try {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(4, 3)).build())
        } catch (e: Exception) {
            Log.w("HOptimizer", "Pencere içinde pencere açılamadı", e); false
        }
        Log.i("HOptimizer", "Rehber: tarayıcı açıldı, pip=$pipOk")
        if (!pipOk) Toast.makeText(
            this, "Küçük pencere açılamadı. Ayarlar → Uygulamalar → Homework Optimizer → Pencere içinde pencere iznini açabilirsin.",
            Toast.LENGTH_LONG,
        ).show()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Pano yalnızca uygulama odaktayken okunabilir; tarayıcıdan dönüşte anahtarı kontrol et.
        if (hasFocus && !inPip) clipTick++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.sharedImage()?.let { sharedUri = it }
    }

    private fun Intent.sharedImage(): Uri? =
        if (action == Intent.ACTION_SEND && type?.startsWith("image/") == true) {
            if (android.os.Build.VERSION.SDK_INT >= 33) getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            else @Suppress("DEPRECATION") getParcelableExtra(Intent.EXTRA_STREAM)
        } else null

    private fun newPhotoUri(): Uri {
        val dir = File(cacheDir, "photos").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // eski fotoğrafları temizle
        val file = File(dir, "sayfa_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(this, "$packageName.files", file)
    }
}

private fun NavHostController.goHome(vm: AppViewModel) {
    vm.resetFlow()
    navigate("home") { popUpTo("home") { inclusive = true } }
}

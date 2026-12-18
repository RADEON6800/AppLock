package app.hanage.AppLock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.hanage.AppLock.ui.MainScreen
import app.hanage.AppLock.ui.MainViewModel
import app.hanage.AppLock.ui.OnboardingScreen
import app.hanage.AppLock.ui.theme.AppLockTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val showOnboarding by viewModel.showOnboarding.collectAsState()
            val permissions by viewModel.permissions.collectAsState()

            AppLockTheme {
                if (showOnboarding) {
                    OnboardingScreen(
                        permissions = permissions,
                        onRefreshPermissions = viewModel::refreshPermissions,
                        onFinish = viewModel::completeOnboarding
                    )
                } else {
                    MainScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
        viewModel.refreshRules()
    }
}

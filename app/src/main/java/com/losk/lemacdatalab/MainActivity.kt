package com.losk.lemacdatalab

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.losk.lemacdatalab.session.SesionInactividad
import com.losk.lemacdatalab.ui.LemacApp
import com.losk.lemacdatalab.ui.theme.LemacDataLabTheme
import com.losk.lemacdatalab.viewmodel.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var reminderScope by mutableStateOf<String?>(null)
    private val vm: AppViewModel by viewModels()

    /** Cierre automático tras 5 minutos sin uso (contraparte 2.2). */
    private val sesion = SesionInactividad()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Oculta el contenido de la app en la vista de apps recientes (recomendado por la contraparte).
        setRecentsScreenshotEnabled(false)
        sesion.registrarActividad(System.currentTimeMillis())
        reminderScope = intent.getStringExtra("ambito")

        // Mientras la app está visible se revisa cada 15 segundos si la sesión venció.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    revisarSesion()
                    delay(15_000)
                }
            }
        }

        setContent {
            LemacDataLabTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    LemacApp(vm = vm, reminderScope = reminderScope, onReminderHandled = { reminderScope = null })
                }
            }
        }
    }

    /** Android llama a este método cada vez que el usuario toca la pantalla o una tecla. */
    override fun onUserInteraction() {
        super.onUserInteraction()
        sesion.registrarActividad(System.currentTimeMillis())
    }

    override fun onStop() {
        super.onStop()
        // Se guarda la hora de la última actividad: si la app vuelve después de 5 minutos, la sesión ya venció.
        vm.registrarActividad(sesion.ultimaActividad)
    }

    private fun revisarSesion() {
        if (vm.state.value.cuenta != null && sesion.vencida(System.currentTimeMillis())) {
            sesion.reiniciar()
            vm.salirPorInactividad()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        reminderScope = intent.getStringExtra("ambito")
    }
}

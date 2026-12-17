package com.huaweirehab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.huaweirehab.ui.AppRoot
import com.huaweirehab.ui.theme.HuaweiRehabTheme

// Punto de entrada: tema + navegación (menú lateral -> ejercicio -> dashboard).
// El permiso de cámara se pide al entrar al ejercicio, no al abrir la app.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HuaweiRehabTheme {
                AppRoot()
            }
        }
    }
}

package com.caos.batallanaval

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.navigation.compose.rememberNavController
import com.caos.batallanaval.ui.navigation.NavGraph
import com.caos.batallanaval.ui.theme.NavalTheme
import androidx.compose.ui.Modifier

/** Unica actividad: aloja el tema y el grafo de navegacion. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NavalTheme {
                // systemBarsPadding evita que las pantallas de la Parte A
                // (que no usan Scaffold) queden debajo de la barra de estado.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .systemBarsPadding()
                ) {
                    NavGraph(rememberNavController())
                }
            }
        }
    }
}